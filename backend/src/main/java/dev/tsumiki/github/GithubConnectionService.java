package dev.tsumiki.github;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.ForbiddenException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.UnavailableException;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.ticket.PullRequestService;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Admin management of the GitHub repositories of a project, one encrypted token each. Only admins
 * may use it; for non-members the project does not exist. Calls to GitHub run outside of
 * transactions; the write afterwards locks the connection and rechecks its generation, so a
 * disconnect or token change that happened in between wins and the stale write is rejected.
 * Connecting, replacing a token and requesting a sync wake the {@link GithubSync} after committing.
 */
@Service
@RequiredArgsConstructor
public class GithubConnectionService {

    private final GithubConnectionRepository connections;
    private final GithubClient github;
    private final TokenCipher cipher;
    private final ProjectService projectService;
    private final PullRequestService pullRequestService;
    private final GithubSync sync;
    private final TransactionTemplate transactions;
    private final Clock clock;

    /** All connections of the project, disconnected ones included. Works without an encryption key. */
    @Transactional(readOnly = true)
    public RepositoriesView list(Actor actor, String projectKey) {
        long projectId = requireAdmin(actor, projectKey);
        return new RepositoriesView(cipher.configured(), connections.findByProjectIdOrderByRepositoryAscIdAsc(projectId)
                .stream().map(this::toView).toList());
    }

    /** Checks that the token can read the repository, without storing anything. */
    public TestedRepositoryView test(Actor actor, String projectKey, ConnectRepositoryCommand command) {
        requireAdmin(actor, projectKey);
        return new TestedRepositoryView(probe(command.repository(), command.token()).fullName());
    }

    /**
     * Connects a repository after checking the token, or reconnects a disconnected connection of
     * the same GitHub repository, which then imports everything again. Due for sync immediately. A
     * disconnected connection of another GitHub repository with the same name is left alone.
     */
    public ConnectResult connect(Actor actor, String projectKey, ConnectRepositoryCommand command) {
        long projectId = requireAdmin(actor, projectKey);
        GithubClient.Repository repository = probe(command.repository(), command.token());
        ConnectResult result;
        try {
            result = transactions.execute(status -> store(projectId, repository, command.token()));
        } catch (DataIntegrityViolationException e) {
            // a concurrent request connected the same repository first
            throw new ConflictException("Repository " + repository.fullName() + " is already connected");
        }
        sync.wake();
        return result;
    }

    /**
     * Replaces the token of a connected repository after checking it against the same GitHub
     * repository. Keeps the sync progress; a failed check keeps the previous token.
     */
    public ConnectionView replaceToken(Actor actor, String projectKey, long id, ReplaceTokenCommand command) {
        long projectId = requireAdmin(actor, projectKey);
        GithubConnectionEntity current = transactions.execute(status -> connections.findByIdAndProjectId(id, projectId)
                .orElseThrow(() -> notFound(id)));
        if (!current.isConnected()) {
            throw new ConflictException("The repository is disconnected, connect it again instead");
        }
        long generation = current.getGeneration();
        long repositoryId = current.getRepositoryId();
        GithubClient.Repository repository = probe(current.getRepository(), command.token());
        if (repository.id() != repositoryId) {
            throw translate(ErrorCode.IDENTITY);
        }
        ConnectionView replaced = transactions.execute(status -> {
            GithubConnectionEntity connection = connections.findLocked(id, projectId).orElseThrow(() -> notFound(id));
            if (connection.getGeneration() != generation || !connection.isConnected()) {
                throw new ConflictException("The connection was changed concurrently, please retry");
            }
            connection.setRepository(repository.fullName());
            connection.setGeneration(generation + 1);
            storeToken(connection, command.token());
            return toView(connection);
        });
        sync.wake();
        return replaced;
    }

    /**
     * Makes the connection due now, also when it is paused or backing off, but not before a rate
     * limit deadline of GitHub. A sync that is already running counts as the requested one.
     */
    public void requestSync(Actor actor, String projectKey, long id) {
        long projectId = requireAdmin(actor, projectKey);
        if (!cipher.configured()) {
            throw translate(ErrorCode.KEY);
        }
        transactions.executeWithoutResult(status -> {
            GithubConnectionEntity connection = connections.findLocked(id, projectId).orElseThrow(() -> notFound(id));
            if (!connection.isConnected()) {
                throw new ConflictException("The repository is disconnected, connect it again instead");
            }
            Instant now = clock.instant();
            Instant next = connection.getNextAttemptAt();
            if (connection.getErrorCode() != ErrorCode.RATE_LIMIT || next == null || !next.isAfter(now)) {
                connection.setNextAttemptAt(now);
            }
        });
        sync.wake();
    }

