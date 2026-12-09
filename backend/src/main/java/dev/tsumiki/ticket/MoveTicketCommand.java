package dev.tsumiki.ticket;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.valueextraction.Unwrapping;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Moves a ticket into a context, directly after {@code afterKey} or at the top, optionally
 * setting the status in the same step. {@code sprintId} must be present; JSON {@code null}
 * (empty) means the backlog.
 */
public record MoveTicketCommand(
        @Nullable @NotNull(payload = Unwrapping.Skip.class, message = "is required (null for the backlog)") Optional<Long> sprintId,
        TicketStatus status,
        String afterKey) {
}
