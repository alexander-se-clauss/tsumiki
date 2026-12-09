package dev.tsumiki.project;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Composite primary key of {@link ProjectMemberEntity}. */
@Embeddable
record ProjectMemberId(
        @Column(name = "project_id", nullable = false) Long projectId,
        @Column(name = "user_id", nullable = false) Long userId) {
}
