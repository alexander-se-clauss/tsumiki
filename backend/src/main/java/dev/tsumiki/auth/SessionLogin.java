package dev.tsumiki.auth;

import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/** Starts a browser session for a human. Logout is handled by Spring Security's logout filter. */
@Component
@RequiredArgsConstructor
public class SessionLogin {

    private final UserService userService;
    private final CsrfTokenRepository csrfTokenRepository;

    /** Starts the session with a new id (against session fixation) and a new CSRF token. */
    public UserView login(String login, String password, HttpServletRequest request, HttpServletResponse response) {
        UserView user = userService.checkCredentials(login, password)
                .orElseThrow(() -> new BadCredentialsException("Wrong login or password"));
        request.getSession().setAttribute(ActorFilter.SESSION_USER_ID, user.id());
        request.changeSessionId();
        csrfTokenRepository.saveToken(csrfTokenRepository.generateToken(request), request, response);
        return user;
    }
}
