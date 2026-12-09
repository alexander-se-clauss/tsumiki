package dev.tsumiki.ticket;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.project.ProjectRef;
import dev.tsumiki.project.ProjectService;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Resolves ticket keys such as {@code APP-42} for the services of this feature. */
@Component
@RequiredArgsConstructor
class TicketLookup {

    private static final Pattern KEY = Pattern.compile("([A-Z][A-Z0-9]{1,9})-([1-9][0-9]{0,8})");

    private final TicketRepository tickets;
    private final ProjectService projectService;

    /** The project of the ticket key if the actor may access it, else 404. */
    ProjectRef projectOf(Actor actor, String ticketKey) {
        Matcher matcher = KEY.matcher(ticketKey);
        if (!matcher.matches()) {
            throw notFound(ticketKey);
        }
        return projectService.requireMember(actor, matcher.group(1));
    }

    TicketEntity ticket(ProjectRef project, String ticketKey) {
        return findInProject(project, ticketKey).orElseThrow(() -> notFound(ticketKey));
    }

    /** The ticket with this key if it belongs to the project. */
    Optional<TicketEntity> findInProject(ProjectRef project, String ticketKey) {
        Matcher matcher = KEY.matcher(ticketKey);
        if (!matcher.matches() || !matcher.group(1).equals(project.key())) {
            return Optional.empty();
        }
        return tickets.findByProjectIdAndNumber(project.id(), Integer.parseInt(matcher.group(2)));
    }

    static String key(ProjectRef project, TicketEntity ticket) {
        return project.key() + "-" + ticket.getNumber();
    }

    private static NotFoundException notFound(String ticketKey) {
        return new NotFoundException("Ticket " + ticketKey + " not found");
    }
}
