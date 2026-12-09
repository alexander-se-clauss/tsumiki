package dev.tsumiki.project;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ProjectMemberRepository extends JpaRepository<ProjectMemberEntity, ProjectMemberId> {

    @Query("select m.id.userId from ProjectMemberEntity m where m.id.projectId = :projectId")
    List<Long> findUserIds(long projectId);
}
