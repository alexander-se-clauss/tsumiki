package dev.tsumiki.project;

import static dev.tsumiki.common.Limits.MARKDOWN_MAX;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Creates a project. {@code description} is optional. */
public record CreateProjectCommand(
        @NotNull @Pattern(regexp = "^[A-Z][A-Z0-9]{1,9}$",
                message = "must be 2 to 10 upper-case letters or digits, starting with a letter") String key,
        @NotBlank @Size(max = 100) String name,
        @Size(max = MARKDOWN_MAX) String description) {
}
