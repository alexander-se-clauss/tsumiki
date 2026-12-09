package dev.tsumiki.sprint;

/** Internal reference to a sprint for other features, which store the id. Not returned to clients. */
public record SprintRef(long id, long projectId, String name, SprintState state) {
}
