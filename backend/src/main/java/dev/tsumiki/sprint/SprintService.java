package dev.tsumiki.sprint;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.project.ProjectRef;
import dev.tsumiki.project.ProjectService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sprints and their lifecycle PLANNED → ACTIVE → CLOSED, at most one ACTIVE sprint per project.
 * Sprints of projects the actor cannot access do not exist for them ({@link NotFoundException}).
 * Moving tickets is left to the ticket feature, via {@link SprintCompletingEvent} and
 * {@link SprintDeletingEvent}.
 */
@Service
@RequiredArgsConstructor
public class SprintService {

    private static final String BACKLOG = "BACKLOG";
    private static final Comparator<SprintEntity> EARLIEST_FIRST = Comparator
            .comparing(SprintEntity::getStartDate, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
            .thenComparing(SprintEntity::getId);
    private static final Comparator<SprintEntity> NEWEST_FIRST = Comparator
            .comparing(SprintEntity::getEndDate, Comparator.nullsLast(Comparator.<LocalDate>reverseOrder()))
            .thenComparing(SprintEntity::getId, Comparator.reverseOrder());
    /** Active first, then planned by start date, then closed, newest first. */
    private static final Comparator<SprintEntity> LIST_ORDER = Comparator
            .comparingInt((SprintEntity sprint) -> switch (sprint.getState()) {
                case ACTIVE -> 0;
                case PLANNED -> 1;
                case CLOSED -> 2;
            })
            .thenComparing((a, b) -> a.getState() == SprintState.CLOSED
                    ? NEWEST_FIRST.compare(a, b)
                    : EARLIEST_FIRST.compare(a, b));

    private final SprintRepository sprints;
    private final ProjectService projectService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** The sprints of the project in list order, optionally only those in {@code state}. */
    @Transactional(readOnly = true)
    public List<SprintView> list(Actor actor, String projectKey, SprintState state) {
        ProjectRef project = projectService.requireMember(actor, projectKey);
        return sprints.findByProjectId(project.id()).stream()
                .filter(sprint -> state == null || sprint.getState() == state)
                .sorted(LIST_ORDER)
                .map(SprintService::toView)
                .toList();
    }

    @Transactional
    public SprintView create(Actor actor, String projectKey, CreateSprintCommand command) {
        ProjectRef project = projectService.requireMember(actor, projectKey);
        SprintEntity sprint = new SprintEntity(project.id(), command.name(), clock.instant());
        if (command.goal() != null) {
            sprint.setGoal(command.goal());
        }
        sprint.setStartDate(command.startDate());
        sprint.setEndDate(command.endDate());
        requireDateOrder(sprint);
        return toView(sprints.save(sprint));
    }

    /** Partial update; closed sprints cannot be changed. */
    @Transactional
    public SprintView update(Actor actor, long id, UpdateSprintCommand command) {
        SprintEntity sprint = sprint(actor, id);
        if (sprint.getState() == SprintState.CLOSED) {
            throw new ConflictException("Sprint " + id + " is closed and cannot be changed");
        }
        if (command.name() != null) {
            sprint.setName(command.name());
        }
        if (command.goal() != null) {
            sprint.setGoal(command.goal());
        }
        if (command.startDate() != null) {
            sprint.setStartDate(command.startDate().orElse(null));
        }
        if (command.endDate() != null) {
            sprint.setEndDate(command.endDate().orElse(null));
        }
        requireDateOrder(sprint);
        return toView(sprint);
    }

    /** PLANNED → ACTIVE; a missing start date becomes today. */
    @Transactional
    public SprintView start(Actor actor, long id) {
        SprintEntity sprint = sprint(actor, id);
        if (sprint.getState() != SprintState.PLANNED) {
            throw new ConflictException("Only a planned sprint can be started");
        }
        if (sprints.findByProjectIdAndState(sprint.getProjectId(), SprintState.ACTIVE).isPresent()) {
            throw new ConflictException("Another sprint of this project is already active");
        }
        LocalDate startDate = sprint.getStartDate() != null ? sprint.getStartDate() : LocalDate.now(clock);
        requireDateOrderWithToday(startDate, sprint.getEndDate());
        sprint.setStartDate(startDate);
        sprint.setState(SprintState.ACTIVE);
        return toView(sprint);
    }

    /**
     * ACTIVE → CLOSED; a missing end date becomes today. Tickets that are not DONE move to
     * {@code moveOpenTo}: {@code "BACKLOG"} or the id of a PLANNED sprint of the same project.
     */
    @Transactional
    public SprintView complete(Actor actor, long id, CompleteSprintCommand command) {
        SprintEntity sprint = sprint(actor, id);
        if (sprint.getState() != SprintState.ACTIVE) {
            throw new ConflictException("Only the active sprint can be completed");
        }
        Long targetId = target(sprint.getProjectId(), command.moveOpenTo());
        LocalDate endDate = sprint.getEndDate() != null ? sprint.getEndDate() : LocalDate.now(clock);
        requireDateOrderWithToday(sprint.getStartDate(), endDate);
        events.publishEvent(new SprintCompletingEvent(actor.userId(), sprint.getProjectId(), id, targetId));
        sprint.setEndDate(endDate);
        sprint.setState(SprintState.CLOSED);
        return toView(sprint);
    }

    /** Deletes a PLANNED sprint; its tickets return to the backlog. */
    @Transactional
    public void delete(Actor actor, long id) {
        SprintEntity sprint = sprint(actor, id);
        if (sprint.getState() != SprintState.PLANNED) {
            throw new ConflictException("Only a planned sprint can be deleted");
        }
        events.publishEvent(new SprintDeletingEvent(actor.userId(), sprint.getProjectId(), id));
        sprints.delete(sprint);
    }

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

    /** For other features: the ids of the active sprints of all projects. */
    @Transactional(readOnly = true)
    public List<Long> findActiveIds() {
        return sprints.findByState(SprintState.ACTIVE).stream().map(SprintEntity::getId).toList();
    }

    private SprintEntity sprint(Actor actor, long id) {
        return sprints.findById(id)
                .filter(sprint -> projectService.canAccess(actor, sprint.getProjectId()))
                .orElseThrow(() -> new NotFoundException("Sprint " + id + " not found"));
    }

    /** The id of the target sprint, or null for the backlog. */
    private Long target(long projectId, String moveOpenTo) {
        if (moveOpenTo.equals(BACKLOG)) {
            return null;
        }
        try {
            return sprints.findById(Long.parseLong(moveOpenTo))
                    .filter(target -> target.getProjectId() == projectId && target.getState() == SprintState.PLANNED)
                    .orElseThrow(this::invalidTarget)
                    .getId();
        } catch (NumberFormatException e) {
            throw invalidTarget();
        }
    }

    private ValidationException invalidTarget() {
        return new ValidationException("moveOpenTo", "must be BACKLOG or a planned sprint of the same project");
    }

    private static void requireDateOrder(SprintEntity sprint) {
        if (endsBeforeStart(sprint.getStartDate(), sprint.getEndDate())) {
            throw new ValidationException("endDate", "must not be before the start date");
        }
    }

    /** A missing date defaulted to today must not contradict the other, planned date. */
    private static void requireDateOrderWithToday(LocalDate startDate, LocalDate endDate) {
        if (endsBeforeStart(startDate, endDate)) {
            throw new ConflictException("The end date (" + endDate + ") would be before the start date ("
                    + startDate + "); change the sprint's dates first");
        }
    }

    private static boolean endsBeforeStart(LocalDate startDate, LocalDate endDate) {
        return startDate != null && endDate != null && endDate.isBefore(startDate);
    }

    private static SprintView toView(SprintEntity sprint) {
        return new SprintView(sprint.getId(), sprint.getName(), sprint.getGoal(), sprint.getStartDate(),
                sprint.getEndDate(), sprint.getState());
    }

    private static SprintRef toRef(SprintEntity sprint) {
        return new SprintRef(sprint.getId(), sprint.getProjectId(), sprint.getName(), sprint.getState());
    }
}
