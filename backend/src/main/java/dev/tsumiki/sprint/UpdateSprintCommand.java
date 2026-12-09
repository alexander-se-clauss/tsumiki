package dev.tsumiki.sprint;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Partial update of a sprint. A {@code null} field stays unchanged, an empty goal clears it. The
 * dates are {@link Optional}: {@code null} = unchanged, empty = clear.
 */
public record UpdateSprintCommand(
        @Size(max = 100) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String name,
        String goal,
        @Nullable Optional<LocalDate> startDate,
        @Nullable Optional<LocalDate> endDate) {
}
