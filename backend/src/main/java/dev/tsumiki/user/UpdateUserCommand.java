package dev.tsumiki.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update of a user: a {@code null} field stays unchanged. None of the fields can be cleared. */
public record UpdateUserCommand(
        @Size(max = 100) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String name,
        Boolean active,
        Boolean admin,
        String password) {
}
