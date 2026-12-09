package dev.tsumiki.ticket;

import static dev.tsumiki.common.Limits.MARKDOWN_MAX;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Creates a ticket. Optional fields default to an empty description, status BACKLOG and priority MEDIUM. */
public record CreateTicketCommand(
        @NotNull TicketType type,
        @NotBlank @Size(max = 200) String title,
        @Size(max = MARKDOWN_MAX) String description,
        TicketStatus status,
        Priority priority,
        Long assigneeId,
        String epicKey,
        Long sprintId) {
}
