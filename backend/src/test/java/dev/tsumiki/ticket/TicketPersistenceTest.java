package dev.tsumiki.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.PersistenceTest;
import dev.tsumiki.TestData;
import dev.tsumiki.sprint.SprintState;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

@PersistenceTest
class TicketPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    TicketRepository tickets;

    @Autowired
    CommentRepository comments;

    @Autowired
    TestData data;

    long projectId;
    long userId;

    @BeforeEach
    void createProjectAndUser() {
        projectId = data.project("APP");
        userId = data.human("alice");
    }

    @Test
    void findsTicketByProjectAndNumber() {
        tickets.saveAndFlush(ticket(1, TicketType.TASK));

        assertThat(tickets.findByProjectIdAndNumber(projectId, 1)).get()
                .satisfies(t -> {
                    assertThat(t.getStatus()).isEqualTo(TicketStatus.BACKLOG);
                    assertThat(t.getPriority()).isEqualTo(Priority.MEDIUM);
                    assertThat(t.getVersion()).isZero();
                });
    }

    @Test
    void rejectsDuplicateNumberInProject() {
        tickets.saveAndFlush(ticket(1, TicketType.TASK));

        assertThatThrownBy(() -> tickets.saveAndFlush(ticket(1, TicketType.BUG)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsEpicWithEpic() {
        TicketEntity epic = ticket(2, TicketType.EPIC);
        epic.setEpicId(data.ticket(projectId, TicketType.EPIC, userId));

        assertThatThrownBy(() -> tickets.saveAndFlush(epic))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsEpicInSprint() {
        TicketEntity epic = ticket(1, TicketType.EPIC);
        epic.setSprintId(data.sprint(projectId, SprintState.PLANNED));

        assertThatThrownBy(() -> tickets.saveAndFlush(epic))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void storesComments() {
        long ticketId = tickets.saveAndFlush(ticket(1, TicketType.TASK)).getId();
        CommentEntity comment = comments.saveAndFlush(
                new CommentEntity(ticketId, userId, CommentKind.SYSTEM, "Status: BACKLOG → DONE", NOW));

        assertThat(comments.findById(comment.getId())).get()
                .extracting(CommentEntity::getKind).isEqualTo(CommentKind.SYSTEM);
    }

    @Test
    void deletingEpicKeepsItsTicketsWithoutEpic() {
        long epicId = data.ticket(projectId, TicketType.EPIC, userId);
        long taskId = data.ticket(projectId, TicketType.TASK, userId, epicId, null);

        tickets.deleteById(epicId);
        tickets.flush();

        assertThat(data.count("ticket", "id = ? and epic_id is null", taskId)).isOne();
    }

    private TicketEntity ticket(int number, TicketType type) {
        return new TicketEntity(projectId, number, type, "Ticket " + number, userId, number * 1000.0, NOW);
    }
}
