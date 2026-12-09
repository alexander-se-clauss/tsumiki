package dev.tsumiki.web;

import jakarta.validation.constraints.NotBlank;

record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank String newPassword) {
}
