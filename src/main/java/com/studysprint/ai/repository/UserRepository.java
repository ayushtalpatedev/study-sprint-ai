package com.studysprint.ai.repository;

import com.studysprint.ai.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Page<User> findByDeletedAtIsNull(Pageable pageable);
    long countByDeletedAtIsNull();
    long countByDeletedAtIsNullAndEmailVerifiedTrue();
    long countByDeletedAtIsNullAndActiveTrue();
}
