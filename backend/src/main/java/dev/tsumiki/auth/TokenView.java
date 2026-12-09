package dev.tsumiki.auth;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** An API token as shown to clients. Never contains the secret. */
public record TokenView(long id, String name, String prefix, Instant createdAt, @Nullable Instant lastUsedAt, boolean revoked) {
}
