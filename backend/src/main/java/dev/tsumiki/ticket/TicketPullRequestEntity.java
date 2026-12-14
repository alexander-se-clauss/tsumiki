package dev.tsumiki.ticket;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Link of a ticket to a pull request of the same project. Links are kept once created. */
@Entity
@Table(name = "ticket_pull_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class TicketPullRequestEntity {

    @EmbeddedId
    private TicketPullRequestId id;

    TicketPullRequestEntity(Long ticketId, Long pullRequestId) {
        this.id = new TicketPullRequestId(ticketId, pullRequestId);
    }
}
