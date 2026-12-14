package dev.tsumiki.github;

import java.util.List;

/** The repository connections of a project, disconnected ones included; {@code configured} tells whether a usable encryption key is set. */
public record RepositoriesView(boolean configured, List<ConnectionView> repositories) {
}
