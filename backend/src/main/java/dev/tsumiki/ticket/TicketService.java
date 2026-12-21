package dev.tsumiki.ticket;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.PageView;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.project.MemberRemovingEvent;
import dev.tsumiki.project.ProjectRef;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.sprint.SprintCompletingEvent;
import dev.tsumiki.sprint.SprintDeletingEvent;
import dev.tsumiki.sprint.SprintRef;
import dev.tsumiki.sprint.SprintService;
import dev.tsumiki.sprint.SprintState;
import dev.tsumiki.user.UserRef;
import dev.tsumiki.user.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tickets: create, read, update, move, delete, list and the "next ticket" helper. Tickets of
 * projects the actor cannot access do not exist for them ({@link NotFoundException}). Changes of
 * status, assignee, epic and sprint are logged as SYSTEM comments in the same transaction.
 */
@Service
@RequiredArgsConstructor
public class TicketService {

    private static final double GAP = 1000;
    /** Below this gap the midpoint loses precision, so the context is renumbered first. */
    private static final double MIN_GAP = 1e-6;
    private static final Sort BY_PRIORITY = Sort.by("priorityRank", "sortOrder", "id");
    private static final List<TicketStatus> NEXT_STARTED_STATUSES =
            List.of(TicketStatus.DRAFT, TicketStatus.ANALYSIS, TicketStatus.IN_PROGRESS);
    private static final String NONE = "none";

    private final EntityManager entityManager;
    private final TicketRepository tickets;
    private final CommentRepository comments;
    private final PullRequestService pullRequestService;
    private final TicketLookup lookup;
    private final ProjectService projectService;
    private final SprintService sprintService;
    private final UserService userService;
    private final Clock clock;

    /** Called by GitHub sync under the active connection lock. Only the first merged snapshot can complete work. */
    @Transactional
    public void syncPullRequest(long projectId, PullRequestSnapshot snapshot, @Nullable Instant baseline,
            String defaultBranch) {
        PullRequestUpsert result = pullRequestService.upsert(projectId, snapshot);
        if (result.stale() || result.previousState() == PullRequestState.MERGED
                || snapshot.state() != PullRequestState.MERGED || baseline == null
                || snapshot.mergedAt() == null || !snapshot.mergedAt().isAfter(baseline)
                || !snapshot.baseRef().equals(defaultBranch)) {
            return;
        }
        ProjectRef project = projectService.ref(projectId);
        for (String key : result.ticketKeys()) {
            TicketEntity ticket = lookup.ticket(project, key);
            // Linking may already have loaded this ticket into the persistence context.
            entityManager.refresh(ticket, LockModeType.PESSIMISTIC_WRITE);
            if (ticket.getStatus() == TicketStatus.REVIEW) {
                long authorId = userService.githubAuthor().id();
                Snapshot before = Snapshot.of(ticket);
                ticket.setStatus(TicketStatus.DONE);
                ticket.setUpdatedAt(clock.instant());
                logChanges(authorId, project, before, ticket);
                addSystemComment(authorId, ticket, "Pull request merged: " + snapshot.repository() + "#" + snapshot.number());
            }
        }
    }

    @Transactional
    public TicketDetail create(Actor actor, String projectKey, CreateTicketCommand command) {
        ProjectRef project = projectService.requireMember(actor, projectKey);
        if (command.assigneeId() != null) {
            requireAssignable(project, command.assigneeId());
        }
        Long epicId = command.epicKey() == null ? null : epicId(project, command.type(), command.epicKey());
        if (command.sprintId() != null) {
            requireSprint(project, command.type(), command.sprintId());
        }
        int number = projectService.nextTicketNumber(project.id());
        TicketEntity ticket = new TicketEntity(project.id(), number, command.type(), command.title(), actor.userId(),
                appendOrder(project.id(), command.sprintId()), clock.instant());
        if (command.description() != null) {
            ticket.setDescription(command.description());
        }
        if (command.status() != null) {
            ticket.setStatus(command.status());
        }
        if (command.priority() != null) {
            ticket.setPriority(command.priority());
        }
        ticket.setAssigneeId(command.assigneeId());
        ticket.setEpicId(epicId);
        ticket.setSprintId(command.sprintId());
        return toDetail(project, tickets.save(ticket));
    }

