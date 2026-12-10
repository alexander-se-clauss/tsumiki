package dev.tsumiki.ticket;

/** One entry of a project's activity log: a USER or SYSTEM comment and the ticket it belongs to. */
public record ActivityItem(TicketRef ticket, CommentView comment) {
}
