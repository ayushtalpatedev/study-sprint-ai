package com.studysprint.ai.dto.task;

import com.studysprint.ai.entity.enums.PriorityLevel;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public record UpdateTaskRequest(
        @NotBlank @Size(max = 220) String title,
        @Size(max = 2000) String description,
        @Size(max = 1000) String completionCriteria,
        PriorityLevel priority,
        @Min(5) @Max(480) int estimatedMinutes,
        LocalTime scheduledStartTime,
        LocalTime scheduledEndTime
) {}
