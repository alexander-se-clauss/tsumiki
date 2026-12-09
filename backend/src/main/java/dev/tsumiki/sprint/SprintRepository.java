package dev.tsumiki.sprint;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SprintRepository extends JpaRepository<SprintEntity, Long> {

    List<SprintEntity> findByProjectId(long projectId);

    Optional<SprintEntity> findByProjectIdAndState(long projectId, SprintState state);

    List<SprintEntity> findByState(SprintState state);
}
