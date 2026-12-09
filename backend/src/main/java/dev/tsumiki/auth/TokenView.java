package dev.tsumiki.auth;

import java.time.Instant;

/** An API token as shown to clients. Never contains the secret. */
public record TokenView(long id, String name, String prefix, Instant createdAt, Instant lastUsedAt, boolean revoked) {
}
