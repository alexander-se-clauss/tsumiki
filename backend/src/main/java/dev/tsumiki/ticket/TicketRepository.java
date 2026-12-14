package dev.tsumiki.ticket;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** A {@code null} sprint id in the derived queries means the backlog ({@code sprint_id is null}). */
interface TicketRepository extends JpaRepository<TicketEntity, Long>, JpaSpecificationExecutor<TicketEntity> {

    Optional<TicketEntity> findByProjectIdAndNumber(long projectId, int number);

    List<TicketEntity> findByProjectIdAndNumberIn(long projectId, Collection<Integer> numbers);

    /** The last ticket of a context. */
    Optional<TicketEntity> findFirstByProjectIdAndSprintIdOrderBySortOrderDesc(long projectId, Long sprintId);

    /** The first ticket of a context, apart from {@code id}. */
    Optional<TicketEntity> findFirstByProjectIdAndSprintIdAndIdNotOrderBySortOrderAsc(long projectId, Long sprintId, long id);

    /** The ticket following {@code sortOrder} in a context, apart from {@code id}. */
    Optional<TicketEntity> findFirstByProjectIdAndSprintIdAndIdNotAndSortOrderGreaterThanOrderBySortOrderAsc(
            long projectId, Long sprintId, long id, double sortOrder);

    boolean existsByProjectIdAndAssigneeId(long projectId, long assigneeId);

    List<TicketEntity> findByProjectIdAndTypeOrderBySortOrderAscIdAsc(long projectId, TicketType type);

    List<TicketEntity> findBySprintIdOrderBySortOrderAscIdAsc(long sprintId);

    List<TicketEntity> findBySprintIdAndStatusNotOrderBySortOrderAscIdAsc(long sprintId, TicketStatus status);

    /** Done and total tickets per epic; epics without tickets are missing. */
    @Query("""
            select new dev.tsumiki.ticket.TicketRepository$EpicProgress(t.epicId,
                sum(case when t.status = dev.tsumiki.ticket.TicketStatus.DONE then 1 else 0 end), count(t))
            from TicketEntity t where t.epicId in :epicIds group by t.epicId""")
    List<EpicProgress> progressByEpicIds(Collection<Long> epicIds);

    /**
     * Native because JPQL has no window functions: spreads the context to 1000, 2000, ... keeping
     * the order. Bumps the version so concurrent writers of these rows fail instead of
     * overwriting the new order. Clears the persistence context, so reload entities afterwards.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            update ticket t set sort_order = r.position * 1000, version = t.version + 1
            from (select id, row_number() over (order by sort_order, id) as position
                  from ticket
                  where project_id = :projectId and sprint_id is not distinct from cast(:sprintId as bigint)) r
            where t.id = r.id""", nativeQuery = true)
    void renumber(long projectId, Long sprintId);

    record EpicProgress(long epicId, long done, long total) {
    }
}
