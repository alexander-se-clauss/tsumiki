package dev.tsumiki.ticket;

import java.time.Instant;

/**
 * A pull request linked to a ticket. {@code draft} is only true for open drafts; {@code disconnected}
 * marks pull requests of a repository that is no longer connected.
 */
public record PullRequestView(
        String repository,
        long number,
        String url,
        String title,
        PullRequestState state,
        boolean draft,
        String headRef,
        CheckState checks,
        boolean disconnected,
        Instant updatedAt) {
}
