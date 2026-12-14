package dev.tsumiki.ticket;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A pull request as read from GitHub. {@code repositoryId} is GitHub's numeric repository id,
 * {@code repository} its current {@code owner/name}; {@code updatedAt} and {@code mergedAt} are
 * GitHub's timestamps.
 */
public record PullRequestSnapshot(
        long repositoryId,
        String repository,
        long number,
        String title,
        PullRequestState state,
        boolean draft,
        String headRef,
        String baseRef,
        String headSha,
        Instant updatedAt,
        @Nullable Instant mergedAt) {
}
