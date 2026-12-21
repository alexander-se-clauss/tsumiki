package dev.tsumiki.github;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Read-only calls to the GitHub REST API. Requests go to {@code https://api.github.com} only, with
 * owner and repository as encoded URI variables and without following redirects, so the token is
 * never sent anywhere else. Pagination is built locally from page numbers; the {@code Link} header
 * only tells whether there is a next page. Every failure becomes a {@link GithubException} with a
 * sanitized code; response bodies are never kept.
 */
@Component
class GithubClient {

    static final String API = "https://api.github.com";
    private static final Pattern FULL_NAME = Pattern.compile(ConnectRepositoryCommand.REPOSITORY_PATTERN);

    private static final ParameterizedTypeReference<List<PullRequest>> PULL_REQUESTS = new ParameterizedTypeReference<>() {
    };

    private final RestClient rest;
    private final Clock clock;

    @Autowired
    GithubClient(Clock clock) {
        this(RestClient.builder().requestFactory(requestFactory()), clock);
    }

    /** For tests, which bind a mock server to the builder. */
    GithubClient(RestClient.Builder builder, Clock clock) {
        this.clock = clock;
        this.rest = builder
                .baseUrl(API)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeader("User-Agent", "tsumiki")
                .defaultStatusHandler(status -> !status.is2xxSuccessful(), (request, response) -> {
                    throw classify(response);
                })
                .build();
    }

    /**
     * Checks that the token can read the repository's metadata, pull requests and checks, and
     * returns the repository's GitHub identity.
     */
    Repository probe(String repository, String token) {
        Repository found = repository(repository, token);
        String[] name = repository.split("/");
        call(() -> rest.get().uri("/repos/{owner}/{repo}/pulls?state=all&per_page=1", name[0], name[1])
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().toBodilessEntity());
        call(() -> rest.get().uri("/repos/{owner}/{repo}/commits/{ref}/check-runs?per_page=1", name[0], name[1], found.defaultBranch())
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                // an empty repository has no commits to check yet
                .onStatus(status -> status.value() == HttpStatus.CONFLICT.value(), (request, response) -> { })
                .toBodilessEntity());
        return found;
    }

    /** The repository's GitHub identity, if the token can read its metadata. */
    Repository repository(String repository, String token) {
        String[] name = repository.split("/");
        Repository found = call(() -> rest.get().uri("/repos/{owner}/{repo}", name[0], name[1])
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().body(Repository.class));
        if (found == null || found.fullName() == null || !FULL_NAME.matcher(found.fullName()).matches()
                || found.defaultBranch() == null) {
            throw new GithubException(ErrorCode.UPSTREAM);
        }
        return found;
    }

    /** One page (from 1) of all pull requests, most recently updated first, 100 per page. */
    PullRequestPage pullRequests(String repository, String token, int page) {
        String[] name = repository.split("/");
        ResponseEntity<List<PullRequest>> response = call(() -> rest.get()
                .uri("/repos/{owner}/{repo}/pulls?state=all&sort=updated&direction=desc&per_page=100&page={page}",
                        name[0], name[1], page)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve().toEntity(PULL_REQUESTS));
        List<PullRequest> pullRequests = response.getBody();
        if (pullRequests == null) {
            throw new GithubException(ErrorCode.UPSTREAM);
        }
        long date = response.getHeaders().getDate();
        return new PullRequestPage(pullRequests, isLast(response.getHeaders()),
                date < 0 ? clock.instant() : Instant.ofEpochMilli(date));
    }

    /** One page (from 1) of the latest check runs of a commit, 100 per page. */
    CheckRunPage checkRuns(String repository, String token, String sha, int page) {
        String[] name = repository.split("/");
        ResponseEntity<CheckRuns> response = call(() -> rest.get()
                .uri("/repos/{owner}/{repo}/commits/{sha}/check-runs?filter=latest&per_page=100&page={page}",
                        name[0], name[1], sha, page)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                // GitHub no longer has the commit, so it has no check runs either
                .onStatus(status -> status.value() == HttpStatus.UNPROCESSABLE_CONTENT.value(), (request, answer) -> { })
                .toEntity(CheckRuns.class));
        if (response.getStatusCode().value() == HttpStatus.UNPROCESSABLE_CONTENT.value()) {
            return new CheckRunPage(List.of(), true);
        }
        CheckRuns body = response.getBody();
        if (body == null || body.checkRuns() == null) {
            throw new GithubException(ErrorCode.UPSTREAM);
        }
        return new CheckRunPage(body.checkRuns(), isLast(response.getHeaders()));
    }

    private static boolean isLast(HttpHeaders headers) {
        String link = headers.getFirst(HttpHeaders.LINK);
        return link == null || !link.contains("rel=\"next\"");
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException e) {
            throw new GithubException(ErrorCode.NETWORK);
        } catch (RestClientException e) {
            throw new GithubException(ErrorCode.UPSTREAM);
        }
    }

    private GithubException classify(ClientHttpResponse response) throws IOException {
        int status = response.getStatusCode().value();
        HttpHeaders headers = response.getHeaders();
        boolean exhausted = "0".equals(headers.getFirst("x-ratelimit-remaining"));
        if (status == 401) {
            return new GithubException(ErrorCode.CREDENTIALS);
        }
        if (status == 429 || (status == 403 && (exhausted || headers.containsHeader(HttpHeaders.RETRY_AFTER)))) {
            return new GithubException(ErrorCode.RATE_LIMIT, retryAt(headers, exhausted));
        }
        // a redirect means the repository was renamed or moved; the caller has to use the new name
        if (status == 403 || status == 404 || response.getStatusCode().is3xxRedirection()) {
            return new GithubException(ErrorCode.ACCESS);
        }
        return new GithubException(ErrorCode.UPSTREAM);
    }

    /** When GitHub allows the next request: {@code Retry-After} seconds, else the rate limit reset (epoch seconds). */
    private @Nullable Instant retryAt(HttpHeaders headers, boolean exhausted) {
        try {
            String retryAfter = headers.getFirst(HttpHeaders.RETRY_AFTER);
            if (retryAfter != null) {
                return clock.instant().plusSeconds(Long.parseLong(retryAfter.strip()));
            }
            String reset = headers.getFirst("x-ratelimit-reset");
            return exhausted && reset != null ? Instant.ofEpochSecond(Long.parseLong(reset.strip())) : null;
        } catch (NumberFormatException e) {
            return null;
        }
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

    /** Pull requests of one page; {@code serverTime} is GitHub's {@code Date} of the response. */
    record PullRequestPage(List<PullRequest> pullRequests, boolean last, Instant serverTime) {
    }

    /** The fields of a pull request the sync reads; {@code state} is {@code open} or {@code closed}. */
    record PullRequest(
            long number,
            String title,
            String state,
            boolean draft,
            Ref head,
            Ref base,
            @JsonProperty("updated_at") Instant updatedAt,
            @JsonProperty("merged_at") @Nullable Instant mergedAt) {
    }

    /** Check runs of one page. */
    record CheckRunPage(List<CheckRun> checkRuns, boolean last) {
    }

    private record CheckRuns(@JsonProperty("check_runs") @Nullable List<CheckRun> checkRuns) {
    }

    /** A check run; {@code conclusion} is only set once {@code status} is {@code completed}. */
    record CheckRun(String status, @Nullable String conclusion) {
    }

    /** A branch of a pull request and its commit. */
    record Ref(String ref, String sha) {
    }
}
