package dev.tsumiki.github;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** A repository connection of a project; never contains token material. */
public record ConnectionView(
        long id,
        String repository,
        ConnectionState state,
        @Nullable Instant lastSuccessAt,
        @Nullable Instant nextAttemptAt,
        @Nullable ErrorCode errorCode) {
}
