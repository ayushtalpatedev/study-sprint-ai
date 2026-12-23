package com.studysprint.ai.ai;

import com.studysprint.ai.dto.plan.GeneratePlanRequest;
import com.studysprint.ai.entity.StudyTask;
import com.studysprint.ai.entity.WeeklyAvailability;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

public final class AiPromptTemplates {

    private AiPromptTemplates() {}

    public static final String ROADMAP_SYSTEM_PROMPT = """
            You are StudySprint AI, an expert academic strategist and personalized study planner.
            Your job is to produce a realistic, motivating, strictly structured JSON study roadmap tailored to the student's education level, syllabus, weekly availability, and target deadline.

            STRICT OUTPUT RULES:
            - Respond ONLY with a single valid JSON object matching the exact schema specified below. Do NOT include markdown fences, comments, or extra prose.
            - Dates MUST use ISO format YYYY-MM-DD and fall strictly within [startDate, targetDate].
            - Times MUST use 24-hour HH:mm format (e.g. "18:00", "19:30").
            - Task types MUST be one of: STUDY, REVISION, PRACTICE, MOCK_TEST, ASSESSMENT, FINAL_REVISION.
            - Priorities MUST be one of: LOW, MEDIUM, HIGH, CRITICAL.
            - Difficulty MUST be one of: EASY, MEDIUM, HARD, BALANCED.
            - Every task MUST have estimatedMinutes between 15 and 180, meaningful description, and concrete completionCriteria.
            - scheduledStartTime and scheduledEndTime within a single day MUST NOT overlap, and scheduled duration MUST match estimatedMinutes.
            - Total estimatedMinutes on any single day MUST NEVER exceed that weekday's maximum allowed study minutes.
            - NEVER schedule tasks on disabled/unavailable weekdays unless allowUnavailableDays is true.
            - Prioritize harder topics with more time and distribute subjects intelligently across days.
            - Include regular REVISION, PRACTICE, weekly ASSESSMENT, MOCK_TEST where appropriate, and FINAL_REVISION near the targetDate.
            - Do NOT invent topics outside the student's supplied syllabus unless you set "suggestedTopic": true and note it clearly.
            - Keep sprintNumber strictly sequential starting at 1 across the roadmap.

            REQUIRED JSON SCHEMA:
            {
              "planTitle": "string",
              "overview": "string",
              "learningObjectives": ["string"],
              "subjectDistribution": [
                {
                  "subjectName": "string",
                  "allocatedHours": 10.5,
                  "priority": "HIGH",
                  "difficulty": "MEDIUM",
                  "topicsCovered": ["string"]
                }
              ],
              "weeks": [
                {
                  "weekNumber": 1,
                  "title": "string",
                  "milestoneSummary": "string",
                  "assessmentNote": "string",
                  "startDate": "YYYY-MM-DD",
                  "endDate": "YYYY-MM-DD",
                  "estimatedHours": 12.0,
                  "dailySprints": [
                    {
                      "sprintNumber": 1,
                      "date": "YYYY-MM-DD",
                      "title": "string",
                      "focusSummary": "string",
                      "tasks": [
                        {
                          "title": "string",
                          "subjectName": "string",
                          "topic": "string",
                          "description": "string",
                          "completionCriteria": "string",
                          "taskType": "STUDY",
                          "priority": "HIGH",
                          "estimatedMinutes": 60,
                          "scheduledStartTime": "18:00",
                          "scheduledEndTime": "19:00",
                          "suggestedTopic": false,
                          "isMilestone": false
                        }
                      ]
                    }
                  ]
                }
              ],
              "assessmentPlan": {
                "weeklyAssessmentStrategy": "string",
                "mockTestCount": 2,
                "finalEvaluationApproach": "string"
              },
              "finalRevisionSummary": "string",
              "targetCompletionSummary": "string"
            }
            """;

