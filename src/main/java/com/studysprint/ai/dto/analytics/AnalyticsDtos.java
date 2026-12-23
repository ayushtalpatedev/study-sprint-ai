package com.studysprint.ai.dto.analytics;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AnalyticsDtos() {

    public record OverviewResponse(
            UUID activePlanId,
            String activePlanTitle,
            double overallCompletionPercentage,
            double weeklyCompletionRate,
            int totalTasks,
            int completedTasks,
            int pendingTasks,
            int overdueTasks,
            double totalStudyHours,
            int todayCompletedTasks,
            int todayRemainingTasks,
            int todayStudyMinutes,
            int currentStreak,
            int longestStreak,
            int totalActiveDays,
            List<DeadlineItem> upcomingDeadlines
    ) {}

    public record DeadlineItem(
            UUID planId,
            String title,
            LocalDate targetDate,
            long daysRemaining,
            double completionPercentage
    ) {}

    public record ActivityCalendarResponse(
            int currentStreak,
            int longestStreak,
            int totalActiveDays,
            int totalCompletedTasks,
            double totalStudyHours,
            List<DayActivityItem> days,
            List<MonthlySummaryItem> monthlySummaries
    ) {}

    public record DayActivityItem(
            LocalDate date,
            int completedTasks,
            int studyMinutes,
            int sessionCount,
            int activityScore,
            int activityLevel
    ) {}

    public record MonthlySummaryItem(
            String month,
            int activeDays,
            int completedTasks,
            int studyMinutes
    ) {}

    public record SubjectAnalyticsItem(
            String subjectName,
            int totalTasks,
            int completedTasks,
            int pendingTasks,
            double completionPercentage,
            double estimatedHours
    ) {}

    public record WeeklyAnalyticsItem(
            String weekLabel,
            LocalDate startDate,
            LocalDate endDate,
            int totalTasks,
            int completedTasks,
            double completionPercentage,
            int studyMinutes
    ) {}

    public record StreakResponse(
            int currentStreak,
            int longestStreak,
            int totalActiveDays,
            boolean activeToday,
            int minStudyMinutesThreshold,
            long totalCompletedTasks,
            double totalStudyHours
    ) {}
}
