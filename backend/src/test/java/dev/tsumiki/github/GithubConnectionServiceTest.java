package dev.tsumiki.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.UnavailableException;
import dev.tsumiki.common.UserType;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.ticket.PullRequestService;
import dev.tsumiki.ticket.PullRequestSnapshot;
import dev.tsumiki.ticket.PullRequestState;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/** Connection rules against a mocked GitHub; authorization and HTTP mapping are in GithubApiTest. */
@IntegrationTest
@Transactional
@TestPropertySource(properties = "tsumiki.github.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class GithubConnectionServiceTest {

    private static final String TOKEN = "github_pat_first";
    private static final String NEW_TOKEN = "github_pat_second";
    private static final GithubClient.Repository APP = new GithubClient.Repository(42, "Acme/App", "main");
    private static final GithubClient.Repository ZOO = new GithubClient.Repository(43, "acme/zoo", "main");

    @MockitoBean
    GithubClient github;

    @Autowired
    GithubConnectionService service;

    @Autowired
    TokenCipher cipher;

    @Autowired
    PullRequestService pullRequestService;

    @Autowired
    TestData data;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    EntityManager entityManager;

    long projectId;
    Actor admin;

    @BeforeEach
    void createProjectAndAdmin() {
        projectId = data.project("APP");
        admin = new Actor(data.human("root"), "root", UserType.HUMAN, true);
    }

    @Test
    void connectsSeveralRepositoriesWithEncryptedTokensDueImmediately() {
        when(github.probe("acme/app", TOKEN)).thenReturn(APP);
        when(github.probe("acme/zoo", TOKEN)).thenReturn(ZOO);
        Instant before = Instant.now();

        assertThat(service.test(admin, "APP", new ConnectRepositoryCommand("acme/app", TOKEN)).repository())
                .isEqualTo("Acme/App");
        assertThat(data.count("github_connection", "true")).isZero();

        ConnectResult app = service.connect(admin, "APP", new ConnectRepositoryCommand("acme/app", TOKEN));
        service.connect(admin, "APP", new ConnectRepositoryCommand("acme/zoo", TOKEN));

        assertThat(app.created()).isTrue();
        assertThat(app.connection().repository()).isEqualTo("Acme/App");
        assertThat(app.connection().state()).isEqualTo(ConnectionState.IMPORTING);
        assertThat(app.connection().nextAttemptAt()).isBetween(before, Instant.now());
        Row row = row(app.connection().id());
        assertThat(new String(row.ciphertext(), StandardCharsets.ISO_8859_1)).doesNotContain(TOKEN);
        assertThat(cipher.decrypt(projectId, 42, new TokenCipher.Encrypted(row.nonce(), row.ciphertext()))).isEqualTo(TOKEN);
        assertThat(service.list(admin, "APP")).satisfies(list -> {
            assertThat(list.configured()).isTrue();
            assertThat(list.repositories()).extracting(ConnectionView::repository).containsExactly("Acme/App", "acme/zoo");
        });

        when(github.probe("ACME/APP", TOKEN)).thenReturn(APP);
        assertThatThrownBy(() -> service.connect(admin, "APP", new ConnectRepositoryCommand("ACME/APP", TOKEN)))
                .isInstanceOf(ConflictException.class);
        assertThat(data.count("github_connection", "true")).isEqualTo(2);
    }

    @Test
    void rejectedCredentialsAndAccessStoreNothingAndNameNoSecret() {
        when(github.probe("acme/app", TOKEN)).thenThrow(new GithubException(ErrorCode.CREDENTIALS));
        when(github.probe("acme/zoo", TOKEN)).thenThrow(new GithubException(ErrorCode.ACCESS));
        when(github.probe("acme/down", TOKEN)).thenThrow(new GithubException(ErrorCode.NETWORK));

        assertThatThrownBy(() -> service.connect(admin, "APP", new ConnectRepositoryCommand("acme/app", TOKEN)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.field()).isEqualTo("token"))
                .message().doesNotContain(TOKEN);
        assertThatThrownBy(() -> service.connect(admin, "APP", new ConnectRepositoryCommand("acme/zoo", TOKEN)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.field()).isEqualTo("repository"));
        assertThatThrownBy(() -> service.test(admin, "APP", new ConnectRepositoryCommand("acme/down", TOKEN)))
                .isInstanceOf(UnavailableException.class);
        assertThat(data.count("github_connection", "true")).isZero();
        assertThat(new ConnectRepositoryCommand("acme/app", TOKEN).toString()).doesNotContain(TOKEN);
    }

    @Test
    void replacingTheTokenKeepsProgressAndAFailedReplacementKeepsThePreviousToken() {
        long id = connectApp();
        jdbc.sql("update github_connection set baseline_at = now(), cursor_at = now() where id = ?").param(id).update();
        entityManager.clear();

        when(github.probe("Acme/App", NEW_TOKEN)).thenReturn(new GithubClient.Repository(42, "acme/app-renamed", "main"));
        ConnectionView replaced = service.replaceToken(admin, "APP", id, new ReplaceTokenCommand(NEW_TOKEN));

        assertThat(replaced.repository()).isEqualTo("acme/app-renamed");
        assertThat(replaced.state()).isEqualTo(ConnectionState.CONNECTED);
        Row row = row(id);
        assertThat(row.generation()).isEqualTo(2);
        assertThat(data.count("github_connection", "baseline_at is not null and cursor_at is not null")).isOne();
        assertThat(cipher.decrypt(projectId, 42, new TokenCipher.Encrypted(row.nonce(), row.ciphertext()))).isEqualTo(NEW_TOKEN);

        when(github.probe("acme/app-renamed", "rejected")).thenThrow(new GithubException(ErrorCode.CREDENTIALS));
        when(github.probe("acme/app-renamed", "other")).thenReturn(new GithubClient.Repository(99, "acme/app-renamed", "main"));
        assertThatThrownBy(() -> service.replaceToken(admin, "APP", id, new ReplaceTokenCommand("rejected")))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.replaceToken(admin, "APP", id, new ReplaceTokenCommand("other")))
                .isInstanceOf(ConflictException.class);
        assertThat(row(id)).usingRecursiveComparison().isEqualTo(row);
    }

    @Test
    void disconnectErasesTheTokenAndReconnectReusesTheRowForAFullImport() {
        long id = connectApp();
        pullRequestService.upsert(projectId, new PullRequestSnapshot(42, "Acme/App", 1, "Fix", PullRequestState.OPEN,
                false, "fix", "main", "abc", Instant.parse("2026-12-01T10:00:00Z"), null));
        jdbc.sql("update github_connection set baseline_at = now(), cursor_at = now() where id = ?").param(id).update();
        entityManager.clear();

        service.disconnect(admin, "APP", id);
        service.disconnect(admin, "APP", id);

        Row disconnected = row(id);
        assertThat(disconnected.ciphertext()).isNull();
        assertThat(disconnected.nonce()).isNull();
        assertThat(disconnected.generation()).isEqualTo(2);
        assertThat(data.count("github_connection", "next_attempt_at is null")).isOne();
        assertThat(data.count("pull_request", "disconnected")).isOne();
        assertThat(service.list(admin, "APP").repositories()).singleElement()
                .extracting(ConnectionView::state).isEqualTo(ConnectionState.DISCONNECTED);
        assertThatThrownBy(() -> service.replaceToken(admin, "APP", id, new ReplaceTokenCommand(NEW_TOKEN)))
                .isInstanceOf(ConflictException.class);

        when(github.probe("acme/app", NEW_TOKEN)).thenReturn(APP);
        ConnectResult reconnected = service.connect(admin, "APP", new ConnectRepositoryCommand("acme/app", NEW_TOKEN));

        assertThat(reconnected.created()).isFalse();
        assertThat(reconnected.connection().id()).isEqualTo(id);
        assertThat(reconnected.connection().state()).isEqualTo(ConnectionState.IMPORTING);
        assertThat(row(id).generation()).isEqualTo(3);
        assertThat(data.count("github_connection", "baseline_at is null and cursor_at is null")).isOne();
    }

    @Test
    void anotherRepositoryCannotTakeTheNameOfAConnectedOne() {
        long id = connectApp();
        when(github.probe("acme/app", NEW_TOKEN)).thenReturn(new GithubClient.Repository(99, "acme/app", "main"));

        assertThatThrownBy(() -> service.connect(admin, "APP", new ConnectRepositoryCommand("acme/app", NEW_TOKEN)))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Another GitHub repository");
        assertThat(service.list(admin, "APP").repositories()).extracting(ConnectionView::id).containsExactly(id);
    }

    @Test
    void aDisconnectDuringTheTokenCheckWinsOverTheReplacement() {
        long id = connectApp();
        when(github.probe("Acme/App", NEW_TOKEN)).thenAnswer(invocation -> {
            service.disconnect(admin, "APP", id);
            return APP;
        });

        assertThatThrownBy(() -> service.replaceToken(admin, "APP", id, new ReplaceTokenCommand(NEW_TOKEN)))
                .isInstanceOf(ConflictException.class);
        assertThat(row(id).ciphertext()).isNull();
    }

    private long connectApp() {
        when(github.probe("acme/app", TOKEN)).thenReturn(APP);
        return service.connect(admin, "APP", new ConnectRepositoryCommand("acme/app", TOKEN)).connection().id();
    }

    /** The stored secret fields and generation, after writing pending changes. */
    private Row row(long id) {
        entityManager.flush();
        return jdbc.sql("select token_ciphertext, nonce, generation from github_connection where id = ?")
                .param(id)
                .query((rs, n) -> new Row(rs.getBytes(1), rs.getBytes(2), rs.getLong(3)))
                .single();
    }

    private record Row(byte[] ciphertext, byte[] nonce, long generation) {
    }
}
