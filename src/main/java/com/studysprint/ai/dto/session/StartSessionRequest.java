package com.studysprint.ai.dto.session;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record StartSessionRequest(
        @NotNull(message = "Task ID is required.")
        UUID taskId
) {}
