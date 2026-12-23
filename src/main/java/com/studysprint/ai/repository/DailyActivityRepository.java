package com.studysprint.ai.repository;

import com.studysprint.ai.entity.DailyActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyActivityRepository extends JpaRepository<DailyActivity, UUID> {
    Optional<DailyActivity> findByUserIdAndActivityDate(UUID userId, LocalDate activityDate);

    List<DailyActivity> findByUserIdAndActivityDateBetweenOrderByActivityDateAsc(UUID userId, LocalDate start, LocalDate end);

    List<DailyActivity> findByUserIdOrderByActivityDateAsc(UUID userId);

    @Query("SELECT COALESCE(SUM(d.studyMinutes), 0) FROM DailyActivity d WHERE d.user.id = :userId")
    long sumStudyMinutesByUserId(UUID userId);

    @Query("SELECT COALESCE(SUM(d.completedTasks), 0) FROM DailyActivity d WHERE d.user.id = :userId")
    long sumCompletedTasksByUserId(UUID userId);
}
