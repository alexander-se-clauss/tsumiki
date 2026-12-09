package dev.tsumiki.ticket;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface TicketRepository extends JpaRepository<TicketEntity, Long> {

    Optional<TicketEntity> findByProjectIdAndNumber(Long projectId, int number);
}
