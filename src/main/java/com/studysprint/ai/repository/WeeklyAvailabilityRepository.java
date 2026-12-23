package com.studysprint.ai.repository;

import com.studysprint.ai.entity.WeeklyAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface WeeklyAvailabilityRepository extends JpaRepository<WeeklyAvailability, UUID> {
    @Query("SELECT DISTINCT w FROM WeeklyAvailability w LEFT JOIN FETCH w.slots WHERE w.user.id = :userId")
    List<WeeklyAvailability> findByUserIdWithSlots(UUID userId);

    void deleteByUserId(UUID userId);
}
