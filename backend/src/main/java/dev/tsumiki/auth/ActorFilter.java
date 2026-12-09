package dev.tsumiki.auth;

import dev.tsumiki.common.Actor;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates the request as an {@link Actor}: by bearer token if the header is present,
 * otherwise by the user id in the session, except on {@code bearerOnly} paths. The user is
 * reloaded on every request, so deactivation takes effect immediately. Requests that fail stay anonymous and get 401.
 */
@RequiredArgsConstructor
final class ActorFilter extends OncePerRequestFilter {

    static final String SESSION_USER_ID = "tsumiki.userId";
    private static final String BEARER = "Bearer ";

    private final ApiTokenService tokenService;
    private final UserService userService;
    private final RequestMatcher bearerOnly;

    static boolean hasBearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        return header != null && header.startsWith(BEARER);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<Actor> actor = hasBearerToken(request)
                ? tokenService.authenticate(request.getHeader(HttpHeaders.AUTHORIZATION).substring(BEARER.length()))
                : bearerOnly.matches(request) ? Optional.empty() : sessionActor(request);
        actor.ifPresent(a -> SecurityContextHolder.getContext()
                .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(a, null, List.of())));
        chain.doFilter(request, response);
    }

    private Optional<Actor> sessionActor(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(SESSION_USER_ID) instanceof Long userId) {
            return userService.findById(userId).filter(UserView::active).map(UserView::toActor);
        }
        return Optional.empty();
    }
}
