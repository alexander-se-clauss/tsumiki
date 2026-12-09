package dev.tsumiki.sprint;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SprintRepository extends JpaRepository<SprintEntity, Long> {

    Optional<SprintEntity> findByProjectIdAndState(long projectId, SprintState state);
}
