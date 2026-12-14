package dev.tsumiki.ticket;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Result of storing a {@link PullRequestSnapshot}. {@code stale} snapshots were older than the
 * stored one and changed nothing. {@code previousState} is null for a newly stored pull request.
 * {@code ticketKeys} are the tickets the snapshot's title and head ref reference now, sorted;
 * earlier links that are no longer referenced are kept but not listed.
 */
public record PullRequestUpsert(boolean stale, @Nullable PullRequestState previousState, List<String> ticketKeys) {
}
