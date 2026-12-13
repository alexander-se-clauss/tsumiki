package dev.tsumiki.mcp;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.ForbiddenException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.sprint.CreateSprintCommand;
import dev.tsumiki.sprint.SprintService;
import dev.tsumiki.sprint.SprintState;
import dev.tsumiki.ticket.CommentCommand;
import dev.tsumiki.ticket.CommentService;
import dev.tsumiki.ticket.CreateTicketCommand;
import dev.tsumiki.ticket.Priority;
import dev.tsumiki.ticket.TicketDetail;
import dev.tsumiki.ticket.TicketFilter;
import dev.tsumiki.ticket.TicketService;
import dev.tsumiki.ticket.TicketStatus;
import dev.tsumiki.ticket.TicketType;
import dev.tsumiki.ticket.UpdateTicketCommand;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import jakarta.validation.Validator;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/**
 * The MCP tools of docs/spec/mcp.md as plain Java: each one translates its arguments (logins,
 * ticket keys, {@code none}/{@code backlog}) into calls of the public services.
 */
@RequiredArgsConstructor
public class TsumikiTools {

    private static final int DEFAULT_LIMIT = 25;
    private static final int MAX_LIMIT = 100;
    private static final String ME = "me";
    private static final String NONE = "none";
    private static final String BACKLOG = "backlog";

    private static final McpParam PROJECT = string("project", true, "Project key, e.g. APP.");
    private static final McpParam KEY = string("key", true, "Ticket key, e.g. APP-42.");

    private final ProjectService projectService;
    private final TicketService ticketService;
    private final CommentService commentService;
    private final SprintService sprintService;
    private final UserService userService;
    private final Validator validator;

