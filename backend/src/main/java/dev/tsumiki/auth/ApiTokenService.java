package dev.tsumiki.auth;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ForbiddenException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API tokens for bearer authentication: creation, listing, revocation and lookup. */
@Service
@RequiredArgsConstructor
public class ApiTokenService {

    private static final String TOKEN_PREFIX = "tsk_";
    private static final int SECRET_BYTES = 32;
    private static final int DISPLAY_PREFIX_LENGTH = TOKEN_PREFIX.length() + 6;
    private static final Duration LAST_USED_RESOLUTION = Duration.ofMinutes(1);

    private final SecureRandom random = new SecureRandom();
    private final ApiTokenRepository tokens;
    private final UserService userService;
    private final Clock clock;

    @Transactional
    public CreatedToken create(Actor actor, long userId, String name) {
        requireAdmin(actor);
        requireUser(userId);
        byte[] bytes = new byte[SECRET_BYTES];
        random.nextBytes(bytes);
        String secret = TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        ApiTokenEntity token = tokens.save(new ApiTokenEntity(
                userId, name, secret.substring(0, DISPLAY_PREFIX_LENGTH), sha256(secret), clock.instant()));
        return new CreatedToken(secret, toView(token));
    }

    @Transactional(readOnly = true)
    public List<TokenView> list(Actor actor, long userId) {
        requireAdmin(actor);
        requireUser(userId);
        return tokens.findByUserIdOrderByCreatedAtAscIdAsc(userId).stream().map(ApiTokenService::toView).toList();
    }

    /** Revokes the token. Revoking an already revoked token changes nothing. */
    @Transactional
    public void revoke(Actor actor, long tokenId) {
        requireAdmin(actor);
        ApiTokenEntity token = tokens.findById(tokenId)
                .orElseThrow(() -> new NotFoundException("Token " + tokenId + " not found"));
        if (token.getRevokedAt() == null) {
            token.setRevokedAt(clock.instant());
        }
    }

    /** The actor owning this secret, if the token exists, is not revoked and its user is active. */
    @Transactional
    public Optional<Actor> authenticate(String secret) {
        return tokens.findByTokenHash(sha256(secret))
                .filter(token -> token.getRevokedAt() == null)
                .flatMap(token -> userService.findById(token.getUserId())
                        .filter(UserView::active)
                        .map(user -> {
                            touch(token);
                            return user.toActor();
                        }));
    }

    /** Updates {@code last_used_at} at most once per minute to avoid a write on every request. */
    private void touch(ApiTokenEntity token) {
        Instant now = clock.instant();
        if (token.getLastUsedAt() == null || token.getLastUsedAt().plus(LAST_USED_RESOLUTION).isBefore(now)) {
            token.setLastUsedAt(now);
        }
    }

    private void requireUser(long userId) {
        if (userService.findById(userId).isEmpty()) {
            throw new NotFoundException("User " + userId + " not found");
        }
    }

    private static void requireAdmin(Actor actor) {
        if (!actor.admin()) {
            throw new ForbiddenException("Only admins can manage API tokens");
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static TokenView toView(ApiTokenEntity token) {
        return new TokenView(token.getId(), token.getName(), token.getTokenPrefix(), token.getCreatedAt(),
                token.getLastUsedAt(), token.getRevokedAt() != null);
    }
}
