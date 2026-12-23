package com.studysprint.ai.repository;

import com.studysprint.ai.entity.StudyTask;
import com.studysprint.ai.entity.enums.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudyTaskRepository extends JpaRepository<StudyTask, UUID> {
    Optional<StudyTask> findByIdAndUserId(UUID id, UUID userId);

    @Query("SELECT t FROM StudyTask t JOIN FETCH t.sprint s JOIN FETCH t.studyPlan p WHERE t.id = :taskId AND t.user.id = :userId")
    Optional<StudyTask> findByIdAndUserIdWithContext(UUID taskId, UUID userId);

    @Query("SELECT t FROM StudyTask t JOIN FETCH t.sprint s JOIN FETCH t.studyPlan p " +
           "WHERE t.user.id = :userId AND p.status = 'ACTIVE' AND s.sprintDate = :date " +
           "ORDER BY t.scheduledStartTime ASC, t.priority DESC, t.createdAt ASC")
    List<StudyTask> findTodayTasks(UUID userId, LocalDate date);

    @Query("SELECT t FROM StudyTask t JOIN FETCH t.sprint s " +
           "WHERE t.studyPlan.id = :planId AND t.user.id = :userId " +
           "ORDER BY s.sprintDate ASC, t.scheduledStartTime ASC")
    List<StudyTask> findByPlanAndUserWithSprint(UUID planId, UUID userId);

    @Query("SELECT t FROM StudyTask t JOIN FETCH t.sprint s " +
           "WHERE t.studyPlan.id = :planId AND t.user.id = :userId " +
           "AND t.status IN ('PENDING', 'IN_PROGRESS') AND s.sprintDate < :today " +
           "ORDER BY s.sprintDate ASC, t.priority DESC")
    List<StudyTask> findOverdueTasks(UUID planId, UUID userId, LocalDate today);

    @Query("SELECT t FROM StudyTask t JOIN FETCH t.sprint s JOIN FETCH t.studyPlan p " +
           "WHERE t.user.id = :userId AND p.status = 'ACTIVE' " +
           "AND t.status IN ('PENDING', 'IN_PROGRESS') AND s.sprintDate < :today " +
           "ORDER BY s.sprintDate ASC")
    List<StudyTask> findAllOverdueActiveTasks(UUID userId, LocalDate today);

    List<StudyTask> findByUserId(UUID userId);
    long countByUserId(UUID userId);
    long countByUserIdAndStatus(UUID userId, TaskStatus status);
    long countByStatus(TaskStatus status);

    @Query("SELECT t FROM StudyTask t JOIN t.studyPlan p WHERE t.user.id = :userId AND p.status = 'ACTIVE'")
    List<StudyTask> findAllActiveTasksByUser(UUID userId);
}
