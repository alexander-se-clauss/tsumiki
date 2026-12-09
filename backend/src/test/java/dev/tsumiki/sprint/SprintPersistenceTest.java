package dev.tsumiki.sprint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.PersistenceTest;
import dev.tsumiki.TestData;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

@PersistenceTest
class SprintPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    SprintRepository sprints;

    @Autowired
    TestData data;

    @Test
    void rejectsSecondActiveSprintInSameProject() {
        long projectId = data.project("APP");
        sprints.saveAndFlush(sprint(projectId, SprintState.ACTIVE));

        assertThatThrownBy(() -> sprints.saveAndFlush(sprint(projectId, SprintState.ACTIVE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsActiveSprintsInDifferentProjectsAndManyPlannedOrClosed() {
        long app = data.project("APP");
        long web = data.project("WEB");
        sprints.saveAndFlush(sprint(app, SprintState.ACTIVE));
        sprints.saveAndFlush(sprint(web, SprintState.ACTIVE));
        sprints.saveAndFlush(sprint(app, SprintState.PLANNED));
        sprints.saveAndFlush(sprint(app, SprintState.PLANNED));
        sprints.saveAndFlush(sprint(app, SprintState.CLOSED));
        sprints.saveAndFlush(sprint(app, SprintState.CLOSED));

        assertThat(data.count("sprint", "project_id = ?", app)).isEqualTo(5);
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        SprintEntity sprint = sprint(data.project("APP"), SprintState.PLANNED);
        sprint.setStartDate(LocalDate.of(2026, 1, 10));
        sprint.setEndDate(LocalDate.of(2026, 1, 9));

        assertThatThrownBy(() -> sprints.saveAndFlush(sprint))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static SprintEntity sprint(long projectId, SprintState state) {
        SprintEntity sprint = new SprintEntity(projectId, "Sprint", NOW);
        sprint.setState(state);
        return sprint;
    }
}
