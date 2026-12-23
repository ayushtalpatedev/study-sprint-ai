package com.studysprint.ai.dto.plan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdatePlanRequest(
        @NotBlank @Size(max = 180) String title,
        @NotBlank @Size(max = 2000) String goal,
        LocalDate targetDate
) {}
