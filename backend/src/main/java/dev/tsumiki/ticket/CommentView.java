package dev.tsumiki.ticket;

import dev.tsumiki.user.UserRef;
import java.time.Instant;

public record CommentView(
        long id,
        String ticketKey,
        CommentKind kind,
        UserRef author,
        String body,
        Instant createdAt,
        Instant updatedAt) {
}
