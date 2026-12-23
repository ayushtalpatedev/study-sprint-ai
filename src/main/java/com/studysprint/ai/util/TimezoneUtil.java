package com.studysprint.ai.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class TimezoneUtil {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Kolkata");

    private TimezoneUtil() {}

    public static ZoneId safeZoneId(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return DEFAULT_ZONE;
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (Exception e) {
            return DEFAULT_ZONE;
        }
    }

    public static LocalDate todayFor(String timezone) {
        return LocalDate.now(safeZoneId(timezone));
    }

    public static LocalDate dateFor(Instant instant, String timezone) {
        return instant.atZone(safeZoneId(timezone)).toLocalDate();
    }
}
