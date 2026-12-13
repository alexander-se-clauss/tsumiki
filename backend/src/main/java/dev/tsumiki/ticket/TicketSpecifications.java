package dev.tsumiki.ticket;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.data.jpa.domain.Specification;

/** Filters for ticket queries. Factories for optional filters return {@code null} when the filter is not set. */
final class TicketSpecifications {

    private static final Pattern NUMBER = Pattern.compile("[1-9][0-9]{0,8}");

    private TicketSpecifications() {
    }

    static Specification<TicketEntity> inProject(long projectId) {
        return (root, query, cb) -> cb.equal(root.get("projectId"), projectId);
    }

    static Specification<TicketEntity> ofType(TicketType type) {
        return type == null ? null : (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    static Specification<TicketEntity> notOfType(TicketType type) {
        return (root, query, cb) -> cb.notEqual(root.get("type"), type);
    }

    static Specification<TicketEntity> withStatus(List<TicketStatus> statuses) {
        return statuses == null || statuses.isEmpty() ? null : (root, query, cb) -> root.get("status").in(statuses);
    }

    static Specification<TicketEntity> assignedTo(long userId) {
        return (root, query, cb) -> cb.equal(root.get("assigneeId"), userId);
    }

    static Specification<TicketEntity> unassigned() {
        return (root, query, cb) -> cb.isNull(root.get("assigneeId"));
    }

    static Specification<TicketEntity> inEpic(long epicId) {
        return (root, query, cb) -> cb.equal(root.get("epicId"), epicId);
    }

    static Specification<TicketEntity> withoutEpic() {
        return (root, query, cb) -> cb.isNull(root.get("epicId"));
    }

    /** In the sprint, or in the backlog if {@code sprintId} is null. */
    static Specification<TicketEntity> inSprint(Long sprintId) {
        return sprintId == null
                ? (root, query, cb) -> cb.isNull(root.get("sprintId"))
                : (root, query, cb) -> cb.equal(root.get("sprintId"), sprintId);
    }

    /** In one of the sprints; nothing if there are none. */
    static Specification<TicketEntity> inSprints(List<Long> sprintIds) {
        return sprintIds.isEmpty() ? nothing() : (root, query, cb) -> root.get("sprintId").in(sprintIds);
    }

    /**
     * Case-insensitive substring of title or description; {@code %} and {@code _} match literally.
     * A plain number ({@code 42}) or a key of the project ({@code app-42}, any case) also matches that ticket.
     */
    static Specification<TicketEntity> containing(String text, String projectKey) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String pattern = "%" + text.toLowerCase()
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Integer number = ticketNumber(text.trim(), projectKey);
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'),
                number == null ? cb.disjunction() : cb.equal(root.get("number"), number));
    }

    private static Integer ticketNumber(String text, String projectKey) {
        String prefix = projectKey + "-";
        String number = text.regionMatches(true, 0, prefix, 0, prefix.length()) ? text.substring(prefix.length()) : text;
        return NUMBER.matcher(number).matches() ? Integer.valueOf(number) : null;
    }

    static Specification<TicketEntity> nothing() {
        return (root, query, cb) -> cb.disjunction();
    }
}
