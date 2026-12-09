package dev.tsumiki.sprint;

/** Lifecycle of a sprint: PLANNED → ACTIVE → CLOSED. At most one ACTIVE sprint per project. */
public enum SprintState {
    PLANNED,
    ACTIVE,
    CLOSED
}