    @Transactional(readOnly = true)
    public TicketDetail get(Actor actor, String ticketKey) {
        ProjectRef project = lookup.projectOf(actor, ticketKey);
        return toDetail(project, lookup.ticket(project, ticketKey));
    }

    /** Partial update; changing the sprint appends the ticket to the end of the target context. */
    @Transactional
    public TicketDetail update(Actor actor, String ticketKey, UpdateTicketCommand command) {
        ProjectRef project = lookup.projectOf(actor, ticketKey);
        TicketEntity ticket = lookup.ticket(project, ticketKey);
        if (command.version() != null && command.version() != ticket.getVersion()) {
            throw new ConflictException("Ticket " + ticketKey + " was changed in the meantime (version "
                    + ticket.getVersion() + ")");
        }
        Snapshot before = Snapshot.of(ticket);
        if (command.title() != null) {
            ticket.setTitle(command.title());
        }
        if (command.description() != null) {
            ticket.setDescription(command.description());
        }
        if (command.status() != null) {
            ticket.setStatus(command.status());
        }
        if (command.priority() != null) {
            ticket.setPriority(command.priority());
        }
        if (command.assigneeId() != null) {
            Long assigneeId = command.assigneeId().orElse(null);
            if (assigneeId != null && !assigneeId.equals(ticket.getAssigneeId())) {
                requireAssignable(project, assigneeId);
            }
            ticket.setAssigneeId(assigneeId);
        }
        if (command.epicKey() != null) {
            ticket.setEpicId(command.epicKey().map(key -> epicId(project, ticket.getType(), key)).orElse(null));
        }
        if (command.sprintId() != null) {
            Long sprintId = command.sprintId().orElse(null);
            if (!Objects.equals(sprintId, ticket.getSprintId())) {
                if (sprintId != null) {
                    requireSprint(project, ticket.getType(), sprintId);
                }
                ticket.setSortOrder(appendOrder(project.id(), sprintId));
                ticket.setSprintId(sprintId);
            }
        }
        ticket.setUpdatedAt(clock.instant());
        logChanges(actor.userId(), project, before, ticket);
        return toDetail(project, ticket);
    }

    /**
     * Places the ticket in a context (sprint or backlog) directly after {@code afterKey}, or at the
     * top, and optionally sets its status.
     */
    @Transactional
    public TicketDetail move(Actor actor, String ticketKey, MoveTicketCommand command) {
        ProjectRef project = lookup.projectOf(actor, ticketKey);
        TicketEntity ticket = lookup.ticket(project, ticketKey);
        Long sprintId = command.sprintId().orElse(null);
        if (sprintId != null && !sprintId.equals(ticket.getSprintId())) {
            requireSprint(project, ticket.getType(), sprintId);
        }
        Snapshot before = Snapshot.of(ticket);
        double sortOrder = placement(project, ticket.getId(), sprintId, command.afterKey());
        // placement may have renumbered the context, which detaches all loaded entities
        ticket = tickets.findById(ticket.getId()).orElseThrow();
        ticket.setSprintId(sprintId);
        ticket.setSortOrder(sortOrder);
        if (command.status() != null) {
            ticket.setStatus(command.status());
        }
        ticket.setUpdatedAt(clock.instant());
        logChanges(actor.userId(), project, before, ticket);
        return toDetail(project, ticket);
    }

    /** Deletes the ticket; the database cascades to its comments and clears it as epic of other tickets. */
    @Transactional
    public void delete(Actor actor, String ticketKey) {
        ProjectRef project = lookup.projectOf(actor, ticketKey);
        tickets.delete(lookup.ticket(project, ticketKey));
    }

