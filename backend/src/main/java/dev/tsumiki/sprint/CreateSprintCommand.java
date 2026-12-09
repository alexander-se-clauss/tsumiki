package dev.tsumiki.sprint;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Creates a sprint in state PLANNED. Goal and dates are optional. */
public record CreateSprintCommand(
        @NotBlank @Size(max = 100) String name,
        String goal,
        LocalDate startDate,
        LocalDate endDate) {
}
