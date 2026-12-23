package com.studysprint.ai.dto.session;

import com.studysprint.ai.entity.enums.StudySessionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StudySessionResponse(
        UUID id,
        UUID taskId,
        String taskTitle,
        StudySessionStatus status,
        Instant startedAt,
        Instant lastResumedAt,
        Instant pausedAt,
        Instant endedAt,
        int durationSeconds,
        LocalDate activityDate
) {}
