package dev.tsumiki.web;

import dev.tsumiki.auth.ApiTokenService;
import dev.tsumiki.auth.CreatedToken;
import dev.tsumiki.auth.TokenView;
import dev.tsumiki.common.Actor;
import dev.tsumiki.user.CreateUserCommand;
import dev.tsumiki.user.UpdateUserCommand;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class UserController {

    private final UserService userService;
    private final ApiTokenService tokenService;

    @GetMapping("/users")
    List<UserView> listUsers(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return userService.list(includeInactive);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    UserView createUser(@AuthenticationPrincipal Actor actor, @Valid @RequestBody CreateUserCommand body) {
        return userService.create(actor, body);
    }

    @PatchMapping("/users/{id}")
    UserView updateUser(@AuthenticationPrincipal Actor actor, @PathVariable long id, @Valid @RequestBody UpdateUserCommand body) {
        return userService.update(actor, id, body);
    }

    @GetMapping("/users/{id}/tokens")
    List<TokenView> listTokens(@AuthenticationPrincipal Actor actor, @PathVariable long id) {
        return tokenService.list(actor, id);
    }

    @PostMapping("/users/{id}/tokens")
    @ResponseStatus(HttpStatus.CREATED)
    CreatedToken createToken(@AuthenticationPrincipal Actor actor, @PathVariable long id, @Valid @RequestBody CreateTokenRequest body) {
        return tokenService.create(actor, id, body.name());
    }

    @DeleteMapping("/tokens/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeToken(@AuthenticationPrincipal Actor actor, @PathVariable long id) {
        tokenService.revoke(actor, id);
    }
}
