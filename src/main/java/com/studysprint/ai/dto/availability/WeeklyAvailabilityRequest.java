package com.studysprint.ai.dto.availability;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

public record WeeklyAvailabilityRequest(
        @NotNull(message = "Availability days are required.")
        @Size(min = 1, max = 7, message = "Provide between 1 and 7 weekday entries.")
        @Valid
        List<DayAvailabilityDto> days
) {
    public record DayAvailabilityDto(
            @NotNull(message = "Day of week is required.")
            DayOfWeek dayOfWeek,

            boolean enabled,

            @NotNull
            @DecimalMin(value = "0.0")
            @DecimalMax(value = "16.0")
            BigDecimal maxStudyHours,

            @Min(0)
            @Max(120)
            int preferredBreakMinutes,

            @Valid
            List<SlotDto> slots
    ) {}

    public record SlotDto(
            @NotNull(message = "Start time is required.")
            LocalTime startTime,

            @NotNull(message = "End time is required.")
            LocalTime endTime,

            @Size(max = 60)
            String label
    ) {}
}
