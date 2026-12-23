package com.studysprint.ai.util;

import com.studysprint.ai.entity.DailyActivity;

import java.time.LocalDate;
import java.util.*;

public final class StreakCalculator {

    private StreakCalculator() {}

    public record StreakStats(
            int currentStreak,
            int longestStreak,
            int totalActiveDays,
            boolean activeToday
    ) {}

    public static int computeActivityScore(int completedTasks, int studyMinutes) {
        return Math.max(0, (completedTasks * 20) + Math.max(0, studyMinutes));
    }

    public static int computeActivityLevel(int score) {
        if (score <= 0) return 0;
        if (score < 40) return 1;
        if (score < 90) return 2;
        return 3;
    }

    public static boolean isQualifyingDay(int completedTasks, int studyMinutes, int minStudyMinutes) {
        return completedTasks >= 1 || studyMinutes >= minStudyMinutes;
    }

    public static StreakStats calculate(List<DailyActivity> activities, LocalDate today, int minStudyMinutes) {
        Set<LocalDate> qualifyingDates = new TreeSet<>();
        for (DailyActivity activity : activities) {
            if (isQualifyingDay(activity.getCompletedTasks(), activity.getStudyMinutes(), minStudyMinutes)) {
                qualifyingDates.add(activity.getActivityDate());
            }
        }

        if (qualifyingDates.isEmpty()) {
            return new StreakStats(0, 0, 0, false);
        }

        int longest = 0;
        int running = 0;
        LocalDate prev = null;
        for (LocalDate date : qualifyingDates) {
            if (prev != null && date.equals(prev.plusDays(1))) {
                running++;
            } else {
                running = 1;
            }
            if (running > longest) {
                longest = running;
            }
            prev = date;
        }

        boolean activeToday = qualifyingDates.contains(today);
        LocalDate cursor = activeToday ? today : today.minusDays(1);
        int current = 0;
        while (qualifyingDates.contains(cursor)) {
            current++;
            cursor = cursor.minusDays(1);
        }

        return new StreakStats(current, longest, qualifyingDates.size(), activeToday);
    }
}
