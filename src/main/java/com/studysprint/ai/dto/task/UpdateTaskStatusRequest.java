package com.studysprint.ai.dto.task;

import com.studysprint.ai.entity.enums.TaskStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTaskStatusRequest(
        @NotNull(message = "Task status is required.")
        TaskStatus status,

        @Min(0)
        Integer actualMinutes,

        @Size(max = 1000)
        String completionNote
) {}
