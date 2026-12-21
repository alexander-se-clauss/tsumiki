package dev.tsumiki.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseActions;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

class GithubClientTest {

    private static final String TOKEN = "github_pat_secret";
    private static final String REPOSITORY = "https://api.github.com/repos/Acme/App";
    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GithubClient client = new GithubClient(builder, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void probesOnlyMetadataAndPullRequestsOnGithubWithTheToken() {
        expect(REPOSITORY).andRespond(withSuccess(
                "{\"id\":42,\"full_name\":\"acme/app\",\"default_branch\":\"release/1\",\"private\":true}",
                MediaType.APPLICATION_JSON));
        expect(REPOSITORY + "/pulls?state=all&per_page=1").andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(client.probe("Acme/App", TOKEN)).isEqualTo(new GithubClient.Repository(42, "acme/app", "release/1"));
        server.verify();
    }

    @Test
    void probeRejectsATokenWithoutPullRequestAccess() {
        expect(REPOSITORY).andRespond(withSuccess(
                "{\"id\":42,\"full_name\":\"acme/app\",\"default_branch\":\"main\"}", MediaType.APPLICATION_JSON));
        expect(REPOSITORY + "/pulls?state=all&per_page=1").andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.probe("Acme/App", TOKEN)).isInstanceOfSatisfying(GithubException.class,
                e -> assertThat(e.code()).isEqualTo(ErrorCode.ACCESS));
    }

    @Test
    void readsAPageOfPullRequestsWithGithubTimeAndWhetherMoreFollow() {
        HttpHeaders headers = new HttpHeaders();
        // the next page is requested by number, never through the URL GitHub sends
        headers.add(HttpHeaders.LINK, "<https://evil.example/?page=3>; rel=\"next\", <https://api.github.com/x>; rel=\"last\"");
        headers.add(HttpHeaders.DATE, "Mon, 14 Dec 2026 11:59:30 GMT");
        expect(REPOSITORY + "/pulls?state=all&sort=updated&direction=desc&per_page=100&page=2").andRespond(withSuccess("""
                [{"number":12,"title":"APP-1 Fix","state":"closed","draft":false,"merged_at":"2026-12-14T11:00:00Z",
                  "updated_at":"2026-12-14T11:05:00Z","head":{"ref":"app-1","sha":"abc","repo":null},
                  "base":{"ref":"main","sha":"def"},"body":"ignored"}]""", MediaType.APPLICATION_JSON).headers(headers));
        expect(REPOSITORY + "/pulls?state=all&sort=updated&direction=desc&per_page=100&page=3")
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(client.pullRequests("Acme/App", TOKEN, 2)).isEqualTo(new GithubClient.PullRequestPage(
                List.of(new GithubClient.PullRequest(12, "APP-1 Fix", "closed", false,
                        new GithubClient.Ref("app-1", "abc"), new GithubClient.Ref("main", "def"),
                        Instant.parse("2026-12-14T11:05:00Z"), Instant.parse("2026-12-14T11:00:00Z"))),
                false, Instant.parse("2026-12-14T11:59:30Z")));
        assertThat(client.pullRequests("Acme/App", TOKEN, 3)).satisfies(page -> {
            assertThat(page.last()).isTrue();
            assertThat(page.serverTime()).isEqualTo(NOW);
        });
        server.verify();
    }

    @Test
    void readsPagesOfCheckRunsAndNoneForACommitGithubDoesNotKnow() {
        String checkRuns = REPOSITORY + "/commits/abc/check-runs?filter=latest&per_page=100&page=";
        expect(checkRuns + 1).andRespond(withSuccess("""
                {"total_count":101,"check_runs":[
                  {"id":1,"name":"build","status":"completed","conclusion":"success"},
                  {"id":2,"name":"test","status":"in_progress","conclusion":null}]}""", MediaType.APPLICATION_JSON)
                .header(HttpHeaders.LINK, "<https://evil.example/?page=2>; rel=\"next\""));
        expect(checkRuns + 2).andRespond(withSuccess("{\"total_count\":101,\"check_runs\":[]}", MediaType.APPLICATION_JSON));
        expect(checkRuns + 1).andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .contentType(MediaType.APPLICATION_JSON).body("{\"message\":\"No commit found for SHA: abc\"}"));

        assertThat(client.checkRuns("Acme/App", TOKEN, "abc", 1)).isEqualTo(new GithubClient.CheckRunPage(List.of(
                new GithubClient.CheckRun("completed", "success"), new GithubClient.CheckRun("in_progress", null)), false));
        GithubClient.CheckRunPage none = new GithubClient.CheckRunPage(List.of(), true);
        assertThat(client.checkRuns("Acme/App", TOKEN, "abc", 2)).isEqualTo(none);
        assertThat(client.checkRuns("Acme/App", TOKEN, "abc", 1)).isEqualTo(none);
        server.verify();
    }

    @Test
    void rateLimitsCarryGithubsDeadline() {
        expect(REPOSITORY).andRespond(withStatus(HttpStatus.FORBIDDEN)
                .header("x-ratelimit-remaining", "0").header("x-ratelimit-reset", "1797250000"));
        expect(REPOSITORY).andRespond(withTooManyRequests().header(HttpHeaders.RETRY_AFTER, "120"));

        assertThatThrownBy(() -> client.repository("Acme/App", TOKEN)).isInstanceOfSatisfying(GithubException.class,
                e -> assertThat(e.retryAt()).isEqualTo(Instant.ofEpochSecond(1797250000)));
        assertThatThrownBy(() -> client.repository("Acme/App", TOKEN)).isInstanceOfSatisfying(GithubException.class,
                e -> assertThat(e.retryAt()).isEqualTo(NOW.plusSeconds(120)));
    }

    @ParameterizedTest
    @MethodSource("failures")
    void mapsFailuresToSanitizedCodes(ResponseCreator response, ErrorCode code) {
        expect(REPOSITORY).andRespond(response);

        assertThatThrownBy(() -> client.probe("Acme/App", TOKEN))
                .isInstanceOfSatisfying(GithubException.class, e -> assertThat(e.code()).isEqualTo(code))
                .hasMessage(code.name());
    }

    static Stream<Arguments> failures() {
        return Stream.of(
                Arguments.of(withUnauthorizedRequest(), ErrorCode.CREDENTIALS),
                Arguments.of(withStatus(HttpStatus.NOT_FOUND).body("{\"message\":\"Not Found\"}"), ErrorCode.ACCESS),
                Arguments.of(withStatus(HttpStatus.FORBIDDEN), ErrorCode.ACCESS),
                Arguments.of(withStatus(HttpStatus.MOVED_PERMANENTLY).location(URI.create("https://evil.example/")),
                        ErrorCode.ACCESS),
                Arguments.of(withStatus(HttpStatus.FORBIDDEN).header("x-ratelimit-remaining", "0"), ErrorCode.RATE_LIMIT),
                Arguments.of(withTooManyRequests(), ErrorCode.RATE_LIMIT),
                Arguments.of(withServerError(), ErrorCode.UPSTREAM),
                Arguments.of(withSuccess("<html>", MediaType.TEXT_HTML), ErrorCode.UPSTREAM),
                Arguments.of(withException(new IOException("connection reset")), ErrorCode.NETWORK));
    }

    private ResponseActions expect(String uri) {
        return server.expect(requestTo(uri))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(header("Accept", "application/vnd.github+json"))
                .andExpect(header("X-GitHub-Api-Version", "2022-11-28"));
    }
}