    /**
     * Disconnects the repository: erases the token, invalidates pending sync work and marks its
     * pull requests as disconnected; history and links stay. Works without an encryption key.
     */
    @Transactional
    public void disconnect(Actor actor, String projectKey, long id) {
        long projectId = requireAdmin(actor, projectKey);
        GithubConnectionEntity connection = connections.findLocked(id, projectId).orElseThrow(() -> notFound(id));
        if (!connection.isConnected()) {
            return;
        }
        connection.setTokenCiphertext(null);
        connection.setNonce(null);
        connection.setGeneration(connection.getGeneration() + 1);
        connection.setNextAttemptAt(null);
        connection.setFailures(0);
        connection.setErrorCode(null);
        pullRequestService.setDisconnected(projectId, connection.getRepositoryId(), true);
    }

    private ConnectResult store(long projectId, GithubClient.Repository repository, String token) {
        GithubConnectionEntity connection = null;
        for (GithubConnectionEntity match : connections.findLockedMatching(projectId, repository.id(), repository.fullName())) {
            if (match.getRepositoryId() == repository.id()) {
                connection = match;
            } else if (match.isConnected()) {
                throw new ConflictException("Another GitHub repository is connected as " + match.getRepository());
            }
        }
        if (connection != null && connection.isConnected()) {
            throw new ConflictException("Repository " + repository.fullName() + " is already connected");
        }
        boolean created = connection == null;
        if (created) {
            connection = new GithubConnectionEntity(projectId, repository.id(), repository.fullName());
        } else {
            // a reconnect imports all pull requests again, like a new connection
            connection.setRepository(repository.fullName());
            connection.setGeneration(connection.getGeneration() + 1);
            connection.setBaselineAt(null);
            connection.setCursorAt(null);
        }
        storeToken(connection, token);
        connections.saveAndFlush(connection);
        return new ConnectResult(toView(connection), created);
    }

    /** Encrypts the token for the connection and makes it due for sync now, without old errors. */
    private void storeToken(GithubConnectionEntity connection, String token) {
        TokenCipher.Encrypted encrypted;
        try {
            encrypted = cipher.encrypt(connection.getProjectId(), connection.getRepositoryId(), token);
        } catch (GithubException e) {
            throw translate(e.code());
        }
        connection.setNonce(encrypted.nonce());
        connection.setTokenCiphertext(encrypted.ciphertext());
        connection.setNextAttemptAt(clock.instant());
        connection.setFailures(0);
        connection.setErrorCode(null);
    }

    /** The repository as GitHub identifies it, if the token can read it; needs a usable key first. */
    private GithubClient.Repository probe(String repository, String token) {
        if (!cipher.configured()) {
            throw translate(ErrorCode.KEY);
        }
        try {
            return github.probe(repository, token);
        } catch (GithubException e) {
            throw translate(e.code());
        }
    }

    private long requireAdmin(Actor actor, String projectKey) {
        long projectId = projectService.requireMember(actor, projectKey).id();
        if (!actor.admin()) {
            throw new ForbiddenException("Only admins can manage GitHub repositories");
        }
        return projectId;
    }

    private static RuntimeException translate(ErrorCode code) {
        return switch (code) {
            case CREDENTIALS -> new ValidationException("token", "was rejected by GitHub");
            case ACCESS -> new ValidationException("repository",
                    "was not found, or the token cannot read its metadata, pull requests and checks");
            case IDENTITY -> new ConflictException("The repository is no longer the connected GitHub repository");
            case RATE_LIMIT -> new UnavailableException("GitHub rate limit reached, please try again later");
            case NETWORK -> new UnavailableException("GitHub is not reachable");
            case UPSTREAM -> new UnavailableException("GitHub answered unexpectedly, please try again later");
            case KEY -> new UnavailableException("GitHub connections need a valid TSUMIKI_GITHUB_ENCRYPTION_KEY");
        };
    }

    private static NotFoundException notFound(long id) {
        return new NotFoundException("Repository connection " + id + " not found");
    }

    private ConnectionView toView(GithubConnectionEntity connection) {
        ConnectionState state;
        if (!connection.isConnected()) {
            state = ConnectionState.DISCONNECTED;
        } else if (sync.isRunning(connection.getId())) {
            state = ConnectionState.SYNCING;
        } else if (connection.getErrorCode() != null) {
            state = ConnectionState.ERROR;
        } else if (connection.getBaselineAt() == null) {
            state = ConnectionState.IMPORTING;
        } else {
            state = ConnectionState.CONNECTED;
        }
        return new ConnectionView(connection.getId(), connection.getRepository(), state, connection.getLastSuccessAt(),
                connection.getNextAttemptAt(), connection.getErrorCode());
    }
}
