package dev.tsumiki.web;

import dev.tsumiki.common.Actor;
import dev.tsumiki.github.ConnectRepositoryCommand;
import dev.tsumiki.github.ConnectResult;
import dev.tsumiki.github.ConnectionView;
import dev.tsumiki.github.GithubConnectionService;
import dev.tsumiki.github.ReplaceTokenCommand;
import dev.tsumiki.github.RepositoriesView;
import dev.tsumiki.github.TestedRepositoryView;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** GitHub repository connections of a project; admins only. */
@RestController
@RequestMapping("/api/projects/{key}/github/repositories")
@RequiredArgsConstructor
class GithubController {

    private final GithubConnectionService githubService;

    @GetMapping
    RepositoriesView listRepositories(@AuthenticationPrincipal Actor actor, @PathVariable String key) {
        return githubService.list(actor, key);
    }

    @PostMapping("/test")
    TestedRepositoryView testRepository(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @Valid @RequestBody ConnectRepositoryCommand body) {
        return githubService.test(actor, key, body);
    }

    /** 201 for a new connection, 200 when a disconnected one is reconnected. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "200", description = "Reconnected")
    ResponseEntity<ConnectionView> connectRepository(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @Valid @RequestBody ConnectRepositoryCommand body) {
        ConnectResult result = githubService.connect(actor, key, body);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.connection());
    }

    @PutMapping("/{id}/token")
    ConnectionView replaceRepositoryToken(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @PathVariable long id, @Valid @RequestBody ReplaceTokenCommand body) {
        return githubService.replaceToken(actor, key, id, body);
    }

    /** Starts a sync of the repository soon; 202 also when one is already queued or running. */
    @PostMapping("/{id}/sync")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void syncRepository(@AuthenticationPrincipal Actor actor, @PathVariable String key, @PathVariable long id) {
        githubService.requestSync(actor, key, id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void disconnectRepository(@AuthenticationPrincipal Actor actor, @PathVariable String key, @PathVariable long id) {
        githubService.disconnect(actor, key, id);
    }
}
