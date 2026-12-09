package dev.tsumiki.ticket;

/** Type of a ticket. Epics group tasks and bugs; the type never changes after creation. */
public enum TicketType {
    EPIC,
    TASK,
    BUG
}
