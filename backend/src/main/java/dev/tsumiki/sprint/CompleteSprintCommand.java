package dev.tsumiki.sprint;

import jakarta.validation.constraints.NotBlank;

/** Completes the active sprint; its open tickets move to {@code "BACKLOG"} or to the id of a PLANNED sprint. */
public record CompleteSprintCommand(@NotBlank String moveOpenTo) {
}
