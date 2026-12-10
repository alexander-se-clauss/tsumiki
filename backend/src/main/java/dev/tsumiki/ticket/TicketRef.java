package dev.tsumiki.ticket;

/** Short reference to a ticket. */
public record TicketRef(String key, TicketType type, String title) {
}
