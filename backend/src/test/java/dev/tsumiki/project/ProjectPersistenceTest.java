package dev.tsumiki.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.PersistenceTest;
import dev.tsumiki.TestData;
import dev.tsumiki.sprint.SprintState;
import dev.tsumiki.ticket.TicketType;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

@PersistenceTest
class ProjectPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    ProjectRepository projects;

    @Autowired
    ProjectMemberRepository members;

    @Autowired
    TestData data;

    @Test
    void findsProjectByKey() {
        projects.saveAndFlush(new ProjectEntity("APP", "App", NOW));

        assertThat(projects.findByKey("APP")).get()
                .extracting(ProjectEntity::getTicketCounter).isEqualTo(0);
    }

    @Test
    void rejectsDuplicateKey() {
        projects.saveAndFlush(new ProjectEntity("APP", "App", NOW));

        assertThatThrownBy(() -> projects.saveAndFlush(new ProjectEntity("APP", "Other", NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"app", "A", "1AB", "A-B", "ABCDEFGHIJK"})
    void rejectsInvalidKey(String key) {
        assertThatThrownBy(() -> projects.saveAndFlush(new ProjectEntity(key, "App", NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void storesMembers() {
        long projectId = projects.saveAndFlush(new ProjectEntity("APP", "App", NOW)).getId();
        long userId = data.human("alice");
        members.saveAndFlush(new ProjectMemberEntity(projectId, userId));

        assertThat(members.existsById(new ProjectMemberId(projectId, userId))).isTrue();
    }

    @Test
    void deletingProjectRemovesTicketsSprintsCommentsAndMembers() {
        long projectId = data.project("APP");
        long userId = data.human("alice");
        data.member(projectId, userId);
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        long epicId = data.ticket(projectId, TicketType.EPIC, userId);
        long taskId = data.ticket(projectId, TicketType.TASK, userId, epicId, sprintId);
        data.comment(taskId, userId);

        projects.deleteById(projectId);
        projects.flush();

        assertThat(data.count("ticket", "project_id = ?", projectId)).isZero();
        assertThat(data.count("sprint", "project_id = ?", projectId)).isZero();
        assertThat(data.count("comment", "ticket_id = ?", taskId)).isZero();
        assertThat(data.count("project_member", "project_id = ?", projectId)).isZero();
        assertThat(data.count("app_user", "id = ?", userId)).isOne();
    }
}
