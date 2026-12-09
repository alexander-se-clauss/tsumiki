package dev.tsumiki.project;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ProjectRepository extends JpaRepository<ProjectEntity, Long> {

    Optional<ProjectEntity> findByKey(String key);

    boolean existsByKey(String key);

    List<ProjectEntity> findAllByOrderByKeyAsc();

    @Query("""
            select p from ProjectEntity p
            where exists (select 1 from ProjectMemberEntity m where m.id.projectId = p.id and m.id.userId = :userId)
            order by p.key""")
    List<ProjectEntity> findByMember(long userId);
}
