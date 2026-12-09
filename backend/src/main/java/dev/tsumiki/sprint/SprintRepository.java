package dev.tsumiki.sprint;

import org.springframework.data.jpa.repository.JpaRepository;

interface SprintRepository extends JpaRepository<SprintEntity, Long> {
}
