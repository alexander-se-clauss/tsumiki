package dev.tsumiki.ticket;

import dev.tsumiki.user.UserRef;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** A ticket in lists. {@code assignee}, {@code epic} and {@code sprintId} are null when not set. */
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
        Instant updatedAt) {
}
