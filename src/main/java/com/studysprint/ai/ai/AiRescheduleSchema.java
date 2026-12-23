package com.studysprint.ai.ai;

import java.util.List;

/**
 * Structured JSON output schema expected from Google Gemini for Missed Task Rescheduling.
 */
public record AiRescheduleSchema(
        boolean deadlineFeasible,
        String explanation,
        List<String> alternativeSuggestions,
        List<RescheduledTaskItem> rescheduledTasks
) {
    public record RescheduledTaskItem(
            String taskId,
            String newDate,
            String scheduledStartTime,
            String scheduledEndTime,
            int estimatedMinutes,
            String newPriority,
            String reason
    ) {}
}
