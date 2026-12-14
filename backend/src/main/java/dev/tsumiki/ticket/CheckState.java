package dev.tsumiki.ticket;

/** Aggregate result of the GitHub check runs of a pull request's head commit. */
public enum CheckState {
    NONE,
    PENDING,
    SUCCESS,
    FAILURE
}
