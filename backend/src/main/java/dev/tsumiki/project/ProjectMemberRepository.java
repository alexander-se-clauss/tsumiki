package dev.tsumiki.project;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProjectMemberRepository extends JpaRepository<ProjectMemberEntity, ProjectMemberId> {
}
