package com.studysprint.ai.dto.plan;

import com.studysprint.ai.ai.AiRoadmapSchema;
import com.studysprint.ai.entity.enums.EducationCategory;
import com.studysprint.ai.entity.enums.StudyPlanStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record StudyPlanResponse(
        UUID id,
        String title,
        String goal,
        EducationCategory educationCategory,
        LocalDate startDate,
        LocalDate targetDate,
        int totalWeeks,
        BigDecimal totalEstimatedHours,
        StudyPlanStatus status,
        String overviewText,
        List<String> objectives,
        List<SubjectSummaryDto> subjects,
        String finalRevisionSummary,
        String assessmentSummaryJson,
        AiRoadmapSchema roadmapPreview,
        int totalTasks,
        int completedTasks,
        double completionPercentage,
        Instant activatedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public record SubjectSummaryDto(
            String subjectName,
            BigDecimal allocatedHours,
            String priority,
            String difficulty,
            List<String> topics
    ) {}
}
