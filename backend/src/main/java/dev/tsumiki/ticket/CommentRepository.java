package dev.tsumiki.ticket;

import org.springframework.data.jpa.repository.JpaRepository;

interface CommentRepository extends JpaRepository<CommentEntity, Long> {

    long countByTicketId(long ticketId);
}