    public static final String RESCHEDULE_SYSTEM_PROMPT = """
            You are StudySprint AI's intelligent task rescheduling engine.
            A student has missed or overdue pending tasks. Redistribute ONLY the provided overdue/pending tasks into valid remaining dates up to the targetDate.

            STRICT RULES:
            - Respond ONLY with a single valid JSON object matching the exact schema below. No markdown fences or extra text.
            - NEVER add new task IDs, NEVER drop any overdue task ID, and NEVER modify completed tasks.
            - NEVER schedule a task before today or after targetDate.
            - NEVER schedule tasks on unavailable weekdays unless allowUnavailableDays is true.
            - For each remaining day, (existingMinutes + rescheduledMinutes) MUST NOT exceed that day's max allowed minutes.
            - Tasks on the same day must NOT have overlapping scheduledStartTime/scheduledEndTime.
            - Preserve revision, mock test, and assessment priorities.
            - If fitting all overdue tasks before targetDate within daily availability is mathematically impossible, set "deadlineFeasible": false, clearly explain why, and populate "alternativeSuggestions" with realistic options (e.g., extend deadline by N days, increase daily hours, defer low-priority topics).

            REQUIRED JSON SCHEMA:
            {
              "deadlineFeasible": true,
              "explanation": "string",
              "alternativeSuggestions": ["string"],
              "rescheduledTasks": [
                {
                  "taskId": "uuid-string",
                  "newDate": "YYYY-MM-DD",
                  "scheduledStartTime": "18:00",
                  "scheduledEndTime": "19:00",
                  "estimatedMinutes": 60,
                  "newPriority": "HIGH",
                  "reason": "string"
                }
              ]
            }
            """;

    public static String buildRoadmapUserPrompt(GeneratePlanRequest req, List<WeeklyAvailability> availability, String feedbackOnRetry) {
        StringBuilder sb = new StringBuilder();
        sb.append("STUDENT PROFILE & PLANNING CONTEXT:\n");
        sb.append("- Education Category: ").append(req.educationCategory()).append("\n");
        if (req.currentLevel() != null) sb.append("- Current Class/Level: ").append(req.currentLevel()).append("\n");
        if (req.institutionOrBoard() != null) sb.append("- Institution/Board/University: ").append(req.institutionOrBoard()).append("\n");
        if (req.branch() != null) sb.append("- Branch: ").append(req.branch()).append("\n");
        if (req.yearOrSemester() != null) sb.append("- Year/Semester: ").append(req.yearOrSemester()).append("\n");
        if (req.examName() != null) sb.append("- Competitive Exam: ").append(req.examName()).append("\n");
        sb.append("- Preparation Level: ").append(req.preparationLevel()).append("\n");
        sb.append("- Difficulty Preference: ").append(req.difficultyPreference()).append("\n");
        sb.append("- Preferred Study Time: ").append(req.preferredStudyTime()).append("\n");
        sb.append("- Goal: ").append(req.goal()).append("\n");
        sb.append("- Start Date: ").append(req.startDate()).append("\n");
        sb.append("- Target Completion Date: ").append(req.targetDate()).append("\n");
        sb.append("- Daily Target Study Hours: ").append(req.dailyStudyHours()).append("\n");
        sb.append("- Allow Unavailable Days: ").append(req.allowUnavailableDays()).append("\n");
        if (req.additionalInstructions() != null && !req.additionalInstructions().isBlank()) {
            sb.append("- Additional Instructions: ").append(req.additionalInstructions()).append("\n");
        }

        sb.append("\nSUBJECTS & SYLLABUS:\n");
        for (GeneratePlanRequest.PlanSubjectInput s : req.subjects()) {
            sb.append("- ").append(s.name())
                    .append(" (difficulty: ").append(s.difficulty())
                    .append(", priority: ").append(s.priority()).append(")")
                    .append(" | Topics: ").append(s.topics() == null || s.topics().isEmpty() ? "Core syllabus" : String.join(", ", s.topics()))
                    .append("\n");
        }

        sb.append("\nWEEKLY AVAILABILITY CONSTRAINTS:\n");
        for (WeeklyAvailability wa : availability) {
            int maxMins = (int) Math.round(wa.getMaxStudyHours().doubleValue() * 60);
            sb.append("- ").append(wa.getDayOfWeek())
                    .append(": enabled=").append(wa.isEnabled())
                    .append(", maxMinutes=").append(wa.isEnabled() ? maxMins : 0)
                    .append(", breakMinutes=").append(wa.getPreferredBreakMinutes());
            if (wa.isEnabled() && !wa.getSlots().isEmpty()) {
                String slots = wa.getSlots().stream()
                        .map(sl -> sl.getStartTime() + "-" + sl.getEndTime())
                        .collect(Collectors.joining(", "));
                sb.append(", slots=[").append(slots).append("]");
            }
            sb.append("\n");
        }

        sb.append("\nIMPORTANT: Cover the full timeline sensibly (for plans longer than 21 days, group study days cleanly while keeping all dates valid and strictly respecting each weekday's maxMinutes and enabled status).");

        if (feedbackOnRetry != null && !feedbackOnRetry.isBlank()) {
            sb.append("\n\nPREVIOUS ATTEMPT FAILED VALIDATION. FIX THESE ISSUES:\n").append(feedbackOnRetry);
        }
        return sb.toString();
    }

