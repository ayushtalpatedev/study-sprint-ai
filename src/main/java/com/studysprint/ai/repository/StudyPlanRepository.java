package com.studysprint.ai.repository;

import com.studysprint.ai.entity.StudyPlan;
import com.studysprint.ai.entity.enums.StudyPlanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudyPlanRepository extends JpaRepository<StudyPlan, UUID> {
    List<StudyPlan> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<StudyPlan> findByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, StudyPlanStatus status);
    Optional<StudyPlan> findByIdAndUserId(UUID id, UUID userId);

    @Query("SELECT DISTINCT p FROM StudyPlan p LEFT JOIN FETCH p.weeks WHERE p.id = :id AND p.user.id = :userId")
    Optional<StudyPlan> findByIdAndUserIdWithWeeks(UUID id, UUID userId);

    long countByStatus(StudyPlanStatus status);
}