    public List<McpTool> tools() {
        return List.of(
                new McpTool("list_projects",
                        "Lists the projects you are a member of (key, name, description). Start here to find the project key.",
                        List.of(),
                        (actor, args) -> projectService.list(actor)),
                new McpTool("list_tickets",
                        "Searches the tickets of a project. Returns ticket summaries without description and comments, "
                                + "in backlog/sprint order; use get_ticket for the full ticket. All filters are optional and combined.",
                        List.of(PROJECT,
                                enumList("status", TicketStatus.class, "Only tickets in one of these statuses."),
                                string("assignee", false, "'me' (you), 'none' (unassigned) or a user login."),
                                string("epic", false, "Epic ticket key, or 'none' for tickets without epic."),
                                string("sprint", false, "Sprint id, 'backlog' (in no sprint) or 'active' (the active sprint)."),
                                enumParam("type", TicketType.class, false, "Only tickets of this type."),
                                string("query", false, "Text contained in the title or description (case-insensitive), "
                                        + "or a ticket key or number such as APP-42 or 42."),
                                integer("limit", "Maximum number of tickets, 1 to " + MAX_LIMIT + ", default " + DEFAULT_LIMIT + ".")),
                        this::listTickets),
                new McpTool("get_ticket",
                        "Reads one ticket with its full context: all fields, the Markdown description, all comments (oldest "
                                + "first, including system comments that log status, assignee, epic and sprint changes), its epic "
                                + "with description (null if it has none) and its project, whose description is the project "
                                + "briefing. Read all of it before working on the ticket.",
                        List.of(KEY),
                        (actor, args) -> withContext(actor, ticketService.get(actor, args.requiredString("key")))),
                new McpTool("next_ticket",
                        "Returns your next ticket to work on, with the same full context as get_ticket: the ticket assigned to you "
                                + "with the highest priority, then by backlog/sprint order. Never returns epics. By default it "
                                + "considers tickets in DRAFT, ANALYSIS or IN_PROGRESS and BACKLOG tickets in the active sprint, "
                                + "not REVIEW or DONE. Answers with a message if there is none.",
                        List.of(string("project", false, "Project key to restrict the search to; default: all your projects."),
                                enumList("status", TicketStatus.class, "Statuses to consider instead of the default, e.g. REVIEW.")),
                        this::nextTicket),
                new McpTool("create_ticket",
                        "Creates a ticket and returns it. Use Markdown for the description.",
                        List.of(PROJECT,
                                enumParam("type", TicketType.class, true, "TASK or BUG for work items, EPIC to group tickets."),
                                string("title", true, "Short summary, at most 200 characters."),
                                string("description", false, "Details in Markdown."),
                                enumParam("status", TicketStatus.class, false, "Initial status. Default BACKLOG."),
                                enumParam("priority", Priority.class, false, "Default MEDIUM."),
                                string("epic", false, "Key of the epic (same project) the ticket belongs to."),
                                string("assignee", false, "'me' or the login of a project member."),
                                integer("sprint", "Id of a planned or active sprint of the project (see list_sprints); default: backlog.")),
                        this::createTicket),
                new McpTool("update_ticket",
                        "Changes title, description, priority or epic of a ticket; omitted parameters stay unchanged. "
                                + "Use set_status, assign_ticket and move_to_sprint for the other fields.",
                        List.of(KEY,
                                string("title", false, "New title, at most 200 characters."),
                                string("description", false, "New description in Markdown; replaces the old one completely. "
                                        + "Requires version."),
                                enumParam("priority", Priority.class, false, "New priority."),
                                string("epic", false, "Key of the new epic, or 'none' to remove the ticket from its epic."),
                                integer("version", "The ticket version you read with get_ticket, required when changing the "
                                        + "description; if the ticket changed since, the update fails instead of overwriting the "
                                        + "other change.")),
                        this::updateTicket),
                new McpTool("set_status",
                        "Sets the workflow status of a ticket. Any transition is allowed: BACKLOG → DRAFT → ANALYSIS → "
                                + "IN_PROGRESS → REVIEW → DONE.",
                        List.of(KEY, enumParam("status", TicketStatus.class, true, "The new status.")),
                        (actor, args) -> update(actor, args.requiredString("key"), new UpdateTicketCommand(null, null,
                                args.requiredEnum("status", TicketStatus.class), null, null, null, null, null))),
                new McpTool("assign_ticket",
                        "Assigns a ticket to a project member, or removes the assignee.",
                        List.of(KEY, string("assignee", true, "'me', 'none' (unassign) or the login of a project member.")),
                        this::assignTicket),
                new McpTool("move_to_sprint",
                        "Moves a ticket into a sprint or back to the backlog, at the end of the target.",
                        List.of(KEY, string("sprint", true, "Id of a planned or active sprint of the project, or 'backlog'.")),
                        this::moveToSprint),
                new McpTool("add_comment",
                        "Adds a comment to a ticket, in Markdown. Use it to record findings, decisions, questions and results.",
                        List.of(KEY, string("body", true, "The comment in Markdown.")),
                        (actor, args) -> commentService.add(actor, args.requiredString("key"),
                                valid(new CommentCommand(args.requiredString("body"))))),
                new McpTool("edit_comment",
                        "Edits one of your own user comments and returns the updated comment.",
                        List.of(integer("id", true, "Comment id from get_ticket."),
                                string("body", true, "The replacement comment in Markdown.")),
                        (actor, args) -> commentService.update(actor, args.requiredInteger("id"),
                                valid(new CommentCommand(args.requiredString("body"))))),
                new McpTool("list_sprints",
                        "Lists the sprints of a project with id, name, goal, dates and state: the active one first, then "
                                + "planned ones by start date, then closed ones, newest first.",
                        List.of(PROJECT, enumParam("state", SprintState.class, false, "Only sprints in this state.")),
                        (actor, args) -> sprintService.list(actor, args.requiredString("project"),
                                args.enumValue("state", SprintState.class))),
                new McpTool("create_sprint",
                        "Creates a sprint in state PLANNED and returns it with its id. Put tickets into it with "
                                + "create_ticket or move_to_sprint. Starting and completing sprints is done by humans in the UI.",
                        List.of(PROJECT,
                                string("name", true, "Sprint name, at most 100 characters."),
                                string("goal", false, "What the sprint should achieve, in Markdown."),
                                string("startDate", false, "Planned start date, e.g. 2026-12-14."),
                                string("endDate", false, "Planned end date, not before the start date.")),
                        (actor, args) -> sprintService.create(actor, args.requiredString("project"),
                                valid(new CreateSprintCommand(args.requiredString("name"), args.string("goal"),
                                        args.date("startDate"), args.date("endDate"))))));
    }

    /**
     * The message of a tool error for the exceptions the REST API answers with a problem detail,
     * with the same text as the {@code detail}; empty for unexpected exceptions.
     */
    public static Optional<String> errorMessage(RuntimeException e) {
        return switch (e) {
            case ValidationException v -> Optional.of(v.field() == null ? v.getMessage() : v.field() + " " + v.getMessage());
            case NotFoundException n -> Optional.of(n.getMessage());
            case ConflictException c -> Optional.of(c.getMessage());
            case ForbiddenException f -> Optional.of(f.getMessage());
            case ObjectOptimisticLockingFailureException o -> Optional.of("The resource was changed concurrently, please retry");
            default -> Optional.empty();
        };
    }

    private Object listTickets(Actor actor, Arguments args) {
        Long limit = args.integer("limit");
        if (limit != null && (limit < 1 || limit > MAX_LIMIT)) {
            throw new ValidationException("limit", "must be between 1 and " + MAX_LIMIT);
        }
        String assignee = args.string("assignee");
        if (assignee != null && !assignee.equals(ME) && !assignee.equals(NONE)) {
            assignee = String.valueOf(userId(actor, assignee));
        }
        TicketFilter filter = new TicketFilter(args.enumValue("type", TicketType.class),
                args.enumList("status", TicketStatus.class), assignee, args.string("epic"), args.string("sprint"),
                args.string("query"), null, 0, limit == null ? DEFAULT_LIMIT : limit.intValue());
        return ticketService.list(actor, args.requiredString("project"), filter).items();
    }

