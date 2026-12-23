package com.studysprint.ai.repository;

import com.studysprint.ai.entity.PlanRevision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlanRevisionRepository extends JpaRepository<PlanRevision, UUID> {
    List<PlanRevision> findByStudyPlanIdAndUserIdOrderByRevisionNumberDesc(UUID studyPlanId, UUID userId);
    Optional<PlanRevision> findByIdAndStudyPlanIdAndUserId(UUID id, UUID studyPlanId, UUID userId);

    @Query("SELECT COALESCE(MAX(r.revisionNumber), 0) FROM PlanRevision r WHERE r.studyPlan.id = :planId")
    int findMaxRevisionNumber(UUID planId);
}
