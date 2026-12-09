package dev.tsumiki.project;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "project_member")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ProjectMemberEntity {

    @EmbeddedId
    private ProjectMemberId id;

    ProjectMemberEntity(Long projectId, Long userId) {
        this.id = new ProjectMemberId(projectId, userId);
    }
}
