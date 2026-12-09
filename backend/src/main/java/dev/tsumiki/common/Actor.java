package dev.tsumiki.common;

/** The authenticated user on whose behalf a service call runs. */
public record Actor(long userId, String login, UserType type, boolean admin) {
}
