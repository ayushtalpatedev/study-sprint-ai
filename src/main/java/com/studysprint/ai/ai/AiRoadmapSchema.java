package com.studysprint.ai.ai;

import java.util.List;

/**
 * Structured JSON output schema expected from Google Gemini for Study Roadmap generation.
 */
public record AiRoadmapSchema(
        String planTitle,
        String overview,
        List<String> learningObjectives,
        List<SubjectAllocation> subjectDistribution,
        List<WeekPlan> weeks,
        AssessmentPlan assessmentPlan,
        String finalRevisionSummary,
        String targetCompletionSummary
) {
    public record SubjectAllocation(
            String subjectName,
            double allocatedHours,
            String priority,
            String difficulty,
            List<String> topicsCovered
    ) {}

    public record WeekPlan(
            int weekNumber,
            String title,
            String milestoneSummary,
            String assessmentNote,
            String startDate,
            String endDate,
            double estimatedHours,
            List<DaySprint> dailySprints
    ) {}

    public record DaySprint(
            int sprintNumber,
            String date,
            String title,
            String focusSummary,
            List<TaskItem> tasks
    ) {}

    public record TaskItem(
            String title,
            String subjectName,
            String topic,
            String description,
            String completionCriteria,
            String taskType,
            String priority,
            int estimatedMinutes,
            String scheduledStartTime,
            String scheduledEndTime,
            boolean suggestedTopic,
            boolean isMilestone
    ) {}

    public record AssessmentPlan(
            String weeklyAssessmentStrategy,
            int mockTestCount,
            String finalEvaluationApproach
    ) {}
}
