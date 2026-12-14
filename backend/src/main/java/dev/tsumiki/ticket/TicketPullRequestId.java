package dev.tsumiki.ticket;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Composite primary key of {@link TicketPullRequestEntity}. */
@Embeddable
record TicketPullRequestId(
        @Column(name = "ticket_id", nullable = false) Long ticketId,
        @Column(name = "pull_request_id", nullable = false) Long pullRequestId) {
}
