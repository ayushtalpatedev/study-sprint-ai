package com.studysprint.ai.repository;

import com.studysprint.ai.entity.TaskCompletion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface TaskCompletionRepository extends JpaRepository<TaskCompletion, UUID> {
    List<TaskCompletion> findByUserIdAndActivityDateBetweenOrderByCompletedAtDesc(UUID userId, LocalDate start, LocalDate end);
    boolean existsByTaskId(UUID taskId);
    long countByUserId(UUID userId);
}
