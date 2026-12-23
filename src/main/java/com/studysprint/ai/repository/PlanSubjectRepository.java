package com.studysprint.ai.repository;

import com.studysprint.ai.entity.PlanSubject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlanSubjectRepository extends JpaRepository<PlanSubject, UUID> {
    List<PlanSubject> findByStudyPlanId(UUID studyPlanId);
}
