package com.studysprint.ai.dto.plan;

import com.studysprint.ai.entity.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record GeneratePlanRequest(
        @NotNull EducationCategory educationCategory,
        String currentLevel,
        String institutionOrBoard,
        String branch,
        String yearOrSemester,
        String examName,
        @NotNull PreparationLevel preparationLevel,
        @NotNull DifficultyLevel difficultyPreference,
        @NotNull PreferredStudyTime preferredStudyTime,

        @NotBlank(message = "Study goal is required.")
        @Size(max = 2000)
        String goal,

        @NotNull(message = "Start date is required.")
        LocalDate startDate,

        @NotNull(message = "Target date is required.")
        LocalDate targetDate,

        @NotNull
        @DecimalMin("0.5")
        @DecimalMax("16.0")
        BigDecimal dailyStudyHours,

        boolean allowUnavailableDays,

        @Size(max = 2000)
        String additionalInstructions,

        @NotEmpty(message = "Add at least one subject.")
        @Valid
        List<PlanSubjectInput> subjects
) {
    public record PlanSubjectInput(
            @NotBlank(message = "Subject name is required.")
            String name,
            DifficultyLevel difficulty,
            PriorityLevel priority,
            List<String> topics
    ) {}
}
