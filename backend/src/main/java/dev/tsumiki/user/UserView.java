package dev.tsumiki.user;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.UserType;

/** A user as shown to clients. Never contains the password hash. */
public record UserView(long id, String login, String name, UserType type, boolean admin, boolean active) {

    /** The actor for service calls made on behalf of this user. */
    public Actor toActor() {
        return new Actor(id, login, type, admin);
    }
}