    private Object nextTicket(Actor actor, Arguments args) {
        return ticketService.next(actor, args.string("project"), args.enumList("status", TicketStatus.class))
                .<Object>map(ticket -> withContext(actor, ticket))
                .orElse("No ticket is assigned to you in the requested statuses. Nothing to do right now.");
    }

    private Object createTicket(Actor actor, Arguments args) {
        String assignee = args.string("assignee");
        CreateTicketCommand command = new CreateTicketCommand(args.requiredEnum("type", TicketType.class),
                args.requiredString("title"), args.string("description"), args.enumValue("status", TicketStatus.class),
                args.enumValue("priority", Priority.class),
                assignee == null ? null : userId(actor, assignee), args.string("epic"), args.integer("sprint"));
        return ticketService.create(actor, args.requiredString("project"), valid(command));
    }

    private Object updateTicket(Actor actor, Arguments args) {
        String description = args.string("description");
        Long version = args.integer("version");
        if (description != null && version == null) {
            throw new ValidationException("version",
                    "is required when changing the description; read the ticket with get_ticket first");
        }
        String epic = args.string("epic");
        Optional<String> epicKey = epic == null ? null : Optional.of(epic).filter(key -> !key.equals(NONE));
        return update(actor, args.requiredString("key"), new UpdateTicketCommand(args.string("title"),
                description, null, args.enumValue("priority", Priority.class), null, epicKey, null, version));
    }

    private Object assignTicket(Actor actor, Arguments args) {
        String assignee = args.requiredString("assignee");
        Optional<Long> assigneeId = assignee.equals(NONE) ? Optional.empty() : Optional.of(userId(actor, assignee));
        return update(actor, args.requiredString("key"),
                new UpdateTicketCommand(null, null, null, null, assigneeId, null, null, null));
    }

    private Object moveToSprint(Actor actor, Arguments args) {
        String sprint = args.requiredString("sprint");
        Optional<Long> sprintId;
        try {
            sprintId = sprint.equals(BACKLOG) ? Optional.empty() : Optional.of(Long.parseLong(sprint));
        } catch (NumberFormatException e) {
            throw new ValidationException("sprint", "must be a sprint id or 'backlog'");
        }
        return update(actor, args.requiredString("key"),
                new UpdateTicketCommand(null, null, null, null, null, null, sprintId, null));
    }

    private TicketDetail update(Actor actor, String key, UpdateTicketCommand command) {
        return ticketService.update(actor, key, valid(command));
    }

    private TicketContext withContext(Actor actor, TicketDetail ticket) {
        String projectKey = ticket.key().substring(0, ticket.key().lastIndexOf('-'));
        return new TicketContext(ticket, commentService.list(actor, ticket.key()),
                ticket.epic() == null ? null : ticketService.get(actor, ticket.epic().key()),
                projectService.get(actor, projectKey));
    }

    /** The id of the user with this login, or of the actor for {@code me}. */
    private long userId(Actor actor, String login) {
        if (login.equals(ME)) {
            return actor.userId();
        }
        return userService.findByLogin(login)
                .map(UserView::id)
                .orElseThrow(() -> new NotFoundException("User " + login + " not found"));
    }

    /** Bean Validation of a command, as the REST controllers do with {@code @Valid}. */
    private <T> T valid(T command) {
        validator.validate(command).stream()
                .findFirst()
                .ifPresent(violation -> {
                    throw new ValidationException(violation.getPropertyPath().toString(), violation.getMessage());
                });
        return command;
    }

    private static McpParam string(String name, boolean required, String description) {
        return new McpParam(name, McpParam.Type.STRING, required, description, List.of());
    }

    private static McpParam integer(String name, String description) {
        return integer(name, false, description);
    }

    private static McpParam integer(String name, boolean required, String description) {
        return new McpParam(name, McpParam.Type.INTEGER, required, description, List.of());
    }

    private static McpParam enumParam(String name, Class<? extends Enum<?>> type, boolean required, String description) {
        return new McpParam(name, McpParam.Type.STRING, required, description, names(type));
    }

    private static McpParam enumList(String name, Class<? extends Enum<?>> type, String description) {
        return new McpParam(name, McpParam.Type.STRING_LIST, false, description, names(type));
    }

    private static List<String> names(Class<? extends Enum<?>> type) {
        return Arrays.stream(type.getEnumConstants()).map(Enum::name).toList();
    }
}