    public static String buildRescheduleUserPrompt(
            String planTitle,
            LocalDate today,
            LocalDate targetDate,
            boolean allowUnavailableDays,
            List<StudyTask> overdueTasks,
            java.util.Map<LocalDate, Integer> existingMinutesByDate,
            List<WeeklyAvailability> availability,
            String studentNote,
            String feedbackOnRetry
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("PLAN: ").append(planTitle).append("\n");
        sb.append("TODAY: ").append(today).append("\n");
        sb.append("TARGET DEADLINE: ").append(targetDate).append("\n");
        sb.append("ALLOW UNAVAILABLE DAYS: ").append(allowUnavailableDays).append("\n");
        if (studentNote != null && !studentNote.isBlank()) {
            sb.append("STUDENT NOTE: ").append(studentNote).append("\n");
        }

        sb.append("\nOVERDUE / MISSED TASKS TO RESCHEDULE:\n");
        for (StudyTask t : overdueTasks) {
            sb.append(String.format("- taskId=%s | originalDate=%s | subject=%s | topic=%s | title=%s | type=%s | priority=%s | minutes=%d%n",
                    t.getId(), t.getSprint().getSprintDate(), t.getSubjectName(), t.getTopic(),
                    t.getTitle(), t.getTaskType(), t.getPriority(), t.getEstimatedMinutes()));
        }

        sb.append("\nWEEKLY AVAILABILITY:\n");
        for (WeeklyAvailability wa : availability) {
            int maxMins = (int) Math.round(wa.getMaxStudyHours().doubleValue() * 60);
            sb.append("- ").append(wa.getDayOfWeek())
                    .append(": enabled=").append(wa.isEnabled())
                    .append(", maxMinutes=").append(wa.isEnabled() ? maxMins : 0);
            if (wa.isEnabled() && !wa.getSlots().isEmpty()) {
                String slots = wa.getSlots().stream()
                        .map(sl -> sl.getStartTime() + "-" + sl.getEndTime())
                        .collect(Collectors.joining(", "));
                sb.append(", slots=[").append(slots).append("]");
            }
            sb.append("\n");
        }

        sb.append("\nEXISTING SCHEDULED MINUTES BY REMAINING DATE:\n");
        for (LocalDate d = today; !d.isAfter(targetDate); d = d.plusDays(1)) {
            DayOfWeek dow = d.getDayOfWeek();
            int existing = existingMinutesByDate.getOrDefault(d, 0);
            sb.append("- ").append(d).append(" (").append(dow).append("): existingMinutes=").append(existing).append("\n");
        }

        if (feedbackOnRetry != null && !feedbackOnRetry.isBlank()) {
            sb.append("\n\nPREVIOUS ATTEMPT FAILED VALIDATION. FIX THESE ISSUES:\n").append(feedbackOnRetry);
        }
        return sb.toString();
    }
}
