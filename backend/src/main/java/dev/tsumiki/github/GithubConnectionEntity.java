package dev.tsumiki.github;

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

/** A repository of a project; a null ciphertext means disconnected. */
@Entity
@Table(name = "github_connection")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class GithubConnectionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "project_id", nullable = false)
    private long projectId;

    @Column(name = "repository_id", nullable = false)
    private long repositoryId;

    @Column(name = "repository", nullable = false, columnDefinition = "text")
    private String repository;

    @Column(name = "token_ciphertext")
    private byte[] tokenCiphertext;

    @Column(name = "nonce")
    private byte[] nonce;

    @Column(name = "generation", nullable = false)
    private long generation = 1;

    @Column(name = "baseline_at")
    private Instant baselineAt;

    @Column(name = "cursor_at")
    private Instant cursorAt;

    @Column(name = "last_success_at")
    private Instant lastSuccessAt;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "failures", nullable = false)
    private int failures;

    @Enumerated(EnumType.STRING)
    @Column(name = "error_code", columnDefinition = "text")
    private ErrorCode errorCode;

    GithubConnectionEntity(long projectId, long repositoryId, String repository) {
        this.projectId = projectId;
        this.repositoryId = repositoryId;
        this.repository = repository;
    }

    boolean isConnected() {
        return tokenCiphertext != null;
    }
}
