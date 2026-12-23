package com.studysprint.ai.repository;

import com.studysprint.ai.entity.StudySession;
import com.studysprint.ai.entity.enums.StudySessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudySessionRepository extends JpaRepository<StudySession, UUID> {
    Optional<StudySession> findByIdAndUserId(UUID id, UUID userId);

    @Query("SELECT s FROM StudySession s JOIN FETCH s.task WHERE s.id = :id AND s.user.id = :userId")
    Optional<StudySession> findByIdAndUserIdWithTask(UUID id, UUID userId);

    List<StudySession> findByUserIdAndStatusIn(UUID userId, List<StudySessionStatus> statuses);

    List<StudySession> findByTaskIdAndUserIdOrderByStartedAtDesc(UUID taskId, UUID userId);
}
