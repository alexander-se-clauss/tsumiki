package dev.tsumiki.user;

import dev.tsumiki.common.UserType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Creates a user. {@code password} is required for humans and forbidden for agents;
 * {@code admin} is optional (default false) and only allowed for humans.
 */
public record CreateUserCommand(
        @NotBlank @Size(max = 100) String login,
        @NotBlank @Size(max = 100) String name,
        @NotNull UserType type,
        String password,
        Boolean admin) {
}
