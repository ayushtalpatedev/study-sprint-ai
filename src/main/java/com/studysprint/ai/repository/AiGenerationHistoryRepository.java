package com.studysprint.ai.repository;

import com.studysprint.ai.entity.AiGenerationHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiGenerationHistoryRepository extends JpaRepository<AiGenerationHistory, UUID> {
    Page<AiGenerationHistory> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);
    long count();
}
