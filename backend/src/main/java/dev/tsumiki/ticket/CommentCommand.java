package dev.tsumiki.ticket;

import static dev.tsumiki.common.Limits.MARKDOWN_MAX;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of a new or edited USER comment, in Markdown. */
public record CommentCommand(@NotBlank @Size(max = MARKDOWN_MAX) String body) {
}
