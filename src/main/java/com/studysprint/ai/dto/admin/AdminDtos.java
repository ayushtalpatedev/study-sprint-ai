package com.studysprint.ai.dto.admin;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record AdminDtos() {

    public record AdminDashboardResponse(
            long totalUsers,
            long verifiedUsers,
            long activeUsers,
            long activePlans,
            long draftPlans,
            long completedTasks,
            long totalTasks,
            long totalAiGenerations
    ) {}

    public record AdminUserItem(
            UUID id,
            String fullName,
            String email,
            boolean emailVerified,
            boolean active,
            String timezone,
            Set<String> roles,
            Instant createdAt
    ) {}
}
