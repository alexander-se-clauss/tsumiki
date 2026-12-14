package dev.tsumiki.github;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** A repository as {@code owner/name} and a fine-grained token that can read it. */
public record ConnectRepositoryCommand(
        @NotNull @Pattern(regexp = REPOSITORY_PATTERN, message = "must be owner/name") String repository,
        @NotBlank String token) {

    /** Exactly two segments of letters, digits, hyphen, underscore or dot, neither of them {@code .} or {@code ..}. */
    static final String REPOSITORY_PATTERN = "(?!\\.{1,2}/)[A-Za-z0-9_.-]+/(?!\\.{1,2}$)[A-Za-z0-9_.-]+";

    @Override
    public String toString() {
        return "ConnectRepositoryCommand[repository=" + repository + ", token=***]";
    }
}
