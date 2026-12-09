package dev.tsumiki.web;

import jakarta.validation.constraints.NotBlank;

record LoginRequest(@NotBlank String login, @NotBlank String password) {
}
