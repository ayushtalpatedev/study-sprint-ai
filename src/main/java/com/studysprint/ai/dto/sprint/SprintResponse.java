package com.studysprint.ai.dto.sprint;

import com.studysprint.ai.entity.enums.PriorityLevel;
import com.studysprint.ai.entity.enums.SprintStatus;
import com.studysprint.ai.entity.enums.TaskStatus;
import com.studysprint.ai.entity.enums.TaskType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record SprintResponse(
        UUID id,
        UUID studyPlanId,
        int sprintNumber,
        LocalDate sprintDate,
        String title,
        String focusSummary,
        BigDecimal estimatedHours,
        int completedTaskCount,
        int pendingTaskCount,
        BigDecimal completionPercentage,
        SprintStatus status,
        List<TaskResponse> tasks
) {
    public record TaskResponse(
            UUID id,
            UUID studyPlanId,
            UUID sprintId,
            LocalDate sprintDate,
            int sprintNumber,
            String subjectName,
            String topic,
            String title,
            String description,
            String completionCriteria,
            TaskType taskType,
            PriorityLevel priority,
            int estimatedMinutes,
            LocalTime scheduledStartTime,
            LocalTime scheduledEndTime,
            TaskStatus status,
            boolean suggestedTopic,
            boolean milestone,
            Instant completedAt
    ) {}
}
