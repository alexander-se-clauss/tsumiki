package dev.tsumiki.github;

import jakarta.validation.constraints.NotBlank;

/** A new fine-grained token for a connected repository. */
public record ReplaceTokenCommand(@NotBlank String token) {

    @Override
    public String toString() {
        return "ReplaceTokenCommand[token=***]";
    }
}
