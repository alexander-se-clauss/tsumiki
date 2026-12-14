package dev.tsumiki.user;

import dev.tsumiki.common.UserType;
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
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "login", nullable = false, length = 100)
    private String login;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private UserType type;

    @Column(name = "admin", nullable = false)
    private boolean admin;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Marks the protected GitHub author; only created by {@link UserRepository#insertGithubAuthor()}. */
    @Column(name = "github_author", nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private boolean githubAuthor;

    UserEntity(String login, String name, UserType type, Instant createdAt) {
        this.login = login;
        this.name = name;
        this.type = type;
        this.createdAt = createdAt;
    }
}
