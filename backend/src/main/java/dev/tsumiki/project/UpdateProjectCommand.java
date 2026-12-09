package dev.tsumiki.project;

import static dev.tsumiki.common.Limits.MARKDOWN_MAX;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update of a project: a {@code null} field stays unchanged. An empty description clears it. */
public record UpdateProjectCommand(
        @Size(max = 100) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String name,
        @Size(max = MARKDOWN_MAX) String description) {
}
