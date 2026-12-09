package dev.tsumiki.project;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.ForbiddenException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.UserType;
import dev.tsumiki.common.ValidationException;
import dev.tsumiki.user.UserService;
import dev.tsumiki.user.UserView;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Projects and their members. Members and admins have full access to a project; for everybody
 * else it does not exist ({@link NotFoundException}).
 */
@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserService userService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** The projects the actor is a member of; all projects for admins. */
    @Transactional(readOnly = true)
    public List<ProjectView> list(Actor actor) {
        List<ProjectEntity> visible = actor.admin()
                ? projects.findAllByOrderByKeyAsc()
                : projects.findByMember(actor.userId());
        return visible.stream().map(ProjectService::toView).toList();
    }

    @Transactional
    public ProjectView create(Actor actor, CreateProjectCommand command) {
        if (actor.type() != UserType.HUMAN) {
            throw new ForbiddenException("Only humans can create projects");
        }
        if (projects.existsByKey(command.key())) {
            throw new ConflictException("Project key '" + command.key() + "' is already taken");
        }
        ProjectEntity project = new ProjectEntity(command.key(), command.name(), clock.instant());
        if (command.description() != null) {
            project.setDescription(command.description());
        }
        projects.save(project);
        members.save(new ProjectMemberEntity(project.getId(), actor.userId()));
        return toView(project);
    }

    @Transactional(readOnly = true)
    public ProjectView get(Actor actor, String key) {
        return toView(visibleProject(actor, key));
    }

    /** Changes name and description; the key is immutable. */
    @Transactional
    public ProjectView update(Actor actor, String key, UpdateProjectCommand command) {
        ProjectEntity project = visibleProject(actor, key);
        if (command.name() != null) {
            project.setName(command.name());
        }
        if (command.description() != null) {
            project.setDescription(command.description());
        }
        return toView(project);
    }

    /** Deletes the project; the database cascades to members, tickets, sprints and comments. */
    @Transactional
    public void delete(Actor actor, String key) {
        ProjectEntity project = visibleProject(actor, key);
        if (!actor.admin()) {
            throw new ForbiddenException("Only admins can delete projects");
        }
        projects.delete(project);
    }

    /** All members, including deactivated users, sorted by login. */
    @Transactional(readOnly = true)
    public List<UserView> members(Actor actor, String key) {
        ProjectEntity project = visibleProject(actor, key);
        return userService.findAllById(members.findUserIds(project.getId()));
    }

    /** Adds an active user (human or agent) as member; does nothing if they already are one. */
    @Transactional
    public void addMember(Actor actor, String key, long userId) {
        ProjectEntity project = visibleProject(actor, key);
        UserView user = userService.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " not found"));
        if (!user.active()) {
            throw new ValidationException("userId", "is not an active user");
        }
        ProjectMemberId id = new ProjectMemberId(project.getId(), userId);
        if (!members.existsById(id)) {
            members.save(new ProjectMemberEntity(project.getId(), userId));
        }
    }

    /**
     * Removes a membership; does nothing if the user is not a member. Listeners of
     * {@link MemberRemovingEvent} can veto it (409 while the user has assigned tickets).
     */
    @Transactional
    public void removeMember(Actor actor, String key, long userId) {
        ProjectEntity project = visibleProject(actor, key);
        events.publishEvent(new MemberRemovingEvent(project.getId(), userId));
        members.deleteById(new ProjectMemberId(project.getId(), userId));
    }

    /** For other features: the project if the actor may access it (member or admin), else 404. */
    @Transactional(readOnly = true)
    public ProjectRef requireMember(Actor actor, String key) {
        ProjectEntity project = visibleProject(actor, key);
        return new ProjectRef(project.getId(), project.getKey());
    }

    /** For other features: whether the actor may access the project (member or admin). */
    @Transactional(readOnly = true)
    public boolean canAccess(Actor actor, long projectId) {
        return actor.admin() || members.existsById(new ProjectMemberId(projectId, actor.userId()));
    }

    /** For other features: whether the user is an active member of the project (assignee check). */
    @Transactional(readOnly = true)
    public boolean isActiveMember(String key, long userId) {
        return projects.findByKey(key)
                .filter(project -> members.existsById(new ProjectMemberId(project.getId(), userId)))
                .flatMap(project -> userService.findById(userId))
                .map(UserView::active)
                .orElse(false);
    }

    /** For other features: the reference of a project they already store the id of. */
    @Transactional(readOnly = true)
    public ProjectRef ref(long projectId) {
        ProjectEntity project = projects.findById(projectId)
                .orElseThrow(() -> new NotFoundException("Project " + projectId + " not found"));
        return new ProjectRef(project.getId(), project.getKey());
    }

    /** For the ticket feature: the next ticket number of the project; joins the caller's transaction. */
    @Transactional
    public int nextTicketNumber(long projectId) {
        return projects.incrementTicketCounter(projectId);
    }

    private ProjectEntity visibleProject(Actor actor, String key) {
        return projects.findByKey(key)
                .filter(project -> actor.admin()
                        || members.existsById(new ProjectMemberId(project.getId(), actor.userId())))
                .orElseThrow(() -> new NotFoundException("Project " + key + " not found"));
    }

    private static ProjectView toView(ProjectEntity project) {
        return new ProjectView(project.getKey(), project.getName(), project.getDescription(), project.getCreatedAt());
    }
}
