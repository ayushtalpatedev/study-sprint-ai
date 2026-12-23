package com.studysprint.ai.dto.availability;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

public record WeeklyAvailabilityResponse(
        List<DayAvailabilityResponse> days,
        BigDecimal totalWeeklyHours,
        int activeDaysCount
) {
    public record DayAvailabilityResponse(
            DayOfWeek dayOfWeek,
            boolean enabled,
            BigDecimal maxStudyHours,
            int preferredBreakMinutes,
            List<SlotResponse> slots
    ) {}

    public record SlotResponse(
            LocalTime startTime,
            LocalTime endTime,
            String label
    ) {}
}
