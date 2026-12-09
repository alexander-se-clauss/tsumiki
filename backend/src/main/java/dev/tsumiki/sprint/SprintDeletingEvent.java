package dev.tsumiki.sprint;

/**
 * Published synchronously, inside the transaction, before a sprint is deleted. The ticket feature
 * (which sprint must not depend on) moves the sprint's tickets to the backlog.
 */
public record SprintDeletingEvent(long actorId, long projectId, long sprintId) {
}
