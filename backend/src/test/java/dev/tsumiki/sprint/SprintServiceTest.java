package dev.tsumiki.sprint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.UserType;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.ticket.TicketType;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class SprintServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

    @Autowired
    SprintService sprintService;

    @Autowired
    TestData data;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    EntityManager entityManager;

    long projectId;
    long aliceId;
    Actor alice;

    @BeforeEach
    void createProject() {
        projectId = data.project("APP");
        aliceId = data.human("alice");
        data.member(projectId, aliceId);
        alice = new Actor(aliceId, "alice", UserType.HUMAN, false);
    }

    @Test
    void runsTheLifecycleWithDefaultDates() {
        SprintView created = sprintService.create(alice, "APP", new CreateSprintCommand("Sprint 1", "Ship it", null, null));
        SprintView started = sprintService.start(alice, created.id());
        SprintView completed = sprintService.complete(alice, created.id(), new CompleteSprintCommand("BACKLOG"));

        assertThat(created.state()).isEqualTo(SprintState.PLANNED);
        assertThat(created.goal()).isEqualTo("Ship it");
        assertThat(started.state()).isEqualTo(SprintState.ACTIVE);
        assertThat(started.startDate()).isEqualTo(TODAY);
        assertThat(completed.state()).isEqualTo(SprintState.CLOSED);
        assertThat(completed.endDate()).isEqualTo(TODAY);
        assertThatThrownBy(() -> sprintService.update(alice, created.id(), new UpdateSprintCommand("Renamed", null, null, null)))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> sprintService.start(alice, created.id())).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> sprintService.complete(alice, created.id(), new CompleteSprintCommand("BACKLOG")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void keepsPlannedDatesAndRejectsContradictingDefaults() {
        LocalDate start = TODAY.plusDays(1);
        SprintView future = sprintService.create(alice, "APP", new CreateSprintCommand("Future", null, start, null));
        SprintView past = sprintService.create(alice, "APP",
                new CreateSprintCommand("Past", null, null, TODAY.minusDays(1)));

        assertThatThrownBy(() -> sprintService.start(alice, past.id())).isInstanceOf(ConflictException.class);
        assertThat(sprintService.start(alice, future.id()).startDate()).isEqualTo(start);
        assertThatThrownBy(() -> sprintService.complete(alice, future.id(), new CompleteSprintCommand("BACKLOG")))
                .isInstanceOf(ConflictException.class);
        assertInvalid("endDate", () -> sprintService.update(alice, past.id(),
                new UpdateSprintCommand(null, null, Optional.of(TODAY), null)));
    }

    @Test
    void updatesSetsAndClearsFields() {
        SprintView sprint = sprintService.create(alice, "APP", new CreateSprintCommand("Sprint", "Goal", TODAY, TODAY));

        SprintView updated = sprintService.update(alice, sprint.id(),
                new UpdateSprintCommand("Renamed", "", Optional.empty(), null));

        assertThat(updated.name()).isEqualTo("Renamed");
        assertThat(updated.goal()).isEmpty();
        assertThat(updated.startDate()).isNull();
        assertThat(updated.endDate()).isEqualTo(TODAY);
    }

    @Test
    void onlyOneSprintIsActive() {
        SprintView first = sprintService.create(alice, "APP", new CreateSprintCommand("First", null, null, null));
        SprintView second = sprintService.create(alice, "APP", new CreateSprintCommand("Second", null, null, null));
        sprintService.start(alice, first.id());

        assertThatThrownBy(() -> sprintService.start(alice, second.id())).isInstanceOf(ConflictException.class);
    }

    @Test
    void completingMovesOpenTicketsToTheBacklogEnd() {
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        long backlog = data.ticket(projectId, TicketType.TASK, aliceId);
        long open = data.ticket(projectId, TicketType.TASK, aliceId, null, sprintId);
        long done = data.ticket(projectId, TicketType.TASK, aliceId, null, sprintId);
        long review = data.ticket(projectId, TicketType.BUG, aliceId, null, sprintId);
        setStatus(done, "DONE");
        setStatus(review, "REVIEW");

        sprintService.complete(alice, sprintId, new CompleteSprintCommand("BACKLOG"));

        assertThat(contextOrder(null)).containsExactly(backlog, open, review);
        assertThat(contextOrder(sprintId)).containsExactly(done);
        assertThat(systemComments()).containsExactly("Moved to backlog", "Moved to backlog");
    }

    @Test
    void completingMovesOpenTicketsToAPlannedSprint() {
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        long next = data.sprint(projectId, SprintState.PLANNED);
        jdbc.sql("update sprint set name = 'Sprint 4' where id = ?").param(next).update();
        long planned = data.ticket(projectId, TicketType.TASK, aliceId, null, next);
        long open = data.ticket(projectId, TicketType.TASK, aliceId, null, sprintId);

        sprintService.complete(alice, sprintId, new CompleteSprintCommand(String.valueOf(next)));

        assertThat(contextOrder(next)).containsExactly(planned, open);
        assertThat(systemComments()).containsExactly("Moved to sprint \"Sprint 4\"");
    }

    @Test
    void rejectsInvalidCompletionTargets() {
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        long closed = data.sprint(projectId, SprintState.CLOSED);
        long foreign = data.sprint(data.project("OTH"), SprintState.PLANNED);

        for (String target : List.of("backlog", "abc", "999999", String.valueOf(sprintId), String.valueOf(closed),
                String.valueOf(foreign))) {
            assertInvalid("moveOpenTo", () -> sprintService.complete(alice, sprintId, new CompleteSprintCommand(target)));
        }
    }

    @Test
    void deletesOnlyPlannedSprintsAndReturnsTheirTicketsToTheBacklog() {
        long active = data.sprint(projectId, SprintState.ACTIVE);
        long planned = data.sprint(projectId, SprintState.PLANNED);
        long backlog = data.ticket(projectId, TicketType.TASK, aliceId);
        long first = data.ticket(projectId, TicketType.TASK, aliceId, null, planned);
        long second = data.ticket(projectId, TicketType.TASK, aliceId, null, planned);

        sprintService.delete(alice, planned);

        assertThatThrownBy(() -> sprintService.delete(alice, active)).isInstanceOf(ConflictException.class);
        entityManager.flush();
        assertThat(data.count("sprint", "id = ?", planned)).isZero();
        assertThat(contextOrder(null)).containsExactly(backlog, first, second);
        assertThat(systemComments()).containsExactly("Moved to backlog", "Moved to backlog");
    }

    @Test
    void listsActiveThenPlannedByStartThenClosedNewestFirst() {
        long closedOld = sprint(SprintState.CLOSED, null, TODAY.minusDays(20));
        long closedNew = sprint(SprintState.CLOSED, null, TODAY.minusDays(5));
        long plannedLate = sprint(SprintState.PLANNED, TODAY.plusDays(20), null);
        long plannedUndated = sprint(SprintState.PLANNED, null, null);
        long plannedSoon = sprint(SprintState.PLANNED, TODAY.plusDays(5), null);
        long active = sprint(SprintState.ACTIVE, TODAY, null);

        assertThat(sprintService.list(alice, "APP", null)).extracting(SprintView::id)
                .containsExactly(active, plannedSoon, plannedLate, plannedUndated, closedNew, closedOld);
        assertThat(sprintService.list(alice, "APP", SprintState.CLOSED)).extracting(SprintView::id)
                .containsExactly(closedNew, closedOld);
    }

    @Test
    void nonMemberCannotSeeSprints() {
        long sprintId = data.sprint(projectId, SprintState.PLANNED);
        Actor bob = new Actor(data.human("bob"), "bob", UserType.HUMAN, false);

        assertThatThrownBy(() -> sprintService.list(bob, "APP", null)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> sprintService.start(bob, sprintId)).isInstanceOf(NotFoundException.class);
    }

    private long sprint(SprintState state, LocalDate start, LocalDate end) {
        long id = data.sprint(projectId, state);
        jdbc.sql("update sprint set start_date = ?, end_date = ? where id = ?").params(start, end, id).update();
        return id;
    }

    private void setStatus(long ticketId, String status) {
        jdbc.sql("update ticket set status = ? where id = ?").params(status, ticketId).update();
    }

    /** Ticket ids of a context (sprint, or backlog for null) in sort order. */
    private List<Long> contextOrder(Long sprintId) {
        entityManager.flush();
        return jdbc.sql("""
                        select id from ticket where project_id = ? and sprint_id is not distinct from cast(? as bigint)
                        order by sort_order""")
                .params(projectId, sprintId).query(Long.class).list();
    }

    private List<String> systemComments() {
        entityManager.flush();
        return jdbc.sql("select body from comment where kind = 'SYSTEM' and author_id = ? order by id")
                .param(aliceId).query(String.class).list();
    }

    private static void assertInvalid(String field, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ValidationException.class,
                e -> assertThat(e.field()).isEqualTo(field));
    }
}
