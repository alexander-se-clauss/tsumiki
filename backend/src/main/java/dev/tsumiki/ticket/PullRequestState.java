package dev.tsumiki.ticket;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * State of a GitHub pull request, in the precedence of a ticket's summary state (open first). A named
 * schema, so that the nullable summary state is documented as {@code oneOf} the enum or null.
 */
@Schema(enumAsRef = true)
public enum PullRequestState {
    OPEN,
    MERGED,
    CLOSED
}
