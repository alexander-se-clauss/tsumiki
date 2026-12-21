package dev.tsumiki.ticket;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pull_request")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class PullRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "repository_id", nullable = false)
    private long repositoryId;

    @Column(name = "repository", nullable = false, columnDefinition = "text")
    private String repository;

    @Column(name = "number", nullable = false)
    private long number;

    @Column(name = "title", nullable = false, columnDefinition = "text")
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, columnDefinition = "text")
    private PullRequestState state;

    @Column(name = "draft", nullable = false)
    private boolean draft;

    @Column(name = "head_ref", nullable = false, columnDefinition = "text")
    private String headRef;

    @Column(name = "base_ref", nullable = false, columnDefinition = "text")
    private String baseRef;

    @Column(name = "head_sha", nullable = false, columnDefinition = "text")
    private String headSha;

    @Enumerated(EnumType.STRING)
    @Column(name = "checks", nullable = false, columnDefinition = "text")
    private CheckState checks = CheckState.NONE;

    /** Whether the checks still have to be read once the pull request is closed; open ones are always read. */
    @Column(name = "checks_due", nullable = false)
    private boolean checksDue = true;

    @Column(name = "disconnected", nullable = false)
    private boolean disconnected;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "merged_at")
    private Instant mergedAt;

    PullRequestEntity(Long projectId, long repositoryId, long number, String headSha) {
        this.projectId = projectId;
        this.repositoryId = repositoryId;
        this.number = number;
        this.headSha = headSha;
    }
}
