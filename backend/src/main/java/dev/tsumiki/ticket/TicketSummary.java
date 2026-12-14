package dev.tsumiki.ticket;

import dev.tsumiki.user.UserRef;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A ticket in lists. {@code assignee}, {@code epic} and {@code sprintId} are null when not set; {@code checklist}
 * counts the task list items of the description and is null when it has none. {@code pullRequestState} is the
 * state of the linked pull requests by precedence (open, merged, closed), null without linked pull requests.
 */
public record TicketSummary(
        String key,
        TicketType type,
        String title,
        TicketStatus status,
        Priority priority,
        @Nullable UserRef assignee,
        @Nullable EpicRef epic,
        @Nullable Long sprintId,
        double sortOrder,
        long version,
        Instant updatedAt,
        @Nullable Progress checklist,
        @Nullable PullRequestState pullRequestState) {
}
