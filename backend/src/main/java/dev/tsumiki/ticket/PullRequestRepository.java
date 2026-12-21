package dev.tsumiki.ticket;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface PullRequestRepository extends JpaRepository<PullRequestEntity, Long> {

    Optional<PullRequestEntity> findByProjectIdAndRepositoryIdAndNumber(long projectId, long repositoryId, long number);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update PullRequestEntity p set p.disconnected = :disconnected, p.checksDue = true
            where p.projectId = :projectId and p.repositoryId = :repositoryId""")
    void setDisconnected(long projectId, long repositoryId, boolean disconnected);

    /** The distinct head commits of linked pull requests that are open or have checks due. */
    @Query("""
            select distinct p.headSha from PullRequestEntity p
            where p.projectId = :projectId and p.repositoryId = :repositoryId
            and (p.state = dev.tsumiki.ticket.PullRequestState.OPEN or p.checksDue)
            and exists (select 1 from TicketPullRequestEntity l where l.id.pullRequestId = p.id)
            order by p.headSha""")
    List<String> findHeadsToCheck(long projectId, long repositoryId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update PullRequestEntity p set p.checks = :checks, p.checksDue = :due
            where p.projectId = :projectId and p.repositoryId = :repositoryId and p.headSha = :headSha""")
    void setChecks(long projectId, long repositoryId, String headSha, CheckState checks, boolean due);

    /** The pull requests linked to these tickets, with the id of the ticket; one row per link. */
    @Query("""
            select new dev.tsumiki.ticket.PullRequestRepository$LinkedPullRequest(l.id.ticketId, p)
            from TicketPullRequestEntity l join PullRequestEntity p on p.id = l.id.pullRequestId
            where l.id.ticketId in :ticketIds""")
    List<LinkedPullRequest> findLinked(Collection<Long> ticketIds);

    @Query("select l.id.ticketId from TicketPullRequestEntity l where l.id.pullRequestId = :pullRequestId")
    List<Long> findLinkedTicketIds(long pullRequestId);

    record LinkedPullRequest(long ticketId, PullRequestEntity pullRequest) {
    }
}
