package dev.tsumiki.project;

/** Internal reference to a project for other features, which store the id. Not returned to clients. */
public record ProjectRef(long id, String key) {
}
