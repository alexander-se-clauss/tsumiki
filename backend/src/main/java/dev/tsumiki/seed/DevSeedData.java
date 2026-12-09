package dev.tsumiki.seed;

import static dev.tsumiki.ticket.TicketStatus.ANALYSIS;
import static dev.tsumiki.ticket.TicketStatus.BACKLOG;
import static dev.tsumiki.ticket.TicketStatus.DONE;
import static dev.tsumiki.ticket.TicketStatus.DRAFT;
import static dev.tsumiki.ticket.TicketStatus.IN_PROGRESS;
import static dev.tsumiki.ticket.TicketStatus.REVIEW;
import static dev.tsumiki.ticket.TicketType.BUG;
import static dev.tsumiki.ticket.TicketType.EPIC;
import static dev.tsumiki.ticket.TicketType.TASK;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.UserType;
import dev.tsumiki.project.CreateProjectCommand;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.sprint.CreateSprintCommand;
import dev.tsumiki.sprint.SprintService;
import dev.tsumiki.ticket.CommentCommand;
import dev.tsumiki.ticket.CommentService;
import dev.tsumiki.ticket.CreateTicketCommand;
import dev.tsumiki.ticket.Priority;
import dev.tsumiki.ticket.TicketService;
import dev.tsumiki.ticket.TicketStatus;
import dev.tsumiki.ticket.TicketType;
import dev.tsumiki.user.CreateUserCommand;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import java.time.Clock;
import java.time.LocalDate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Demo data for local development, only with the {@code dev} profile: an agent "claude-code", a
 * project DEMO with epics, tasks and bugs in every status, an active and a planned sprint. Runs
 * after the admin bootstrap (on {@link ApplicationReadyEvent}) as that admin, and only once:
 * nothing happens if the agent already exists.
 */
@Slf4j
@Component
@Profile("dev")
class DevSeedData {

    static final String AGENT = "claude-code";
    static final String PROJECT = "DEMO";

    private final UserService userService;
    private final ProjectService projectService;
    private final SprintService sprintService;
    private final TicketService ticketService;
    private final CommentService commentService;
    private final Clock clock;
    private final String adminLogin;

    DevSeedData(UserService userService, ProjectService projectService, SprintService sprintService,
            TicketService ticketService, CommentService commentService, Clock clock,
            @Value("${tsumiki.admin.login:}") String adminLogin) {
        this.userService = userService;
        this.projectService = projectService;
        this.sprintService = sprintService;
        this.ticketService = ticketService;
        this.commentService = commentService;
        this.clock = clock;
        this.adminLogin = adminLogin;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seed() {
        if (userService.findByLogin(AGENT).isPresent()) {
            return;
        }
        UserView adminUser = userService.findByLogin(adminLogin).filter(UserView::admin).orElse(null);
        if (adminUser == null) {
            log.warn("Dev seed skipped: TSUMIKI_ADMIN_LOGIN does not name an admin.");
            return;
        }
        Actor admin = adminUser.toActor();
        UserView agent = userService.create(admin, new CreateUserCommand(AGENT, "Claude Code", UserType.AGENT, null, false));
        projectService.create(admin, new CreateProjectCommand(PROJECT, "Demo", "A demo project with **sample data**."));
        projectService.addMember(admin, PROJECT, agent.id());

        LocalDate today = LocalDate.now(clock);
        long active = sprintService.create(admin, PROJECT,
                new CreateSprintCommand("Sprint 1", "Ship the first usable version", today.minusDays(3), today.plusDays(11))).id();
        sprintService.start(admin, active);
        long planned = sprintService.create(admin, PROJECT,
                new CreateSprintCommand("Sprint 2", "Polish", today.plusDays(11), today.plusDays(25))).id();

        String login = ticket(admin, EPIC, "User login", BACKLOG, Priority.HIGH, null, null, null);
        String board = ticket(admin, EPIC, "Board", BACKLOG, Priority.MEDIUM, null, null, null);
        ticket(admin, TASK, "Login form", DONE, Priority.HIGH, adminUser.id(), login, active);
        ticket(admin, TASK, "Session handling", REVIEW, Priority.HIGH, agent.id(), login, active);
        String dragDrop = ticket(admin, TASK, "Drag cards between lanes", IN_PROGRESS, Priority.MEDIUM, agent.id(), board, active);
        ticket(admin, BUG, "Card jumps back after drop", ANALYSIS, Priority.URGENT, agent.id(), board, active);
        ticket(admin, TASK, "Lane colours", DRAFT, Priority.LOW, null, board, active);
        ticket(admin, TASK, "Password reset by admin", BACKLOG, Priority.MEDIUM, null, login, planned);
        ticket(admin, BUG, "Typo on the login page", BACKLOG, Priority.LOW, null, null, null);
        ticket(admin, TASK, "Keyboard shortcuts", BACKLOG, Priority.LOW, null, null, null);

        commentService.add(admin, dragDrop, new CommentCommand("Use `@hello-pangea/dnd`, it supports keyboard dragging."));
        commentService.add(agent.toActor(), dragDrop, new CommentCommand("Started. Lanes are droppable, cards draggable."));
        log.info("Dev seed: created project {} with agent '{}'", PROJECT, AGENT);
    }

    private String ticket(Actor actor, TicketType type, String title, TicketStatus status, Priority priority,
            Long assigneeId, String epicKey, Long sprintId) {
        return ticketService.create(actor, PROJECT, new CreateTicketCommand(type, title,
                "Sample " + type.name().toLowerCase() + ".", status, priority, assigneeId, epicKey, sprintId)).key();
    }
}
