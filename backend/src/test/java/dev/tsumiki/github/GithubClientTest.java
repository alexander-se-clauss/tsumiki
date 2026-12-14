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
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GithubClient client = new GithubClient(builder);

    @Test
    void probesMetadataPullRequestsAndChecksOnGithubWithTheToken() {
        expect(REPOSITORY).andRespond(withSuccess(
                "{\"id\":42,\"full_name\":\"acme/app\",\"default_branch\":\"release/1\",\"private\":true}",
                MediaType.APPLICATION_JSON));
        expect(REPOSITORY + "/pulls?state=all&per_page=1").andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        // an empty repository answers 409 here; the branch name is one encoded path segment
        expect(REPOSITORY + "/commits/release%2F1/check-runs?per_page=1").andRespond(withStatus(HttpStatus.CONFLICT));

        assertThat(client.probe("Acme/App", TOKEN)).isEqualTo(new GithubClient.Repository(42, "acme/app", "release/1"));
        server.verify();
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
