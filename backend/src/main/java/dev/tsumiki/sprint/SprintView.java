package dev.tsumiki.sprint;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record SprintView(
        long id,
        String name,
        String goal,
        @Nullable LocalDate startDate,
        @Nullable LocalDate endDate,
        SprintState state) {
}
