package dev.tsumiki.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record CreateTokenRequest(@NotBlank @Size(max = 100) String name) {
}
