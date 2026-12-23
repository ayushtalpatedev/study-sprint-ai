package com.studysprint.ai.dto.profile;

import com.studysprint.ai.entity.enums.DifficultyLevel;
import com.studysprint.ai.entity.enums.EducationCategory;
import com.studysprint.ai.entity.enums.PreferredStudyTime;
import com.studysprint.ai.entity.enums.PreparationLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record StudentProfileRequest(
        @Size(min = 2, max = 120)
        String fullName,

        String timezone,

        @NotNull(message = "Education category is required.")
        EducationCategory educationCategory,

        @Size(max = 100)
        String currentLevel,

        @Size(max = 160)
        String institutionOrBoard,

        @Size(max = 120)
        String branch,

        @Size(max = 60)
        String yearOrSemester,

        @Size(max = 160)
        String examName,

        @NotNull
        PreparationLevel preparationLevel,

        @NotNull
        DifficultyLevel difficultyPreference,

        @NotNull
        PreferredStudyTime preferredStudyTime,

        @NotNull
        @DecimalMin(value = "0.5", message = "Daily study hours must be at least 0.5.")
        @DecimalMax(value = "16.0", message = "Daily study hours cannot exceed 16.")
        BigDecimal dailyStudyHours,

        LocalDate targetDate,

        @Size(max = 2000)
        String studyGoal,

        @Size(max = 2000)
        String additionalInstructions,

        boolean allowUnavailableDays,

        @Valid
        List<SubjectInputDto> subjects
) {
    public record SubjectInputDto(
            @NotBlank(message = "Subject name is required.")
            @Size(max = 120)
            String name,
            @Size(max = 16)
            String colorHex,
            DifficultyLevel difficulty,
            List<String> topics
    ) {}
}
