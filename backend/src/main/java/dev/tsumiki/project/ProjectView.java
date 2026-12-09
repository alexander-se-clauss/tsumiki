package dev.tsumiki.project;

import java.time.Instant;

/** A project as shown to clients. */
public record ProjectView(String key, String name, String description, Instant createdAt) {
}
