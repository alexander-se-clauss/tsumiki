package dev.tsumiki.ticket;

import dev.tsumiki.user.UserRef;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** A single ticket: the summary fields plus details. {@code progress} is only set for epics. */
public record TicketDetail(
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
        String description,
        UserRef reporter,
        Instant createdAt,
        long commentCount,
        @Nullable Progress progress) {
}
