package dev.tsumiki.github;

/** State of a repository connection, derived from its stored row and the running sync. */
public enum ConnectionState {
    DISCONNECTED,
    /** Connected, the first full import has not completed yet. */
    IMPORTING,
    CONNECTED,
    /** A sync of the connection is running. */
    SYNCING,
    ERROR
}
