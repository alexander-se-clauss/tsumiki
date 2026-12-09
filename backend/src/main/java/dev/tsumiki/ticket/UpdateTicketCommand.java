package dev.tsumiki.ticket;

import static dev.tsumiki.common.Limits.MARKDOWN_MAX;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Partial update of a ticket. A {@code null} field stays unchanged. The clearable fields are
 * {@link Optional}: {@code null} = unchanged, empty = clear. {@code version}, if given, must match
 * the stored version.
 */
public record UpdateTicketCommand(
        @Size(max = 200) @Pattern(regexp = "(?s).*\\S.*", message = "must not be blank") String title,
        @Size(max = MARKDOWN_MAX) String description,
        TicketStatus status,
        Priority priority,
        @Nullable Optional<Long> assigneeId,
        @Nullable Optional<String> epicKey,
        @Nullable Optional<Long> sprintId,
        Long version) {
}
