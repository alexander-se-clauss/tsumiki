package dev.tsumiki.ticket;

import org.springframework.data.jpa.repository.JpaRepository;

interface TicketPullRequestRepository extends JpaRepository<TicketPullRequestEntity, TicketPullRequestId> {
}
