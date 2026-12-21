package dev.tsumiki.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.UserType;
import dev.tsumiki.ticket.CheckState;
import dev.tsumiki.ticket.PullRequestService;
import dev.tsumiki.ticket.PullRequestSnapshot;
import dev.tsumiki.ticket.PullRequestState;
import dev.tsumiki.ticket.TicketType;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pull request polling against stubbed GitHub pages and a fake clock. The scheduler is a mock, so
 * nothing polls in the background; tests call {@link GithubSync#poll()} themselves.
 */
@IntegrationTest
@Transactional
@TestPropertySource(properties = "tsumiki.github.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class GithubSyncTest {

    private static final String TOKEN = "github_pat_sync";
    private static final GithubClient.Repository APP = new GithubClient.Repository(42, "Acme/App", "main");
    private static final Instant T0 = Instant.parse("2026-12-14T10:00:00Z");

    @MockitoBean
    GithubClient github;

    @MockitoBean
    TaskScheduler scheduler;

    @MockitoBean
    Clock clock;

    @Autowired
    GithubSync sync;

    @Autowired
    GithubConnectionService service;

    @Autowired
    PullRequestService pullRequestService;

    @Autowired
    TestData data;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    EntityManager entityManager;

    Instant now = T0;
    long projectId;
    long reporterId;
    Actor admin;

    @BeforeEach
    void createProjectWithTickets() {
        when(clock.instant()).thenAnswer(invocation -> now);
        projectId = data.project("APP");
        reporterId = data.human("root");
        admin = new Actor(reporterId, "root", UserType.HUMAN, true);
        for (int i = 0; i < 3; i++) {
            data.ticket(projectId, TicketType.TASK, reporterId);
        }
        when(github.repository("Acme/App", TOKEN)).thenReturn(APP);
        when(github.checkRuns(anyString(), anyString(), anyString(), anyInt())).thenReturn(checks(true));
    }

    @Test
    void catchesUpOnceUsingOnlyCurrentKeysAndReviewStatus() {
        jdbc.sql("update ticket set status = 'REVIEW' where number in (1, 2)").update();
        connect("APP");
        pages(page(T0, true, open(1, "APP-3", "work", T0, false)));
        sync.poll();

        now = T0.plus(Duration.ofDays(2));
        pages(page(now, true, merged(1, "APP-1", "APP-2", now), merged(2, "APP-3", "work", now)));
        sync.poll();
        assertThat(links()).containsExactlyInAnyOrder(tuple(3, 1L), tuple(1, 1L), tuple(2, 1L), tuple(3, 2L));
        assertThat(data.count("ticket", "status = 'DONE' and number in (1, 2)")).isEqualTo(2);
        assertThat(data.count("ticket", "status = 'BACKLOG' and number = 3")).isOne();

        jdbc.sql("update ticket set status = 'REVIEW', version = version + 1").update();
        now = now.plus(GithubSync.INTERVAL);
        sync.poll();
        now = now.plus(GithubSync.INTERVAL);
        pages(page(now, true, merged(1, "APP-3", "work", now)));
        sync.poll();
        entityManager.flush();
        assertThat(data.count("ticket", "status = 'REVIEW'")).isEqualTo(3);
        assertThat(jdbc.sql("""
                        select t.number, c.body from comment c join ticket t on t.id = c.ticket_id
                        join app_user u on u.id = c.author_id
                        where u.github_author and c.kind = 'SYSTEM' and c.body not like 'Pull request linked:%'""")
                .query((rs, n) -> tuple(rs.getInt(1), rs.getString(2))).list()).containsExactlyInAnyOrder(
                tuple(1, "Status: REVIEW → DONE"), tuple(1, "Pull request merged: Acme/App#1"),
                tuple(2, "Status: REVIEW → DONE"), tuple(2, "Pull request merged: Acme/App#1"));
    }

    @Test
    void firstSeenMergesRequireCompletedBaselineStrictCutoffAndCurrentDefaultBase() {
        jdbc.sql("update ticket set status = 'REVIEW'").update();
        connect("APP");
        pages(page(T0, true, merged(1, "APP-1", "work", T0)));
        sync.poll();
        now = T0.plus(GithubSync.INTERVAL);
        when(github.repository("Acme/App", TOKEN)).thenReturn(new GithubClient.Repository(42, "Acme/App", "release"));
        pages(page(now, true, merged(2, "APP-2", "work", now)));
        sync.poll();
        now = now.plus(GithubSync.INTERVAL);
        when(github.repository("Acme/App", TOKEN)).thenReturn(APP);
        pages(page(now, true, merged(2, "APP-2", "work", now), merged(3, "APP-1", "work", T0),
                merged(4, "APP-3", "work", now)));
        sync.poll();
        entityManager.flush();
        assertThat(data.count("ticket", "status = 'REVIEW' and number in (1, 2)")).isEqualTo(2);
        assertThat(data.count("ticket", "status = 'DONE' and number = 3")).isOne();
    }

    @Test
    void rechecksReviewAfterAnotherWriterChangesACachedTicketAndIgnoresRemovedKeys() {
        jdbc.sql("update ticket set status = 'REVIEW'").update();
        connect("APP");
        pages(page(T0, true, open(1, "APP-1 APP-2", "work", T0, false)));
        sync.poll();
        entityManager.flush();
        // Simulate a competing update behind the persistence context used by the poll.
        jdbc.sql("update ticket set status = 'IN_PROGRESS', version = version + 1 where number = 1").update();
        now = now.plus(GithubSync.INTERVAL);
        pages(page(now, true, merged(1, "APP-1", "work", now)));
        sync.poll();
        assertThat(links()).containsExactlyInAnyOrder(tuple(1, 1L), tuple(2, 1L));
        assertThat(data.count("pull_request", "state = 'MERGED'")).isOne();
        assertThat(data.count("ticket", "status = 'IN_PROGRESS' and number = 1")).isOne();
        assertThat(data.count("ticket", "status = 'REVIEW' and number = 2")).isOne();
        assertThat(data.count("comment", "kind = 'SYSTEM'")).isEqualTo(2);
    }

    @Test
    void importsAllPagesOnceAndSetsBaselineAndCursorFromGithubTime() {
        long id = connect("APP");
        Instant s1 = T0.minusSeconds(5);
        Instant s2 = T0.plusSeconds(3);
        // duplicate keys in title and branch, in any case; unknown and foreign keys are ignored
        pages(page(s1, false, open(3, "APP-1 app-1 Fix", "app-1-fix", T0.minusSeconds(60), true)),
                page(s2, true,
                        merged(2, "Other", "APP-2", T0.minusSeconds(120)),
                        closed(1, "APP-9 OPS-1", "x", T0.minusSeconds(180))));

        sync.poll();
        sync.poll();
        now = now.plus(GithubSync.INTERVAL);
        sync.poll();

        assertThat(jdbc.sql("""
                        select number, state, draft, head_ref, base_ref, head_sha, merged_at is not null
                        from pull_request order by number""")
                .query((rs, n) -> tuple(rs.getLong(1), rs.getString(2), rs.getBoolean(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getBoolean(7)))
                .list()).containsExactly(
                tuple(1L, "CLOSED", false, "x", "main", "sha1", false),
                tuple(2L, "MERGED", false, "APP-2", "main", "sha2", true),
                tuple(3L, "OPEN", true, "app-1-fix", "main", "sha3", false));
        assertThat(links()).containsExactlyInAnyOrder(tuple(1, 3L), tuple(2, 2L));
        assertThat(data.count("comment", "kind = 'SYSTEM' and body like 'Pull request linked: Acme/App#%'")).isEqualTo(2);
        assertThat(connection(id)).containsEntry("baseline_at", s2).containsEntry("cursor_at", s1)
                .containsEntry("last_success_at", now).containsEntry("next_attempt_at", now.plus(GithubSync.INTERVAL));
        // the second run was not due; the third one was incremental and stopped at the cursor
        verify(github, times(2)).pullRequests("Acme/App", TOKEN, 1);
        assertThat(data.count("ticket", "project_id = ? and status <> 'BACKLOG'", projectId)).isZero();
    }

    @Test
    void incrementalScansReadEqualTimestampsAcrossPagesAndKeepLinksOfRenamedPullRequests() {
        long id = connect("APP");
        Instant cursor = T0.minusSeconds(600);
        pages(page(T0.minusSeconds(900), true, open(7, "APP-1 Start", "start", cursor.minusSeconds(60), false)));
        sync.poll();
        // a restart after downtime: the stored cursor is old and the connection is due
        jdbc.sql("update github_connection set cursor_at = ?, next_attempt_at = ? where id = ?")
                .params(Timestamp.from(cursor), Timestamp.from(T0), id).update();
        entityManager.clear();
        clearInvocations(github);

        pages(page(T0, false,
                        open(7, "APP-2 Renamed", "start", T0.minusSeconds(10), false),
                        open(8, "APP-3", "b", cursor, false)),
                page(T0, false,
                        open(9, "APP-3 again", "c", cursor, false),
                        open(6, "APP-1 old", "d", cursor.minusSeconds(1), false)));

        sync.poll();

        verify(github, never()).pullRequests("Acme/App", TOKEN, 3);
        assertThat(links()).containsExactlyInAnyOrder(tuple(1, 7L), tuple(2, 7L), tuple(3, 8L), tuple(3, 9L), tuple(1, 6L));
        assertThat(jdbc.sql("select title from pull_request where number = 7").query(String.class).single())
                .isEqualTo("APP-2 Renamed");
        assertThat(connection(id)).containsEntry("cursor_at", T0);
    }

    @Test
    void anInterruptedImportKeepsNoBaselineAndRetriesWithBackoff() {
        long id = connect("APP");
        when(github.pullRequests("Acme/App", TOKEN, 1))
                .thenReturn(page(T0, false, open(1, "APP-1", "a", T0, false)));
        when(github.pullRequests("Acme/App", TOKEN, 2)).thenThrow(new GithubException(ErrorCode.NETWORK));

        sync.poll();

        assertThat(connection(id)).containsEntry("baseline_at", null).containsEntry("cursor_at", null)
                .containsEntry("failures", 1).containsEntry("error_code", "NETWORK")
                .containsEntry("next_attempt_at", T0.plus(Duration.ofMinutes(1)));
        assertThat(service.list(admin, "APP").repositories()).singleElement()
                .extracting(ConnectionView::state).isEqualTo(ConnectionState.ERROR);

        now = T0.plus(Duration.ofMinutes(1));
        sync.poll();
        assertThat(connection(id)).containsEntry("failures", 2)
                .containsEntry("next_attempt_at", now.plus(Duration.ofMinutes(2)));

        doReturn(page(T0, true)).when(github).pullRequests("Acme/App", TOKEN, 2);
        now = now.plus(Duration.ofMinutes(2));
        sync.poll();
        assertThat(connection(id)).containsEntry("baseline_at", T0).containsEntry("failures", 0)
                .containsEntry("error_code", null);
        assertThat(links()).containsExactly(tuple(1, 1L));
        assertThat(data.count("comment", "kind = 'SYSTEM'")).isOne();
    }

    @Test
    void aReconnectImportsEverythingAgainAndMarksKeptPullRequestsConnected() {
        jdbc.sql("update ticket set status = 'REVIEW'").update();
        long id = connect("APP");
        pages(page(T0, true, open(1, "APP-1", "a", T0, false)));
        sync.poll();
        service.disconnect(admin, "APP", id);
        assertThat(data.count("pull_request", "disconnected")).isOne();

        now = T0.plus(Duration.ofHours(1));
        pages(page(now, true, merged(1, "APP-1 Done", "a", now)));
        connect("APP");
        sync.poll();

        assertThat(data.count("pull_request", "not disconnected and title = 'APP-1 Done'")).isOne();
        assertThat(connection(id)).containsEntry("baseline_at", now).containsEntry("cursor_at", now);
        assertThat(links()).containsExactly(tuple(1, 1L));
        assertThat(data.count("comment", "kind = 'SYSTEM'")).isOne();
    }

    @Test
    void aRecreatedRepositoryIsImportedAsANewConnectionAfterDisconnectingTheOldOne() {
        long oldId = connect("APP");
        pages(page(T0, true, open(1, "APP-1", "a", T0, false)));
        sync.poll();
        GithubClient.Repository recreated = new GithubClient.Repository(99, "Acme/App", "main");
        when(github.repository("Acme/App", TOKEN)).thenReturn(recreated);
        now = T0.plus(GithubSync.INTERVAL);
        sync.poll();
        assertThat(connection(oldId)).containsEntry("error_code", "IDENTITY");

        service.disconnect(admin, "APP", oldId);
        when(github.probe("acme/app", TOKEN)).thenReturn(recreated);
        ConnectResult result = service.connect(admin, "APP", new ConnectRepositoryCommand("acme/app", TOKEN));
        pages(page(now, true, open(1, "APP-2", "b", now, false)));
        sync.poll();

        assertThat(result.created()).isTrue();
        assertThat(service.list(admin, "APP").repositories()).extracting(ConnectionView::id, ConnectionView::state)
                .containsExactly(tuple(oldId, ConnectionState.DISCONNECTED),
                        tuple(result.connection().id(), ConnectionState.CONNECTED));
        assertThat(data.count("pull_request", "repository_id = 42 and disconnected and title = 'APP-1'")).isOne();
        assertThat(data.count("pull_request", "repository_id = 99 and not disconnected and title = 'APP-2'")).isOne();
        assertThat(links()).containsExactlyInAnyOrder(tuple(1, 1L), tuple(2, 1L));
    }

    @Test
    void rateLimitDeadlinesHoldEvenForManualSyncsWhileRejectedTokensPauseUntilOne() {
        long id = connect("APP");
        Instant deadline = T0.plus(Duration.ofMinutes(30));
        when(github.pullRequests("Acme/App", TOKEN, 1)).thenThrow(new GithubException(ErrorCode.RATE_LIMIT, deadline));

        sync.poll();
        service.requestSync(admin, "APP", id);

        assertThat(connection(id)).containsEntry("error_code", "RATE_LIMIT").containsEntry("next_attempt_at", deadline);

        now = deadline;
        when(github.repository("Acme/App", TOKEN)).thenThrow(new GithubException(ErrorCode.CREDENTIALS));
        sync.poll();
        assertThat(connection(id)).containsEntry("error_code", "CREDENTIALS").containsEntry("next_attempt_at", null);

        service.requestSync(admin, "APP", id);
        assertThat(connection(id)).containsEntry("next_attempt_at", now);
    }

    @Test
    void aDisconnectDuringAFetchDiscardsTheRun() {
        long id = connect("APP");
        when(github.pullRequests("Acme/App", TOKEN, 1)).thenAnswer(invocation -> {
            assertThat(service.list(admin, "APP").repositories()).singleElement()
                    .extracting(ConnectionView::state).isEqualTo(ConnectionState.SYNCING);
            service.disconnect(admin, "APP", id);
            return page(T0, true, open(1, "APP-1", "a", T0, false));
        });

        sync.poll();

        assertThat(data.count("pull_request", "true")).isZero();
        assertThat(connection(id)).containsEntry("baseline_at", null).containsEntry("error_code", null)
                .containsEntry("failures", 0);
        assertThatThrownBy(() -> service.requestSync(admin, "APP", id)).isInstanceOf(ConflictException.class);
    }

    @Test
    void projectsConnectingTheSameRepositoryLinkOnlyTheirOwnTickets() {
        long opsId = data.project("OPS");
        data.ticket(opsId, TicketType.TASK, reporterId);
        connect("APP");
        connect("OPS");
        pages(page(T0, true, open(5, "APP-1 and OPS-1", "x", T0, false)));

        sync.poll();

        assertThat(data.count("pull_request", "number = 5")).isEqualTo(2);
        assertThat(jdbc.sql("""
                        select p.key, t.number from ticket_pull_request l
                        join ticket t on t.id = l.ticket_id join project p on p.id = t.project_id
                        join pull_request r on r.id = l.pull_request_id and r.project_id = p.id""")
                .query((rs, n) -> tuple(rs.getString(1), rs.getInt(2))).list())
                .containsExactlyInAnyOrder(tuple("APP", 1), tuple("OPS", 1));
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", textBlock = """
            -,                                                          NONE
            success neutral skipped,                                    SUCCESS
            success in_progress,                                        PENDING
            queued failure success,                                     FAILURE
            success timed_out,                                          FAILURE
            cancelled success,                                          FAILURE
            action_required,                                            FAILURE""")
    void aggregatesTheCheckRunsOfAllPages(String runs, CheckState expected) {
        connect("APP");
        pages(page(T0, true, open(1, "APP-1", "a", T0, false)));
        String[] conclusions = runs == null ? new String[0] : runs.split(" ");
        // one run per page, so that only the first page would give another result
        for (int i = 0; i < conclusions.length; i++) {
            when(github.checkRuns("Acme/App", TOKEN, "sha1", i + 1))
                    .thenReturn(checks(i == conclusions.length - 1, conclusions[i]));
        }

        sync.poll();

        assertThat(checksOf(1)).isEqualTo(expected);
    }

    @Test
    void refreshesOpenHeadsOfUnchangedPullRequestsAndClosedOnesUntilSettled() {
        connect("APP");
        pages(page(T0, true,
                open(1, "APP-1", "a", T0, false),
                merged(2, "APP-2", "b", T0),
                merged(3, "APP-3", "c", T0),
                open(4, "No ticket", "d", T0, false)));
        checkRuns("sha1", "success");
        checkRuns("sha2", "in_progress");
        sync.poll();
        assertThat(List.of(checksOf(1), checksOf(2), checksOf(3)))
                .containsExactly(CheckState.SUCCESS, CheckState.PENDING, CheckState.NONE);

        // nothing changed on the pull requests, but a rerun failed and the pending run finished
        pages(page(T0, true));
        checkRuns("sha1", "failure");
        checkRuns("sha2", "success");
        pollAfter(GithubSync.INTERVAL);
        assertThat(List.of(checksOf(1), checksOf(2))).containsExactly(CheckState.FAILURE, CheckState.SUCCESS);

        pollAfter(GithubSync.INTERVAL);
        verify(github, times(3)).checkRuns("Acme/App", TOKEN, "sha1", 1);
        verify(github, times(2)).checkRuns("Acme/App", TOKEN, "sha2", 1);
        verify(github, times(1)).checkRuns("Acme/App", TOKEN, "sha3", 1);
        verify(github, never()).checkRuns("Acme/App", TOKEN, "sha4", 1);

        // closing an open pull request reads its checks once more
        pages(page(T0, true, closed(1, "APP-1", "a", now)));
        checkRuns("sha1", "success");
        pollAfter(GithubSync.INTERVAL);
        pollAfter(GithubSync.INTERVAL);
        verify(github, times(4)).checkRuns("Acme/App", TOKEN, "sha1", 1);
        assertThat(checksOf(1)).isEqualTo(CheckState.SUCCESS);
    }

    @Test
    void keepsResultsApartByHeadCommitAndDiscardsLateOnes() {
        connect("APP");
        // the same branch name in two forks, and two pull requests of one commit
        pages(page(T0, true,
                withHead(open(1, "APP-1", "patch-1", T0, false), "red"),
                withHead(open(2, "APP-2", "patch-1", T0, false), "green"),
                withHead(open(3, "APP-3", "other", T0, false), "green")));
        checkRuns("red", "failure");
        checkRuns("green", "success");
        sync.poll();
        assertThat(List.of(checksOf(1), checksOf(2), checksOf(3)))
                .containsExactly(CheckState.FAILURE, CheckState.SUCCESS, CheckState.SUCCESS);
        verify(github, times(1)).checkRuns("Acme/App", TOKEN, "green", 1);

        // the head of #2 moves on while the result of its old commit is on the way
        pages(page(T0, true));
        when(github.checkRuns("Acme/App", TOKEN, "green", 1)).thenAnswer(invocation -> {
            pullRequestService.upsert(projectId, new PullRequestSnapshot(42, "Acme/App", 2, "APP-2",
                    PullRequestState.OPEN, false, "patch-1", "main", "new", now, null));
            return checks(true, "failure");
        });
        pollAfter(GithubSync.INTERVAL);

        assertThat(List.of(checksOf(2), checksOf(3))).containsExactly(CheckState.NONE, CheckState.FAILURE);
    }

    @Test
    void aFailedChecksRequestKeepsTheLastResultAndBacksOffWithoutUndoingTheScan() {
        long id = connect("APP");
        pages(page(T0, true, open(1, "APP-1", "a", T0, false)));
        checkRuns("sha1", "success");
        sync.poll();

        doThrow(new GithubException(ErrorCode.UPSTREAM)).when(github).checkRuns("Acme/App", TOKEN, "sha1", 1);
        Instant scanned = T0.plus(GithubSync.INTERVAL);
        pages(page(scanned, true));
        pollAfter(GithubSync.INTERVAL);
        assertThat(connection(id)).containsEntry("cursor_at", scanned).containsEntry("last_success_at", T0)
                .containsEntry("failures", 1).containsEntry("error_code", "UPSTREAM");
        pollAfter(Duration.ofMinutes(1));
        assertThat(connection(id)).containsEntry("failures", 2)
                .containsEntry("next_attempt_at", now.plus(Duration.ofMinutes(2)));
        assertThat(checksOf(1)).isEqualTo(CheckState.SUCCESS);

        doReturn(checks(true, "failure")).when(github).checkRuns("Acme/App", TOKEN, "sha1", 1);
        pollAfter(Duration.ofMinutes(2));
        assertThat(checksOf(1)).isEqualTo(CheckState.FAILURE);
        assertThat(connection(id)).containsEntry("failures", 0).containsEntry("error_code", null)
                .containsEntry("last_success_at", now);
    }

    @Test
    void aDisconnectDuringAChecksRequestDiscardsTheResult() {
        long id = connect("APP");
        pages(page(T0, true, open(1, "APP-1", "a", T0, false)));
        when(github.checkRuns("Acme/App", TOKEN, "sha1", 1)).thenAnswer(invocation -> {
            service.disconnect(admin, "APP", id);
            return checks(true, "success");
        });

        sync.poll();

        assertThat(checksOf(1)).isEqualTo(CheckState.NONE);
        assertThat(connection(id)).containsEntry("last_success_at", null).containsEntry("next_attempt_at", null);
    }

    @Test
    void triggersAreCoalescedUntilTheQueuedPollStarts() {
        // earlier tests queued polls on the mock scheduler that never started
        ((AtomicBoolean) ReflectionTestUtils.getField(sync, "wakeQueued")).set(false);
        sync.wake();
        sync.wake();
        connect("APP");

        ArgumentCaptor<Runnable> poll = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).schedule(poll.capture(), any(Instant.class));
        pages(page(T0, true));
        poll.getValue().run();
        verify(github).pullRequests(anyString(), anyString(), anyInt());

        sync.wake();
        verify(scheduler, times(2)).schedule(any(Runnable.class), any(Instant.class));
    }

    /** Connects the repository with the mocked token check; the connection is due now. */
    private long connect(String projectKey) {
        when(github.probe("acme/app", TOKEN)).thenReturn(APP);
        return service.connect(admin, projectKey, new ConnectRepositoryCommand("acme/app", TOKEN)).connection().id();
    }

    private void pages(GithubClient.PullRequestPage... pages) {
        for (int i = 0; i < pages.length; i++) {
            when(github.pullRequests("Acme/App", TOKEN, i + 1)).thenReturn(pages[i]);
        }
    }

    private void pollAfter(Duration duration) {
        now = now.plus(duration);
        sync.poll();
    }

    private void checkRuns(String sha, String... runs) {
        when(github.checkRuns("Acme/App", TOKEN, sha, 1)).thenReturn(checks(true, runs));
    }

    /** A page of check runs, each given by its conclusion, or by its status if it is unfinished. */
    private static GithubClient.CheckRunPage checks(boolean last, String... runs) {
        return new GithubClient.CheckRunPage(Stream.of(runs)
                .map(run -> List.of("queued", "in_progress").contains(run)
                        ? new GithubClient.CheckRun(run, null) : new GithubClient.CheckRun("completed", run))
                .toList(), last);
    }

    private CheckState checksOf(long number) {
        entityManager.flush();
        return jdbc.sql("select checks from pull_request where number = ?").param(number).query(CheckState.class).single();
    }

    private static GithubClient.PullRequest withHead(GithubClient.PullRequest p, String sha) {
        return new GithubClient.PullRequest(p.number(), p.title(), p.state(), p.draft(),
                new GithubClient.Ref(p.head().ref(), sha), p.base(), p.updatedAt(), p.mergedAt());
    }

    private static GithubClient.PullRequestPage page(Instant serverTime, boolean last, GithubClient.PullRequest... pullRequests) {
        return new GithubClient.PullRequestPage(List.of(pullRequests), last, serverTime);
    }

    private static GithubClient.PullRequest open(long number, String title, String headRef, Instant updatedAt, boolean draft) {
        return pullRequest(number, title, "open", headRef, updatedAt, draft, null);
    }

    private static GithubClient.PullRequest closed(long number, String title, String headRef, Instant updatedAt) {
        return pullRequest(number, title, "closed", headRef, updatedAt, false, null);
    }

    private static GithubClient.PullRequest merged(long number, String title, String headRef, Instant updatedAt) {
        return pullRequest(number, title, "closed", headRef, updatedAt, false, updatedAt);
    }

    private static GithubClient.PullRequest pullRequest(long number, String title, String state, String headRef,
            Instant updatedAt, boolean draft, Instant mergedAt) {
        return new GithubClient.PullRequest(number, title, state, draft, new GithubClient.Ref(headRef, "sha" + number),
                new GithubClient.Ref("main", "base"), updatedAt, mergedAt);
    }

    /** Ticket number and pull request number of each link. */
    private List<Tuple> links() {
        entityManager.flush();
        return jdbc.sql("""
                        select t.number, p.number from ticket_pull_request l
                        join ticket t on t.id = l.ticket_id join pull_request p on p.id = l.pull_request_id""")
                .query((rs, n) -> tuple(rs.getInt(1), rs.getLong(2)))
                .list();
    }

    /** The sync columns of the connection, timestamps as instants. */
    private Map<String, Object> connection(long id) {
        entityManager.flush();
        return jdbc.sql("""
                        select baseline_at, cursor_at, last_success_at, next_attempt_at, failures, error_code
                        from github_connection where id = ?""")
                .param(id)
                .query((rs, n) -> {
                    Map<String, Object> row = new HashMap<>();
                    for (String column : List.of("baseline_at", "cursor_at", "last_success_at", "next_attempt_at")) {
                        Timestamp value = rs.getTimestamp(column);
                        row.put(column, value == null ? null : value.toInstant());
                    }
                    row.put("failures", rs.getInt("failures"));
                    row.put("error_code", rs.getString("error_code"));
                    return row;
                })
                .single();
    }
}
