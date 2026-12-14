package dev.tsumiki.github;

/** The connection and whether it was created ({@code false}: an existing disconnected one was reconnected). */
public record ConnectResult(ConnectionView connection, boolean created) {
}
