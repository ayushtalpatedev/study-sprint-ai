package com.studysprint.ai.dto.profile;

import com.studysprint.ai.entity.enums.DifficultyLevel;
import com.studysprint.ai.entity.enums.EducationCategory;
import com.studysprint.ai.entity.enums.PreferredStudyTime;
import com.studysprint.ai.entity.enums.PreparationLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record StudentProfileResponse(
        UUID userId,
        String fullName,
        String email,
        String timezone,
        EducationCategory educationCategory,
        String currentLevel,
        String institutionOrBoard,
        String branch,
        String yearOrSemester,
        String examName,
        PreparationLevel preparationLevel,
        DifficultyLevel difficultyPreference,
        PreferredStudyTime preferredStudyTime,
        BigDecimal dailyStudyHours,
        LocalDate targetDate,
        String studyGoal,
        String additionalInstructions,
        boolean allowUnavailableDays,
        List<SubjectResponse> subjects,
        Instant updatedAt
) {
    public record SubjectResponse(
            UUID id,
            String name,
            String colorHex,
            DifficultyLevel difficulty,
            List<String> topics
    ) {}
}
