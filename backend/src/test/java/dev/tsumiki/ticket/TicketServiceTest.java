package dev.tsumiki.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tsumiki.IntegrationTest;
import dev.tsumiki.TestData;
import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.PageView;
import dev.tsumiki.common.UserType;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.sprint.SprintState;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class TicketServiceTest {

    @Autowired
    TicketService ticketService;

    @Autowired
    ProjectService projectService;

    @Autowired
    TestData data;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    long projectId;
    long aliceId;
    long claudeId;
    Actor alice;

    @BeforeEach
    void createProjectWithMembers() {
        projectId = data.project("APP");
        aliceId = data.human("alice");
        claudeId = data.agent("claude");
        data.member(projectId, aliceId);
        data.member(projectId, claudeId);
        alice = new Actor(aliceId, "alice", UserType.HUMAN, false);
    }

    @Test
    void createsTicketWithDefaultsAppendedToItsContext() {
        TicketDetail first = create(TicketType.TASK, "First");
        TicketDetail second = ticketService.create(alice, "APP", new CreateTicketCommand(TicketType.BUG, "Second",
                "Steps", TicketStatus.ANALYSIS, Priority.HIGH, claudeId, null, null));

        assertThat(first.key()).isEqualTo("APP-1");
        assertThat(first.status()).isEqualTo(TicketStatus.BACKLOG);
        assertThat(first.priority()).isEqualTo(Priority.MEDIUM);
        assertThat(first.description()).isEmpty();
        assertThat(first.assignee()).isNull();
        assertThat(first.reporter().login()).isEqualTo("alice");
        assertThat(first.sortOrder()).isEqualTo(1000);
        assertThat(first.progress()).isNull();
        assertThat(second.key()).isEqualTo("APP-2");
        assertThat(second.assignee().login()).isEqualTo("claude");
        assertThat(second.sortOrder()).isEqualTo(2000);
    }

    @Test
    void rejectsInvalidReferences() {
        long otherProject = data.project("OTH");
        long foreignEpic = data.ticket(otherProject, TicketType.EPIC, aliceId);
        long foreignSprint = data.sprint(otherProject, SprintState.PLANNED);
        long closedSprint = data.sprint(projectId, SprintState.CLOSED);
        long plannedSprint = data.sprint(projectId, SprintState.PLANNED);
        long outsider = data.human("bob");
        create(TicketType.TASK, "Task");
        create(TicketType.EPIC, "Epic");

        assertInvalid("epicKey", () -> createWith(TicketType.TASK, null, "OTH-" + number(foreignEpic), null));
        assertInvalid("epicKey", () -> createWith(TicketType.TASK, null, "APP-1", null));
        assertInvalid("epicKey", () -> createWith(TicketType.EPIC, null, "APP-2", null));
        assertInvalid("sprintId", () -> createWith(TicketType.TASK, null, null, foreignSprint));
        assertInvalid("sprintId", () -> createWith(TicketType.TASK, null, null, closedSprint));
        assertInvalid("sprintId", () -> createWith(TicketType.EPIC, null, null, plannedSprint));
        assertInvalid("assigneeId", () -> createWith(TicketType.TASK, outsider, null, null));
        jdbc.sql("update app_user set active = false where id = ?").param(claudeId).update();
        assertInvalid("assigneeId", () -> createWith(TicketType.TASK, claudeId, null, null));
        assertThat(data.count("ticket", "project_id = ?", projectId)).isEqualTo(2);
    }

    @Test
    void nonMemberCannotSeeTickets() {
        create(TicketType.TASK, "Secret");
        Actor bob = new Actor(data.human("bob"), "bob", UserType.HUMAN, false);

        assertThatThrownBy(() -> ticketService.get(bob, "APP-1")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> ticketService.create(bob, "APP", task("Mine"))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> ticketService.list(bob, "APP", filter(null, null, null)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void patchSetsClearsAndKeepsFields() {
        create(TicketType.EPIC, "Epic");
        long sprintId = data.sprint(projectId, SprintState.PLANNED);
        create(TicketType.TASK, "Task");

        TicketDetail set = ticketService.update(alice, "APP-2", new UpdateTicketCommand("Renamed", "Text", null,
                Priority.URGENT, Optional.of(claudeId), Optional.of("APP-1"), Optional.of(sprintId), null));
        TicketDetail untouched = ticketService.update(alice, "APP-2",
                new UpdateTicketCommand(null, null, null, null, null, null, null, null));
        TicketDetail cleared = ticketService.update(alice, "APP-2", new UpdateTicketCommand(null, null, null, null,
                Optional.empty(), Optional.empty(), Optional.empty(), null));

        assertThat(set.title()).isEqualTo("Renamed");
        assertThat(set.priority()).isEqualTo(Priority.URGENT);
        assertThat(set.assignee().id()).isEqualTo(claudeId);
        assertThat(set.epic()).isEqualTo(new EpicRef("APP-1", "Epic"));
        assertThat(set.sprintId()).isEqualTo(sprintId);
        assertThat(untouched.description()).isEqualTo("Text");
        assertThat(untouched.assignee()).isNotNull();
        assertThat(untouched.epic()).isNotNull();
        assertThat(untouched.sprintId()).isEqualTo(sprintId);
        assertThat(cleared.assignee()).isNull();
        assertThat(cleared.epic()).isNull();
        assertThat(cleared.sprintId()).isNull();
        assertThat(cleared.title()).isEqualTo("Renamed");
        assertThat(ticketService.get(alice, "APP-1").progress()).isEqualTo(new Progress(0, 0));
    }

    @Test
    void staleVersionConflictsAndMissingVersionWins() {
        TicketDetail created = create(TicketType.TASK, "Task");
        ticketService.update(alice, "APP-1", titled("Second", created.version()));

        assertThatThrownBy(() -> ticketService.update(alice, "APP-1", titled("Stale", created.version())))
                .isInstanceOf(ConflictException.class);
        assertThat(ticketService.update(alice, "APP-1", titled("Last", null)).title()).isEqualTo("Last");
    }

    @Test
    void patchingTheSprintAppendsToTheTargetContext() {
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        createWith(TicketType.TASK, null, null, sprintId);
        create(TicketType.TASK, "Backlog");

        TicketDetail moved = ticketService.update(alice, "APP-2", new UpdateTicketCommand(null, null, null, null,
                null, null, Optional.of(sprintId), null));

        assertThat(moved.sortOrder()).isEqualTo(2000);
    }

    @Test
    void movesBetweenContextsWithPlacementAndStatus() {
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        for (int i = 0; i < 3; i++) {
            createWith(TicketType.TASK, null, null, sprintId);
        }
        create(TicketType.TASK, "Backlog");

        TicketDetail top = ticketService.move(alice, "APP-4", new MoveTicketCommand(Optional.of(sprintId), null, null));
        TicketDetail between = ticketService.move(alice, "APP-3",
                new MoveTicketCommand(Optional.of(sprintId), TicketStatus.REVIEW, "APP-1"));
        TicketDetail backlog = ticketService.move(alice, "APP-1", new MoveTicketCommand(Optional.empty(), null, null));

        assertThat(top.sortOrder()).isEqualTo(0);
        assertThat(between.sortOrder()).isEqualTo(1500);
        assertThat(between.status()).isEqualTo(TicketStatus.REVIEW);
        assertThat(backlog.sprintId()).isNull();
        assertThat(backlog.sortOrder()).isEqualTo(1000);
        assertThat(keys(ticketService.list(alice, "APP", filter(null, String.valueOf(sprintId), null))))
                .containsExactly("APP-4", "APP-3", "APP-2");
        assertInvalid("afterKey", () -> ticketService.move(alice, "APP-2",
                new MoveTicketCommand(Optional.of(sprintId), null, "APP-1")));
    }

    @Test
    void renumbersTheContextWhenTheGapCollapses() {
        for (int i = 0; i < 3; i++) {
            create(TicketType.TASK, "Task");
        }

        for (int i = 0; i < 40; i++) {
            ticketService.move(alice, i % 2 == 0 ? "APP-3" : "APP-2", new MoveTicketCommand(Optional.empty(), null, "APP-1"));
        }

        List<TicketSummary> items = ticketService.list(alice, "APP", filter(null, null, null)).items();
        assertThat(items).extracting(TicketSummary::key).containsExactly("APP-1", "APP-2", "APP-3");
        // without renumbering, 40 halvings would leave a gap of about 1e-9
        assertThat(items.get(1).sortOrder() - items.get(0).sortOrder()).isGreaterThan(0.1);
    }

    @Test
    void logsSystemCommentsExactlyForRealChanges() {
        long sprintId = jdbc.sql("insert into sprint (project_id, name) values (?, 'Sprint 3') returning id")
                .param(projectId).query(Long.class).single();
        create(TicketType.EPIC, "Epic");
        create(TicketType.TASK, "Task");

        ticketService.update(alice, "APP-2", new UpdateTicketCommand("Renamed", null, TicketStatus.BACKLOG,
                Priority.HIGH, Optional.empty(), Optional.empty(), Optional.empty(), null));
        ticketService.update(alice, "APP-2", new UpdateTicketCommand(null, null, TicketStatus.ANALYSIS, null,
                Optional.of(claudeId), Optional.of("APP-1"), null, null));
        ticketService.move(alice, "APP-2", new MoveTicketCommand(Optional.of(sprintId), TicketStatus.IN_PROGRESS, null));
        ticketService.update(alice, "APP-2", new UpdateTicketCommand(null, null, null, null,
                Optional.of(aliceId), Optional.empty(), Optional.empty(), null));

        assertThat(jdbc.sql("""
                        select body from comment c join ticket t on t.id = c.ticket_id
                        where t.number = 2 and t.project_id = ? and c.kind = 'SYSTEM' and c.author_id = ? order by c.id""")
                .params(projectId, aliceId).query(String.class).list())
                .containsExactly(
                        "Status: BACKLOG → ANALYSIS",
                        "Assignee: none → claude",
                        "Epic: none → APP-1",
                        "Status: ANALYSIS → IN_PROGRESS",
                        "Moved to sprint \"Sprint 3\"",
                        "Assignee: claude → alice",
                        "Epic: APP-1 → none",
                        "Moved to backlog");
        assertThat(ticketService.get(alice, "APP-2").commentCount()).isEqualTo(8);
    }

    @Test
    void listsWithFiltersShortcutsSearchSortingAndPaging() {
        long activeSprint = data.sprint(projectId, SprintState.ACTIVE);
        Actor claude = new Actor(claudeId, "claude", UserType.AGENT, false);
        create(TicketType.EPIC, "Epic");
        ticketService.create(alice, "APP", new CreateTicketCommand(TicketType.BUG, "Login fails", "100% broken",
                TicketStatus.ANALYSIS, Priority.URGENT, claudeId, "APP-1", activeSprint));
        ticketService.create(alice, "APP", new CreateTicketCommand(TicketType.TASK, "Write docs", null,
                TicketStatus.DONE, Priority.LOW, aliceId, null, null));
        create(TicketType.TASK, "Unassigned login task");

        assertThat(keys(ticketService.list(claude, "APP", filter("me", null, null)))).containsExactly("APP-2");
        assertThat(keys(ticketService.list(alice, "APP", filter("none", null, null)))).containsExactly("APP-1", "APP-4");
        assertThat(keys(ticketService.list(alice, "APP", filter(null, "active", null)))).containsExactly("APP-2");
        assertThat(keys(ticketService.list(alice, "APP", filter(null, "backlog", null))))
                .containsExactly("APP-1", "APP-3", "APP-4");
        assertThat(keys(ticketService.list(alice, "APP", filter(null, null, "LOGIN")))).containsExactly("APP-2", "APP-4");
        assertThat(keys(ticketService.list(alice, "APP", filter(null, null, "100%")))).containsExactly("APP-2");
        assertThat(keys(ticketService.list(alice, "APP", filter(null, null, "3")))).containsExactly("APP-3");
        assertThat(keys(ticketService.list(alice, "APP", filter(null, null, " app-3 ")))).containsExactly("APP-3");
        assertThat(keys(ticketService.list(alice, "APP", new TicketFilter(TicketType.TASK,
                List.of(TicketStatus.DONE, TicketStatus.ANALYSIS), null, null, null, null, null, 0, 50))))
                .containsExactly("APP-3");
        assertThat(keys(ticketService.list(alice, "APP", new TicketFilter(null, null, null, "APP-1", null, null,
                null, 0, 50)))).containsExactly("APP-2");
        assertThat(keys(ticketService.list(alice, "APP", new TicketFilter(null, null, null, "none", null, null,
                "priority", 0, 50)))).containsExactly("APP-1", "APP-4", "APP-3");

        PageView<TicketSummary> page = ticketService.list(alice, "APP", new TicketFilter(null, null, null, null, null,
                null, "updated", 1, 3));
        assertThat(page.total()).isEqualTo(4);
        assertThat(page.items()).hasSize(1);
        assertInvalid("size", () -> ticketService.list(alice, "APP", new TicketFilter(null, null, null, null, null,
                null, null, 0, 201)));
    }

    @Test
    void nextReturnsTheMostUrgentOpenTicketOfTheCaller() {
        Actor claude = new Actor(claudeId, "claude", UserType.AGENT, false);
        assertThat(ticketService.next(claude, null, null)).isEmpty();

        ticketService.create(alice, "APP", assigned("Low", TicketStatus.ANALYSIS, Priority.LOW));
        ticketService.create(alice, "APP", assigned("Backlog", TicketStatus.BACKLOG, Priority.URGENT));
        ticketService.create(alice, "APP", assigned("High", TicketStatus.IN_PROGRESS, Priority.HIGH));
        ticketService.create(alice, "APP", assigned("Done", TicketStatus.DONE, Priority.URGENT));

        assertThat(ticketService.next(claude, null, null).orElseThrow().key()).isEqualTo("APP-3");
        assertThat(ticketService.next(claude, "APP", List.of(TicketStatus.ANALYSIS)).orElseThrow().key())
                .isEqualTo("APP-1");
        assertThat(ticketService.next(alice, null, null)).isEmpty();
    }

    @Test
    void nextSkipsEpicsAndReviewAndTakesBacklogTicketsOfTheActiveSprint() {
        Actor claude = new Actor(claudeId, "claude", UserType.AGENT, false);
        long sprintId = data.sprint(projectId, SprintState.ACTIVE);
        ticketService.create(alice, "APP", new CreateTicketCommand(TicketType.EPIC, "Epic", null,
                TicketStatus.REVIEW, Priority.URGENT, claudeId, null, null));
        ticketService.create(alice, "APP", assigned("Review", TicketStatus.REVIEW, Priority.URGENT));
        ticketService.create(alice, "APP", assigned("Backlog", TicketStatus.BACKLOG, Priority.URGENT));
        ticketService.create(alice, "APP", new CreateTicketCommand(TicketType.TASK, "Planned", null,
                TicketStatus.BACKLOG, Priority.LOW, claudeId, null, sprintId));

        assertThat(ticketService.next(claude, null, null).orElseThrow().key()).isEqualTo("APP-4");
        assertThat(ticketService.next(claude, "APP", List.of(TicketStatus.REVIEW)).orElseThrow().key())
                .isEqualTo("APP-2");
    }

    @Test
    void listsEpicsInOrderWithProgressAndWithoutDescription() {
        long second = data.ticket(projectId, TicketType.EPIC, aliceId);
        long first = data.ticket(projectId, TicketType.EPIC, aliceId);
        jdbc.sql("update ticket set sort_order = 1, description = 'Long text' where id = ?").param(first).update();
        long done = data.ticket(projectId, TicketType.TASK, aliceId, first, null);
        data.ticket(projectId, TicketType.BUG, aliceId, first, null);
        jdbc.sql("update ticket set status = 'DONE' where id = ?").param(done).update();
        data.comment(first, aliceId);

        List<TicketDetail> epics = ticketService.epics(alice, "APP");

        assertThat(epics).extracting(TicketDetail::key)
                .containsExactly("APP-" + number(first), "APP-" + number(second));
        assertThat(epics).extracting(TicketDetail::progress).containsExactly(new Progress(1, 2), new Progress(0, 0));
        assertThat(epics.getFirst().description()).isEmpty();
        assertThat(epics.getFirst().commentCount()).isEqualTo(1);
    }

    @Test
    void listsEpicsWithAFixedNumberOfQueries() {
        long epic = data.ticket(projectId, TicketType.EPIC, aliceId);
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            ticketService.epics(alice, "APP");
            long oneEpic = statistics.getPrepareStatementCount();
            for (int i = 0; i < 3; i++) {
                long other = data.ticket(projectId, TicketType.EPIC, claudeId);
                data.ticket(projectId, TicketType.TASK, aliceId, other, null);
                data.comment(other, claudeId);
            }
            data.ticket(projectId, TicketType.TASK, aliceId, epic, null);

            statistics.clear();
            assertThat(ticketService.epics(alice, "APP")).hasSize(4);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(oneEpic);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void memberWithAssignedTicketsCannotBeRemoved() {
        ticketService.create(alice, "APP", assigned("Task", TicketStatus.ANALYSIS, Priority.MEDIUM));

        assertThatThrownBy(() -> projectService.removeMember(alice, "APP", claudeId)).isInstanceOf(ConflictException.class);
        projectService.removeMember(alice, "APP", aliceId);
        assertThat(projectService.isActiveMember("APP", aliceId)).isFalse();
    }

    private TicketDetail create(TicketType type, String title) {
        return ticketService.create(alice, "APP", new CreateTicketCommand(type, title, null, null, null, null, null, null));
    }

    private TicketDetail createWith(TicketType type, Long assigneeId, String epicKey, Long sprintId) {
        return ticketService.create(alice, "APP",
                new CreateTicketCommand(type, "Ticket", null, null, null, assigneeId, epicKey, sprintId));
    }

    private CreateTicketCommand assigned(String title, TicketStatus status, Priority priority) {
        return new CreateTicketCommand(TicketType.TASK, title, null, status, priority, claudeId, null, null);
    }

    private static CreateTicketCommand task(String title) {
        return new CreateTicketCommand(TicketType.TASK, title, null, null, null, null, null, null);
    }

    private static UpdateTicketCommand titled(String title, Long version) {
        return new UpdateTicketCommand(title, null, null, null, null, null, null, version);
    }

    private static TicketFilter filter(String assignee, String sprint, String q) {
        return new TicketFilter(null, null, assignee, null, sprint, q, null, 0, 50);
    }

    private static List<String> keys(PageView<TicketSummary> page) {
        return page.items().stream().map(TicketSummary::key).toList();
    }

    private long number(long ticketId) {
        return jdbc.sql("select number from ticket where id = ?").param(ticketId).query(Long.class).single();
    }

    private static void assertInvalid(String field, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ValidationException.class,
                e -> assertThat(e.field()).isEqualTo(field));
    }
}
