package com.studysprint.ai.repository;

import com.studysprint.ai.entity.PlanWeek;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlanWeekRepository extends JpaRepository<PlanWeek, UUID> {
    List<PlanWeek> findByStudyPlanIdOrderByWeekNumberAsc(UUID studyPlanId);
}