    @Transactional(readOnly = true)
    public PageView<TicketSummary> list(Actor actor, String projectKey, TicketFilter filter) {
        ProjectRef project = projectService.requireMember(actor, projectKey);
        PageRequest pageRequest = Paging.of(filter.page(), filter.size(), sort(filter.sort()));
        Specification<TicketEntity> spec = Stream.of(
                        TicketSpecifications.inProject(project.id()),
                        TicketSpecifications.ofType(filter.type()),
                        TicketSpecifications.withStatus(filter.status()),
                        assigneeFilter(actor, filter.assignee()),
                        epicFilter(project, filter.epic()),
                        sprintFilter(project, filter.sprint()),
                        TicketSpecifications.containing(filter.q(), project.key()))
                .filter(Objects::nonNull)
                .reduce(Specification.unrestricted(), Specification::and);
        Page<TicketEntity> page = tickets.findAll(spec, pageRequest);
        return new PageView<>(toSummaries(project, page.getContent()), filter.page(), filter.size(), page.getTotalElements());
    }

    /**
     * The first ticket (not epic) assigned to the actor by priority (urgent first), then order;
     * optionally restricted to one project and to statuses. By default it is a ticket in DRAFT,
     * ANALYSIS or IN_PROGRESS, or a BACKLOG ticket in the active sprint of its project.
     */
    @Transactional(readOnly = true)
    public Optional<TicketDetail> next(Actor actor, String projectKey, List<TicketStatus> statuses) {
        Specification<TicketEntity> spec = TicketSpecifications.assignedTo(actor.userId())
                .and(TicketSpecifications.notOfType(TicketType.EPIC))
                .and(statuses == null || statuses.isEmpty()
                        ? TicketSpecifications.withStatus(NEXT_STARTED_STATUSES)
                                .or(TicketSpecifications.withStatus(List.of(TicketStatus.BACKLOG))
                                        .and(TicketSpecifications.inSprints(sprintService.findActiveIds())))
                        : TicketSpecifications.withStatus(statuses));
        if (projectKey != null) {
            spec = spec.and(TicketSpecifications.inProject(projectService.requireMember(actor, projectKey).id()));
        }
        return tickets.findBy(spec, query -> query.sortBy(BY_PRIORITY).first())
                .map(ticket -> toDetail(projectService.ref(ticket.getProjectId()), ticket));
    }

    /** All epics of the project with progress, in order. Their description is left empty to keep the list small. */
    @Transactional(readOnly = true)
    public List<TicketDetail> epics(Actor actor, String projectKey) {
        ProjectRef project = projectService.requireMember(actor, projectKey);
        return toDetails(project, tickets.findByProjectIdAndTypeOrderBySortOrderAscIdAsc(project.id(), TicketType.EPIC),
                false);
    }

    /** Moves the open (not DONE) tickets of a completing sprint to the end of the target context. */
    @EventListener
    public void onSprintCompleting(SprintCompletingEvent event) {
        moveAll(event.actorId(), event.projectId(),
                tickets.findBySprintIdAndStatusNotOrderBySortOrderAscIdAsc(event.sprintId(), TicketStatus.DONE),
                event.targetSprintId());
    }

    /** Moves the tickets of a sprint being deleted to the end of the backlog. */
    @EventListener
    public void onSprintDeleting(SprintDeletingEvent event) {
        moveAll(event.actorId(), event.projectId(), tickets.findBySprintIdOrderBySortOrderAscIdAsc(event.sprintId()),
                null);
    }

    /** Vetoes removing a project member who still has assigned tickets in the project. */
    @EventListener
    public void onMemberRemoving(MemberRemovingEvent event) {
        if (tickets.existsByProjectIdAndAssigneeId(event.projectId(), event.userId())) {
            throw new ConflictException("The user still has assigned tickets in this project");
        }
    }

