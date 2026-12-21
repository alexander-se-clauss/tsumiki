package dev.tsumiki.github;

import dev.tsumiki.ticket.CheckState;
import dev.tsumiki.ticket.PullRequestService;
import dev.tsumiki.ticket.PullRequestSnapshot;
import dev.tsumiki.ticket.PullRequestState;
import dev.tsumiki.ticket.TicketService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Polls the pull requests of connected repositories and the check runs of their head commits
 * (docs/spec/api.md, GitHub synchronization). The scheduler scans for due connections at startup and
 * every few seconds; {@link #wake()} scans at once. One poll runs at a time, so each connection is
 * synced by one run at a time. Calls to GitHub run outside of transactions; every write locks the
 * connection and rechecks its generation, so a disconnect or token change during a run discards the
 * rest of the run.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class GithubSync {

    /** Time between two successful runs of a connection. */
    static final Duration INTERVAL = Duration.ofMinutes(1);
    private static final long MAX_BACKOFF_MINUTES = 15;
    private static final Set<String> PASSED = Set.of("success", "neutral", "skipped");

    private final GithubConnectionRepository connections;
    private final GithubClient github;
    private final TokenCipher cipher;
    private final PullRequestService pullRequestService;
    private final TicketService ticketService;
    private final TransactionTemplate transactions;
    private final TaskScheduler scheduler;
    private final Clock clock;

    /** Whether a woken poll is queued and has not started yet; further wakes are covered by it. */
    private final AtomicBoolean wakeQueued = new AtomicBoolean();
    private volatile @Nullable Long running;

    /** Polls soon, without waiting for the next scheduled scan. Calls until the poll starts are coalesced. */
    void wake() {
        if (wakeQueued.compareAndSet(false, true)) {
            scheduler.schedule(() -> {
                wakeQueued.set(false);
                poll();
            }, clock.instant());
        }
    }

    /** Whether a run of the connection is in progress. */
    boolean isRunning(long connectionId) {
        return Objects.equals(running, connectionId);
    }

    /** Syncs every due connection, one after the other. Does nothing without a usable encryption key. */
    @Scheduled(initialDelay = 0, fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    synchronized void poll() {
        if (!cipher.configured()) {
            return;
        }
        List<Long> due = transactions.execute(status -> connections.findDueIds(clock.instant()));
        for (long id : Objects.requireNonNull(due)) {
            running = id;
            try {
                sync(id);
            } finally {
                running = null;
            }
        }
    }

    private void sync(long id) {
        Run run = transactions.execute(status -> connections.findById(id)
                .filter(GithubConnectionEntity::isConnected)
                .map(Run::new)
                .orElse(null));
        if (run == null) {
            return;
        }
        try {
            String token = cipher.decrypt(run.projectId, run.repositoryId, run.token);
            GithubClient.Repository repository = github.repository(run.repository, token);
            if (repository.id() != run.repositoryId) {
                throw new GithubException(ErrorCode.IDENTITY);
            }
            if (scan(run, repository, token) && readChecks(run, repository.fullName(), token)) {
                succeed(run);
            }
        } catch (GithubException e) {
            fail(run, e.code(), e.retryAt());
        } catch (RuntimeException e) {
            log.warn("GitHub sync of connection {} failed", id, e);
            fail(run, ErrorCode.UPSTREAM, null);
        }
    }

    /**
     * Reads pages until the last one or, with a cursor, until a page reaches pull requests updated
     * before the cursor (equal timestamps are read again). Stores each page as it arrives; only a
     * complete scan advances the cursor, and the first one sets the baseline. False if the run is
     * no longer current.
     */
    private boolean scan(Run run, GithubClient.Repository source, String token) {
        String repository = source.fullName();
        Instant since = run.baselineAt == null ? null : run.cursorAt;
        Instant started = null;
        for (int page = 1; ; page++) {
            GithubClient.PullRequestPage result = github.pullRequests(repository, token, page);
            if (started == null) {
                started = result.serverTime();
            }
            boolean crossed = since != null
                    && result.pullRequests().stream().anyMatch(pullRequest -> pullRequest.updatedAt().isBefore(since));
            boolean written = write(run, connection -> result.pullRequests().forEach(pullRequest ->
                    ticketService.syncPullRequest(run.projectId, snapshot(run.repositoryId, repository, pullRequest),
                            connection.getBaselineAt(), source.defaultBranch())));
            if (!written) {
                return false;
            }
            if (result.last() || crossed) {
                return completeScan(run, repository, started, result.serverTime());
            }
        }
    }

    private boolean completeScan(Run run, String repository, Instant started, Instant finished) {
        return write(run, connection -> {
            boolean imported = connection.getBaselineAt() == null;
            if (imported) {
                connection.setBaselineAt(finished);
            }
            connection.setRepository(repository);
            connection.setCursorAt(started);
            if (imported) {
                // after a reconnect the kept pull requests are up to date again; last, since the
                // bulk update writes and detaches the connection
                pullRequestService.setDisconnected(run.projectId, run.repositoryId, false);
            }
        });
    }

    /**
     * Reads the check runs of every head commit that needs it, once per commit, also if its pull
     * requests did not change. A failure keeps the results stored so far and does not undo the
     * completed scan. False if the run is no longer current.
     */
    private boolean readChecks(Run run, String repository, String token) {
        for (String sha : pullRequestService.headsToCheck(run.projectId, run.repositoryId)) {
            List<GithubClient.CheckRun> checkRuns = new ArrayList<>();
            GithubClient.CheckRunPage result;
            int page = 1;
            do {
                result = github.checkRuns(repository, token, sha, page++);
                checkRuns.addAll(result.checkRuns());
            } while (!result.last());
            CheckState checks = aggregate(checkRuns);
            if (!write(run, connection -> pullRequestService.setChecks(run.projectId, run.repositoryId, sha, checks))) {
                return false;
            }
        }
        return true;
    }

    /** Failure wins over unfinished runs, which win over success; every unknown conclusion is a failure. */
    private static CheckState aggregate(List<GithubClient.CheckRun> checkRuns) {
        CheckState checks = checkRuns.isEmpty() ? CheckState.NONE : CheckState.SUCCESS;
        for (GithubClient.CheckRun checkRun : checkRuns) {
            if (!"completed".equals(checkRun.status())) {
                checks = CheckState.PENDING;
            } else if (!PASSED.contains(String.valueOf(checkRun.conclusion()))) {
                return CheckState.FAILURE;
            }
        }
        return checks;
    }

    private void succeed(Run run) {
        write(run, connection -> {
            Instant now = clock.instant();
            connection.setLastSuccessAt(now);
            connection.setNextAttemptAt(now.plus(INTERVAL));
            connection.setFailures(0);
            connection.setErrorCode(null);
        });
    }

    /**
     * Records a failure. Rejected credentials, missing access, an unusable key and another repository
     * pause the connection until its token is replaced or a sync is requested; other failures retry
     * after 1, 2, 4, 8, then 15 minutes, or at GitHub's rate limit deadline if that is later.
     */
    private void fail(Run run, ErrorCode code, @Nullable Instant retryAt) {
        write(run, connection -> {
            int failures = connection.getFailures() + 1;
            connection.setFailures(failures);
            connection.setErrorCode(code);
            connection.setNextAttemptAt(switch (code) {
                case CREDENTIALS, ACCESS, KEY, IDENTITY -> null;
                case RATE_LIMIT, NETWORK, UPSTREAM -> {
                    Instant backoff = clock.instant().plus(Duration.ofMinutes(
                            Math.min(1L << Math.min(failures - 1, 4), MAX_BACKOFF_MINUTES)));
                    yield retryAt != null && retryAt.isAfter(backoff) ? retryAt : backoff;
                }
            });
        });
    }

    /** Runs {@code work} on the locked connection if the run is still current; false if it is not. */
    private boolean write(Run run, Consumer<GithubConnectionEntity> work) {
        return Boolean.TRUE.equals(transactions.execute(status -> {
            GithubConnectionEntity connection = connections.findLocked(run.id, run.projectId).orElse(null);
            if (connection == null || !connection.isConnected() || connection.getGeneration() != run.generation) {
                return false;
            }
            work.accept(connection);
            return true;
        }));
    }

    private static PullRequestSnapshot snapshot(long repositoryId, String repository, GithubClient.PullRequest pullRequest) {
        PullRequestState state = pullRequest.mergedAt() != null ? PullRequestState.MERGED
                : "open".equals(pullRequest.state()) ? PullRequestState.OPEN : PullRequestState.CLOSED;
        return new PullRequestSnapshot(repositoryId, repository, pullRequest.number(), pullRequest.title(), state,
                pullRequest.draft(), pullRequest.head().ref(), pullRequest.base().ref(), pullRequest.head().sha(),
                pullRequest.updatedAt(), pullRequest.mergedAt());
    }

    /** The connection as read at the start of a run; writes only apply while its generation is unchanged. */
    private record Run(long id, long projectId, long repositoryId, String repository, long generation,
            TokenCipher.Encrypted token, @Nullable Instant baselineAt, @Nullable Instant cursorAt) {

        Run(GithubConnectionEntity connection) {
            this(connection.getId(), connection.getProjectId(), connection.getRepositoryId(), connection.getRepository(),
                    connection.getGeneration(), new TokenCipher.Encrypted(connection.getNonce(), connection.getTokenCiphertext()),
                    connection.getBaselineAt(), connection.getCursorAt());
        }
    }
}
