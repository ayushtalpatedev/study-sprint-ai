package com.studysprint.ai.repository;

import com.studysprint.ai.entity.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SprintRepository extends JpaRepository<Sprint, UUID> {
    List<Sprint> findByStudyPlanIdOrderBySprintNumberAsc(UUID studyPlanId);

    @Query("SELECT DISTINCT s FROM Sprint s LEFT JOIN FETCH s.tasks WHERE s.studyPlan.id = :planId ORDER BY s.sprintNumber ASC")
    List<Sprint> findByStudyPlanIdWithTasks(UUID planId);

    @Query("SELECT DISTINCT s FROM Sprint s LEFT JOIN FETCH s.tasks JOIN FETCH s.studyPlan p WHERE s.id = :sprintId AND p.user.id = :userId")
    Optional<Sprint> findByIdAndUserIdWithTasks(UUID sprintId, UUID userId);

    Optional<Sprint> findByStudyPlanIdAndSprintDate(UUID studyPlanId, LocalDate sprintDate);

    @Query("SELECT s FROM Sprint s JOIN s.studyPlan p WHERE p.user.id = :userId AND p.status = 'ACTIVE' AND s.sprintDate = :date ORDER BY s.sprintNumber ASC")
    List<Sprint> findActiveSprintsForUserByDate(UUID userId, LocalDate date);
}
