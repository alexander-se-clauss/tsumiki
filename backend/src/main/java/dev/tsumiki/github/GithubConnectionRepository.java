package dev.tsumiki.github;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface GithubConnectionRepository extends JpaRepository<GithubConnectionEntity, Long> {

    List<GithubConnectionEntity> findByProjectIdOrderByRepositoryAscIdAsc(long projectId);

    Optional<GithubConnectionEntity> findByIdAndProjectId(long id, long projectId);

    /** The connection, locked until the end of the transaction, so its generation can be rechecked before writing. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from GithubConnectionEntity c where c.id = :id and c.projectId = :projectId")
    Optional<GithubConnectionEntity> findLocked(long id, long projectId);

    /** Connections of the project with this GitHub repository ID or (case-insensitively) this name. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select c from GithubConnectionEntity c
            where c.projectId = :projectId and (c.repositoryId = :repositoryId or lower(c.repository) = lower(:repository))""")
    List<GithubConnectionEntity> findLockedMatching(long projectId, long repositoryId, String repository);

    /** Connected connections whose next attempt is due, longest waiting first. */
    @Query("""
            select c.id from GithubConnectionEntity c
            where c.tokenCiphertext is not null and c.nextAttemptAt <= :now order by c.nextAttemptAt, c.id""")
    List<Long> findDueIds(Instant now);
}
