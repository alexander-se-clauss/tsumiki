package dev.tsumiki.web;

import dev.tsumiki.auth.SessionLogin;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Login, current user and password change. Logout is handled by Spring Security ({@code POST /api/auth/logout}). */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

    private final SessionLogin sessionLogin;
    private final UserService userService;

    @PostMapping("/login")
    @SecurityRequirements
    UserView login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        return sessionLogin.login(body.login(), body.password(), request, response);
    }

    @GetMapping("/me")
    UserView me(@AuthenticationPrincipal Actor actor) {
        return userService.findById(actor.userId())
                .orElseThrow(() -> new NotFoundException("User " + actor.userId() + " not found"));
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal Actor actor, @Valid @RequestBody ChangePasswordRequest body) {
        userService.changePassword(actor, body.currentPassword(), body.newPassword());
    }
}