    private void requireAssignable(ProjectRef project, long userId) {
        if (!projectService.isActiveMember(project.key(), userId)) {
            throw new ValidationException("assigneeId", "must be an active member of the project");
        }
    }

    private long epicId(ProjectRef project, TicketType type, String epicKey) {
        if (type == TicketType.EPIC) {
            throw new ValidationException("epicKey", "an epic cannot belong to an epic");
        }
        return lookup.findInProject(project, epicKey)
                .filter(epic -> epic.getType() == TicketType.EPIC)
                .orElseThrow(() -> new ValidationException("epicKey", "must be an epic of the same project"))
                .getId();
    }

    private void requireSprint(ProjectRef project, TicketType type, long sprintId) {
        if (type == TicketType.EPIC) {
            throw new ValidationException("sprintId", "epics cannot be put into a sprint");
        }
        SprintRef sprint = sprintService.findRef(sprintId)
                .filter(s -> s.projectId() == project.id())
                .orElseThrow(() -> new ValidationException("sprintId", "must be a sprint of the same project"));
        if (sprint.state() == SprintState.CLOSED) {
            throw new ValidationException("sprintId", "must not be a closed sprint");
        }
    }

    /** Sort order for the end of a context. */
    private double appendOrder(long projectId, Long sprintId) {
        return tickets.findFirstByProjectIdAndSprintIdOrderBySortOrderDesc(projectId, sprintId)
                .map(last -> last.getSortOrder() + GAP)
                .orElse(GAP);
    }

    /** Sort order directly after {@code afterKey}, or at the top if it is null; renumbers if the gap is too small. */
    private double placement(ProjectRef project, long ticketId, Long sprintId, String afterKey) {
        if (afterKey == null) {
            return tickets.findFirstByProjectIdAndSprintIdAndIdNotOrderBySortOrderAsc(project.id(), sprintId, ticketId)
                    .map(first -> first.getSortOrder() - GAP)
                    .orElse(GAP);
        }
        TicketEntity after = lookup.findInProject(project, afterKey)
                .filter(t -> t.getId() != ticketId && Objects.equals(t.getSprintId(), sprintId))
                .orElseThrow(() -> new ValidationException("afterKey", "must be another ticket in the target context"));
        Optional<TicketEntity> next = tickets.findFirstByProjectIdAndSprintIdAndIdNotAndSortOrderGreaterThanOrderBySortOrderAsc(
                project.id(), sprintId, ticketId, after.getSortOrder());
        if (next.isEmpty()) {
            return after.getSortOrder() + GAP;
        }
        if (next.get().getSortOrder() - after.getSortOrder() < MIN_GAP) {
            tickets.renumber(project.id(), sprintId);
            return placement(project, ticketId, sprintId, afterKey);
        }
        return (after.getSortOrder() + next.get().getSortOrder()) / 2;
    }

    private Specification<TicketEntity> assigneeFilter(Actor actor, String assignee) {
        if (assignee == null) {
            return null;
        }
        return switch (assignee) {
            case "me" -> TicketSpecifications.assignedTo(actor.userId());
            case NONE -> TicketSpecifications.unassigned();
            default -> TicketSpecifications.assignedTo(parseId("assignee", assignee));
        };
    }

    /** An unknown epic key matches no ticket. */
    private Specification<TicketEntity> epicFilter(ProjectRef project, String epic) {
        if (epic == null) {
            return null;
        }
        if (epic.equals(NONE)) {
            return TicketSpecifications.withoutEpic();
        }
        return lookup.findInProject(project, epic)
                .map(e -> TicketSpecifications.inEpic(e.getId()))
                .orElseGet(TicketSpecifications::nothing);
    }

