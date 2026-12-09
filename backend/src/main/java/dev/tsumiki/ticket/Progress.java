package dev.tsumiki.ticket;

/** Progress of an epic: done tickets and all tickets of the epic. */
public record Progress(long done, long total) {
}
