package dev.tsumiki.ticket;

/** Done and total items: tickets of an epic, or checklist items of a description. */
public record Progress(long done, long total) {
}
