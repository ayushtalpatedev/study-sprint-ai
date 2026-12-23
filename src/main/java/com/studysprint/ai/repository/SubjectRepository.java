package com.studysprint.ai.repository;

import com.studysprint.ai.entity.Subject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubjectRepository extends JpaRepository<Subject, UUID> {
    List<Subject> findByUserIdAndArchivedFalseOrderByNameAsc(UUID userId);
    Optional<Subject> findByIdAndUserId(UUID id, UUID userId);
    Optional<Subject> findByUserIdAndNameIgnoreCase(UUID userId, String name);
}
