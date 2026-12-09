package dev.tsumiki.project;

/**
 * Published synchronously, inside the transaction, before a membership is removed. A listener
 * that throws vetoes the removal (used by the ticket feature, which project must not depend on).
 */
public record MemberRemovingEvent(long projectId, long userId) {
}
