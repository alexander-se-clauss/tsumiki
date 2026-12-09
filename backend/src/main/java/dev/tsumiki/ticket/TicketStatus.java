package dev.tsumiki.ticket;

/** Workflow status of a ticket, in order. Transitions are free. */
public enum TicketStatus {
    BACKLOG,
    DRAFT,
    ANALYSIS,
    IN_PROGRESS,
    REVIEW,
    DONE
}