    /** Without an active sprint, {@code active} matches no ticket. */
    private Specification<TicketEntity> sprintFilter(ProjectRef project, String sprint) {
        if (sprint == null) {
            return null;
        }
        return switch (sprint) {
            case "backlog" -> TicketSpecifications.inSprint(null);
            case "active" -> sprintService.findActive(project.id())
                    .map(s -> TicketSpecifications.inSprint(s.id()))
                    .orElseGet(TicketSpecifications::nothing);
            default -> TicketSpecifications.inSprint(parseId("sprint", sprint));
        };
    }

    private static long parseId(String field, String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new ValidationException(field, "is not a valid value");
        }
    }

    private static Sort sort(String sort) {
        return switch (sort) {
            case "order" -> Sort.by("sortOrder", "id");
            case "updated" -> Sort.by(Sort.Direction.DESC, "updatedAt", "id");
            case "priority" -> BY_PRIORITY;
            default -> throw new ValidationException("sort", "must be one of order, updated, priority");
        };
    }

    /** Appends the tickets, keeping their order, to the end of a context and logs the move. */
    private void moveAll(long actorId, long projectId, List<TicketEntity> moving, Long sprintId) {
        double sortOrder = appendOrder(projectId, sprintId);
        String comment = sprintComment(sprintId);
        for (TicketEntity ticket : moving) {
            ticket.setSprintId(sprintId);
            ticket.setSortOrder(sortOrder);
            ticket.setUpdatedAt(clock.instant());
            addSystemComment(actorId, ticket, comment);
            sortOrder += GAP;
        }
    }

    private void logChanges(long actorId, ProjectRef project, Snapshot before, TicketEntity ticket) {
        if (before.status() != ticket.getStatus()) {
            addSystemComment(actorId, ticket, "Status: " + before.status() + " → " + ticket.getStatus());
        }
        if (!Objects.equals(before.assigneeId(), ticket.getAssigneeId())) {
            Map<Long, UserRef> users = userService.findRefs(
                    Stream.of(before.assigneeId(), ticket.getAssigneeId()).filter(Objects::nonNull).toList());
            addSystemComment(actorId, ticket, "Assignee: " + login(users, before.assigneeId())
                    + " → " + login(users, ticket.getAssigneeId()));
        }
        if (!Objects.equals(before.epicId(), ticket.getEpicId())) {
            addSystemComment(actorId, ticket, "Epic: " + epicKey(project, before.epicId())
                    + " → " + epicKey(project, ticket.getEpicId()));
        }
        if (!Objects.equals(before.sprintId(), ticket.getSprintId())) {
            addSystemComment(actorId, ticket, sprintComment(ticket.getSprintId()));
        }
    }

    private String sprintComment(Long sprintId) {
        return sprintId == null
                ? "Moved to backlog"
                : "Moved to sprint \"" + sprintService.findRef(sprintId).orElseThrow().name() + "\"";
    }

    private void addSystemComment(long actorId, TicketEntity ticket, String body) {
        comments.save(new CommentEntity(ticket.getId(), actorId, CommentKind.SYSTEM, body, clock.instant()));
    }

    private static String login(Map<Long, UserRef> users, Long userId) {
        return userId == null ? NONE : users.get(userId).login();
    }

    private String epicKey(ProjectRef project, Long epicId) {
        return epicId == null ? NONE : TicketLookup.key(project, tickets.findById(epicId).orElseThrow());
    }

    /** Summaries of tickets of one project, with assignees, epics and pull requests loaded in one query each. */
    private List<TicketSummary> toSummaries(ProjectRef project, List<TicketEntity> page) {
        return toSummaries(project, page, pullRequestService.viewsByTicketId(ids(page)));
    }

    private List<TicketSummary> toSummaries(ProjectRef project, List<TicketEntity> page,
            Map<Long, List<PullRequestView>> pullRequests) {
        Map<Long, UserRef> users = userService.findRefs(
                page.stream().map(TicketEntity::getAssigneeId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, EpicRef> epics = tickets.findAllById(
                        page.stream().map(TicketEntity::getEpicId).filter(Objects::nonNull).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(TicketEntity::getId,
                        epic -> new EpicRef(TicketLookup.key(project, epic), epic.getTitle())));
        return page.stream()
                .map(ticket -> new TicketSummary(TicketLookup.key(project, ticket), ticket.getType(), ticket.getTitle(),
                        ticket.getStatus(), ticket.getPriority(), users.get(ticket.getAssigneeId()),
                        epics.get(ticket.getEpicId()), ticket.getSprintId(), ticket.getSortOrder(), ticket.getVersion(),
                        ticket.getUpdatedAt(), Checklists.count(ticket.getDescription()),
                        PullRequestService.summaryState(pullRequests.getOrDefault(ticket.getId(), List.of()))))
                .toList();
    }

    private static List<Long> ids(List<TicketEntity> list) {
        return list.stream().map(TicketEntity::getId).toList();
    }

    private TicketDetail toDetail(ProjectRef project, TicketEntity ticket) {
        // flush so that the version and the counts reflect the changes of this transaction
        tickets.flush();
        return toDetails(project, List.of(ticket), true).getFirst();
    }

    /**
     * Details of tickets of one project, with a fixed number of queries however many tickets there
     * are. Without description, the description is empty.
     */
    private List<TicketDetail> toDetails(ProjectRef project, List<TicketEntity> list, boolean withDescription) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, List<PullRequestView>> pullRequests = pullRequestService.viewsByTicketId(ids(list));
        List<TicketSummary> summaries = toSummaries(project, list, pullRequests);
        Map<Long, UserRef> reporters = userService.findRefs(
                list.stream().map(TicketEntity::getReporterId).collect(Collectors.toSet()));
        Map<Long, Long> commentCounts = comments.countByTicketIds(ids(list))
                .stream()
                .collect(Collectors.toMap(CommentRepository.CommentCount::ticketId,
                        CommentRepository.CommentCount::count));
        List<Long> epicIds = list.stream()
                .filter(ticket -> ticket.getType() == TicketType.EPIC)
                .map(TicketEntity::getId)
                .toList();
        Map<Long, TicketRepository.EpicProgress> progress = epicIds.isEmpty() ? Map.of()
                : tickets.progressByEpicIds(epicIds).stream()
                        .collect(Collectors.toMap(TicketRepository.EpicProgress::epicId, Function.identity()));
        return IntStream.range(0, list.size())
                .mapToObj(i -> {
                    TicketEntity ticket = list.get(i);
                    TicketSummary summary = summaries.get(i);
                    return new TicketDetail(summary.key(), summary.type(), summary.title(), summary.status(),
                            summary.priority(), summary.assignee(), summary.epic(), summary.sprintId(),
                            summary.sortOrder(), summary.version(), summary.updatedAt(), summary.checklist(),
                            summary.pullRequestState(), withDescription ? ticket.getDescription() : "",
                            reporters.get(ticket.getReporterId()), ticket.getCreatedAt(),
                            commentCounts.getOrDefault(ticket.getId(), 0L),
                            pullRequests.getOrDefault(ticket.getId(), List.of()), progress(ticket, progress));
                })
                .toList();
    }

    /** Progress of an epic (zero without tickets), null for other tickets. */
    private static Progress progress(TicketEntity ticket, Map<Long, TicketRepository.EpicProgress> progress) {
        if (ticket.getType() != TicketType.EPIC) {
            return null;
        }
        TicketRepository.EpicProgress counts = progress.get(ticket.getId());
        return counts == null ? new Progress(0, 0) : new Progress(counts.done(), counts.total());
    }

    /** The values whose changes are logged as system comments. */
    private record Snapshot(TicketStatus status, Long assigneeId, Long epicId, Long sprintId) {

        static Snapshot of(TicketEntity ticket) {
            return new Snapshot(ticket.getStatus(), ticket.getAssigneeId(), ticket.getEpicId(), ticket.getSprintId());
        }
    }
}
