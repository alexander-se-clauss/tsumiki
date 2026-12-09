package dev.tsumiki.sprint;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sprints. For now only the lookups other features need; the lifecycle follows in step 6. */
@Service
@RequiredArgsConstructor
public class SprintService {

    private final SprintRepository sprints;

    /** For other features: the sprint with this id, without authorization (callers check the project). */
    @Transactional(readOnly = true)
    public Optional<SprintRef> findRef(long id) {
        return sprints.findById(id).map(SprintService::toRef);
    }

    /** For other features: the active sprint of the project, if there is one. */
    @Transactional(readOnly = true)
    public Optional<SprintRef> findActive(long projectId) {
        return sprints.findByProjectIdAndState(projectId, SprintState.ACTIVE).map(SprintService::toRef);
    }

    private static SprintRef toRef(SprintEntity sprint) {
        return new SprintRef(sprint.getId(), sprint.getProjectId(), sprint.getName(), sprint.getState());
    }
}
