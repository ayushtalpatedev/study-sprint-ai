package com.studysprint.ai.dto.ai;

import com.studysprint.ai.entity.enums.AiGenerationStatus;
import com.studysprint.ai.entity.enums.AiRequestType;
import com.studysprint.ai.entity.enums.RevisionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AiRescheduleDtos() {

    public record RescheduleRequest(
            String studentNote,
            boolean allowUnavailableDays
    ) {}

    public record ReschedulePreviewResponse(
            UUID revisionId,
            UUID planId,
            int revisionNumber,
            RevisionStatus status,
            boolean deadlineFeasible,
            String explanation,
            List<String> alternativeSuggestions,
            List<TaskChangeItem> changes,
            int preservedCompletedTasksCount,
            Instant createdAt
    ) {}

    public record TaskChangeItem(
            UUID taskId,
            String taskTitle,
            String subjectName,
            LocalDate beforeDate,
            LocalDate afterDate,
            String beforeTime,
            String afterTime,
            int estimatedMinutes,
            String priority,
            String reason
    ) {}

    public record RevisionActionRequest(
            UUID revisionId
    ) {}

    public record AiHistoryItem(
            UUID id,
            UUID studyPlanId,
            AiRequestType requestType,
            AiGenerationStatus status,
            int attemptCount,
            String modelName,
            Integer latencyMs,
            String errorMessage,
            Instant createdAt
    ) {}
}
