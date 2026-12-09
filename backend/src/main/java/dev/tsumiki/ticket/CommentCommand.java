package dev.tsumiki.ticket;

import jakarta.validation.constraints.NotBlank;

/** Body of a new or edited USER comment, in Markdown. */
public record CommentCommand(@NotBlank String body) {
}
