package dev.tsumiki.github;

/** State of a repository connection, derived from its stored row and the running sync. */
public enum ConnectionState {
    DISCONNECTED,
    /** Connected, the first full import has not completed yet. */
    IMPORTING,
    CONNECTED,
    /** A sync job is running for the connection (set by the sync, DEMO-44). */
    SYNCING,
    ERROR
}
