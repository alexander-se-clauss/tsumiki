package dev.tsumiki.github;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Read-only calls to the GitHub REST API. Requests go to {@code https://api.github.com} only, with
 * owner and repository as encoded URI variables and without following redirects, so the token is
 * never sent anywhere else. Every failure becomes a {@link GithubException} with a sanitized code;
 * response bodies are never kept.
 */
@Component
class GithubClient {

    static final String API = "https://api.github.com";
    private static final Pattern FULL_NAME = Pattern.compile(ConnectRepositoryCommand.REPOSITORY_PATTERN);

    private final RestClient rest;

    @Autowired
    GithubClient() {
        this(RestClient.builder().requestFactory(requestFactory()));
    }

    /** For tests, which bind a mock server to the builder. */
    GithubClient(RestClient.Builder builder) {
        this.rest = builder
                .baseUrl(API)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeader("User-Agent", "tsumiki")
                .defaultStatusHandler(status -> !status.is2xxSuccessful(), (request, response) -> {
                    throw new GithubException(classify(response));
                })
                .build();
    }

    /**
     * Checks that the token can read the repository's metadata, pull requests and checks, and
     * returns the repository's GitHub identity.
     */
    Repository probe(String repository, String token) {
        String[] name = repository.split("/");
        try {
            Repository found = rest.get().uri("/repos/{owner}/{repo}", name[0], name[1])
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve().body(Repository.class);
            if (found == null || found.fullName() == null || !FULL_NAME.matcher(found.fullName()).matches()) {
                throw new GithubException(ErrorCode.UPSTREAM);
            }
            rest.get().uri("/repos/{owner}/{repo}/pulls?state=all&per_page=1", name[0], name[1])
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve().toBodilessEntity();
            rest.get().uri("/repos/{owner}/{repo}/commits/{ref}/check-runs?per_page=1", name[0], name[1], found.defaultBranch())
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    // an empty repository has no commits to check yet
                    .onStatus(status -> status.value() == HttpStatus.CONFLICT.value(), (request, response) -> { })
                    .toBodilessEntity();
            return found;
        } catch (ResourceAccessException e) {
            throw new GithubException(ErrorCode.NETWORK);
        } catch (RestClientException e) {
            throw new GithubException(ErrorCode.UPSTREAM);
        }
    }

    private static ErrorCode classify(ClientHttpResponse response) throws IOException {
        int status = response.getStatusCode().value();
        boolean rateLimited = "0".equals(response.getHeaders().getFirst("x-ratelimit-remaining"))
                || response.getHeaders().containsHeader("retry-after");
        if (status == 401) {
            return ErrorCode.CREDENTIALS;
        }
        if (status == 429 || (status == 403 && rateLimited)) {
            return ErrorCode.RATE_LIMIT;
        }
        // a redirect means the repository was renamed or moved; the caller has to use the new name
        if (status == 403 || status == 404 || response.getStatusCode().is3xxRedirection()) {
            return ErrorCode.ACCESS;
        }
        return ErrorCode.UPSTREAM;
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(30));
        return factory;
    }

    /** A repository's immutable ID, canonical {@code owner/name} and default branch. */
    record Repository(long id, @JsonProperty("full_name") String fullName, @JsonProperty("default_branch") String defaultBranch) {
    }
}
