package com.studysprint.ai.dto.auth;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record AuthUserResponse(
        UUID id,
        String fullName,
        String email,
        boolean emailVerified,
        String timezone,
        Set<String> roles,
        boolean hasActivePlan,
        boolean hasAnyPlan,
        Instant createdAt
) {}
