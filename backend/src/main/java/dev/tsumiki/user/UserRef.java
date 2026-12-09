package dev.tsumiki.user;

import dev.tsumiki.common.UserType;

/** Short reference to a user, embedded in other views (assignee, reporter, author). */
public record UserRef(long id, String login, String name, UserType type) {
}
