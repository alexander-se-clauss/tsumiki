package dev.tsumiki.mcp;

import dev.tsumiki.project.ProjectView;
import dev.tsumiki.ticket.CommentView;
import dev.tsumiki.ticket.TicketDetail;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** A ticket with all its comments (oldest first), its epic and its project: the full context in one tool call. */
record TicketContext(TicketDetail ticket, List<CommentView> comments, @Nullable TicketDetail epic, ProjectView project) {
}
