package dev.tsumiki.sprint;

import org.jspecify.annotations.Nullable;

/**
 * Published synchronously, inside the transaction, before a sprint is closed. The ticket feature
 * (which sprint must not depend on) moves the sprint's open tickets to the target sprint, or to
 * the backlog if {@code targetSprintId} is null.
 */
public record SprintCompletingEvent(long actorId, long projectId, long sprintId, @Nullable Long targetSprintId) {
}
