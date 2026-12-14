package dev.tsumiki.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** The methods ending in {@code GithubAuthorFalse} skip the protected GitHub author. */
interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByLoginIgnoreCase(String login);

    Optional<UserEntity> findByLoginIgnoreCaseAndGithubAuthorFalse(String login);

    Optional<UserEntity> findByIdAndGithubAuthorFalse(long id);

    List<UserEntity> findByGithubAuthorFalse(Sort sort);

    boolean existsByGithubAuthorFalse();

    Optional<UserEntity> findByGithubAuthorTrue();

    /**
     * Native because JPQL has no {@code on conflict}: creates the GitHub author unless it exists,
     * without failing when concurrent transactions create it at the same time.
     */
    @Modifying
    @Query(value = """
            insert into app_user (login, name, type, active, github_author)
            values ('github-' || gen_random_uuid(), 'GitHub', 'AGENT', false, true)
            on conflict (github_author) where github_author do nothing""", nativeQuery = true)
    void insertGithubAuthor();
}
