package dev.tsumiki.ticket;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface CommentRepository extends JpaRepository<CommentEntity, Long> {

    List<CommentEntity> findByTicketIdOrderByCreatedAtAscIdAsc(long ticketId);

    /** The comments of all tickets of the project. */
    @Query("select c from CommentEntity c join TicketEntity t on t.id = c.ticketId where t.projectId = :projectId")
    Page<CommentEntity> findByProjectId(long projectId, Pageable pageable);

    @Query("select new dev.tsumiki.ticket.CommentRepository$CommentCount(c.ticketId, count(c)) from CommentEntity c "
            + "where c.ticketId in :ticketIds group by c.ticketId")
    List<CommentCount> countByTicketIds(Collection<Long> ticketIds);

    record CommentCount(long ticketId, long count) {
    }
}
