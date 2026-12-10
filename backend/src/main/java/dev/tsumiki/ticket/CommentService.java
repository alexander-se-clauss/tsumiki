package dev.tsumiki.ticket;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ForbiddenException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.PageView;
import dev.tsumiki.project.ProjectRef;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.user.UserRef;
import dev.tsumiki.user.UserService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comments on tickets, visible to the members of the ticket's project. Users edit and delete
 * their own USER comments, admins may delete any USER comment. SYSTEM comments are read-only.
 */
@Service
@RequiredArgsConstructor
public class CommentService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final CommentRepository comments;
    private final TicketRepository tickets;
    private final TicketLookup lookup;
    private final ProjectService projectService;
    private final UserService userService;
    private final Clock clock;

    /** All comments of the ticket, oldest first. */
    @Transactional(readOnly = true)
    public List<CommentView> list(Actor actor, String ticketKey) {
        ProjectRef project = lookup.projectOf(actor, ticketKey);
        TicketEntity ticket = lookup.ticket(project, ticketKey);
        List<CommentEntity> all = comments.findByTicketIdOrderByCreatedAtAscIdAsc(ticket.getId());
        Map<Long, UserRef> authors = authors(all);
        String key = TicketLookup.key(project, ticket);
        return all.stream().map(comment -> toView(key, comment, authors.get(comment.getAuthorId()))).toList();
    }

    /** The activity log of the project: the comments of all its tickets, newest first. */
    @Transactional(readOnly = true)
    public PageView<ActivityItem> activity(Actor actor, String projectKey, int page, int size) {
        ProjectRef project = projectService.requireMember(actor, projectKey);
        Page<CommentEntity> found = comments.findByProjectId(project.id(), Paging.of(page, size, NEWEST_FIRST));
        Map<Long, UserRef> authors = authors(found.getContent());
        Map<Long, TicketRef> refs = tickets.findAllById(
                        found.stream().map(CommentEntity::getTicketId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(TicketEntity::getId, ticket -> new TicketRef(
                        TicketLookup.key(project, ticket), ticket.getType(), ticket.getTitle())));
        List<ActivityItem> items = found.stream()
                .map(comment -> {
                    TicketRef ticket = refs.get(comment.getTicketId());
                    return new ActivityItem(ticket,
                            toView(ticket.key(), comment, authors.get(comment.getAuthorId())));
                })
                .toList();
        return new PageView<>(items, page, size, found.getTotalElements());
    }

    @Transactional
    public CommentView add(Actor actor, String ticketKey, CommentCommand command) {
        ProjectRef project = lookup.projectOf(actor, ticketKey);
        TicketEntity ticket = lookup.ticket(project, ticketKey);
        CommentEntity comment = comments.save(new CommentEntity(ticket.getId(), actor.userId(), CommentKind.USER,
                command.body(), clock.instant()));
        return toView(TicketLookup.key(project, ticket), comment);
    }

    /** Edits the actor's own USER comment. */
    @Transactional
    public CommentView update(Actor actor, long id, CommentCommand command) {
        Located located = locate(actor, id);
        CommentEntity comment = located.comment();
        requireUserComment(comment);
        if (comment.getAuthorId() != actor.userId()) {
            throw new ForbiddenException("Only the author can edit a comment");
        }
        comment.setBody(command.body());
        comment.setUpdatedAt(clock.instant());
        return toView(located.ticketKey(), comment);
    }

    /** Deletes the actor's own USER comment; admins may delete any USER comment. */
    @Transactional
    public void delete(Actor actor, long id) {
        CommentEntity comment = locate(actor, id).comment();
        requireUserComment(comment);
        if (comment.getAuthorId() != actor.userId() && !actor.admin()) {
            throw new ForbiddenException("Only the author or an admin can delete a comment");
        }
        comments.delete(comment);
    }

    /** The comment and the key of its ticket, if the actor may access the ticket's project. */
    private Located locate(Actor actor, long id) {
        return comments.findById(id)
                .flatMap(comment -> tickets.findById(comment.getTicketId())
                        .filter(ticket -> projectService.canAccess(actor, ticket.getProjectId()))
                        .map(ticket -> new Located(comment,
                                TicketLookup.key(projectService.ref(ticket.getProjectId()), ticket))))
                .orElseThrow(() -> new NotFoundException("Comment " + id + " not found"));
    }

    private static void requireUserComment(CommentEntity comment) {
        if (comment.getKind() == CommentKind.SYSTEM) {
            throw new ForbiddenException("System comments cannot be changed");
        }
    }

    private Map<Long, UserRef> authors(List<CommentEntity> list) {
        return userService.findRefs(list.stream().map(CommentEntity::getAuthorId).collect(Collectors.toSet()));
    }

    private CommentView toView(String ticketKey, CommentEntity comment) {
        return toView(ticketKey, comment,
                userService.findRefs(List.of(comment.getAuthorId())).get(comment.getAuthorId()));
    }

    private static CommentView toView(String ticketKey, CommentEntity comment, UserRef author) {
        return new CommentView(comment.getId(), ticketKey, comment.getKind(), author, comment.getBody(),
                comment.getCreatedAt(), comment.getUpdatedAt());
    }

    private record Located(CommentEntity comment, String ticketKey) {
    }
}
