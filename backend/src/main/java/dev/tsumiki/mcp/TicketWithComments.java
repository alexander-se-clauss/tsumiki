package dev.tsumiki.mcp;

import dev.tsumiki.ticket.CommentView;
import dev.tsumiki.ticket.TicketDetail;
import java.util.List;

/** A ticket with all its comments, oldest first: the full context in one tool call. */
record TicketWithComments(TicketDetail ticket, List<CommentView> comments) {
}
