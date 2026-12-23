package com.studysprint.ai.ai;

import com.studysprint.ai.entity.Sprint;
import com.studysprint.ai.entity.StudyTask;
import com.studysprint.ai.entity.WeeklyAvailability;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AiOutputValidatorTest {

    private final AiOutputValidator validator = new AiOutputValidator();

    private List<WeeklyAvailability> weekdayAvailability(double hours, boolean sundayEnabled) {
        return List.of(
                WeeklyAvailability.builder().dayOfWeek(DayOfWeek.MONDAY).enabled(true).maxStudyHours(BigDecimal.valueOf(hours)).build(),
                WeeklyAvailability.builder().dayOfWeek(DayOfWeek.TUESDAY).enabled(true).maxStudyHours(BigDecimal.valueOf(hours)).build(),
                WeeklyAvailability.builder().dayOfWeek(DayOfWeek.WEDNESDAY).enabled(true).maxStudyHours(BigDecimal.valueOf(hours)).build(),
                WeeklyAvailability.builder().dayOfWeek(DayOfWeek.THURSDAY).enabled(true).maxStudyHours(BigDecimal.valueOf(hours)).build(),
                WeeklyAvailability.builder().dayOfWeek(DayOfWeek.FRIDAY).enabled(true).maxStudyHours(BigDecimal.valueOf(hours)).build(),
                WeeklyAvailability.builder().dayOfWeek(DayOfWeek.SATURDAY).enabled(true).maxStudyHours(BigDecimal.valueOf(hours)).build(),
                WeeklyAvailability.builder().dayOfWeek(DayOfWeek.SUNDAY).enabled(sundayEnabled).maxStudyHours(BigDecimal.valueOf(sundayEnabled ? hours : 0)).build()
        );
    }

    @Test
    void validRoadmapPassesValidation() {
        LocalDate start = LocalDate.of(2026, 1, 5); // Monday
        LocalDate end = LocalDate.of(2026, 1, 11);

        AiRoadmapSchema roadmap = new AiRoadmapSchema(
                "DSA Sprint",
                "Structured 1-week plan",
                List.of("Master arrays and hashing"),
                List.of(new AiRoadmapSchema.SubjectAllocation("DSA", 4.0, "HIGH", "MEDIUM", List.of("Arrays"))),
                List.of(new AiRoadmapSchema.WeekPlan(
                        1, "Week 1", "Arrays complete", "Quiz on Saturday",
                        "2026-01-05", "2026-01-11", 2.0,
                        List.of(new AiRoadmapSchema.DaySprint(
                                1, "2026-01-05", "Day 1 Arrays", "Core patterns",
                                List.of(
                                        new AiRoadmapSchema.TaskItem("Two Pointers", "DSA", "Arrays", "Learn", "Solve 3 problems",
                                                "STUDY", "HIGH", 60, "18:00", "19:00", false, false),
                                        new AiRoadmapSchema.TaskItem("Sliding Window", "DSA", "Arrays", "Practice", "Solve 2 problems",
                                                "PRACTICE", "MEDIUM", 60, "19:15", "20:15", false, false)
                                )
                        ))
                )),
                new AiRoadmapSchema.AssessmentPlan("Weekly quiz", 1, "Timed review"),
                "Revise all patterns",
                "Ready for interviews"
        );

        List<String> errors = validator.validateRoadmap(roadmap, start, end, weekdayAvailability(3.0, false), false);
        assertThat(errors).isEmpty();
    }

    @Test
    void overloadedScheduleAndUnavailableDayAreRejected() {
        LocalDate start = LocalDate.of(2026, 1, 4); // Sunday (disabled)
        LocalDate end = LocalDate.of(2026, 1, 10);

        AiRoadmapSchema roadmap = new AiRoadmapSchema(
                "Overloaded Plan", "Too dense", List.of("Obj"), List.of(),
                List.of(new AiRoadmapSchema.WeekPlan(
                        1, "W1", "M1", "A1", "2026-01-04", "2026-01-10", 5.0,
                        List.of(new AiRoadmapSchema.DaySprint(
                                1, "2026-01-04", "Sunday Sprint", "Oops",
                                List.of(
                                        new AiRoadmapSchema.TaskItem("Task 1", "Math", "Calc", "D", "C", "STUDY", "HIGH", 150, "10:00", "12:30", false, false),
                                        new AiRoadmapSchema.TaskItem("Task 2", "Math", "Alg", "D", "C", "STUDY", "HIGH", 120, "12:00", "14:00", false, false)
                                )
                        ))
                )),
                null, "Rev", "Done"
        );

        List<String> errors = validator.validateRoadmap(roadmap, start, end, weekdayAvailability(2.0, false), false);
        assertThat(errors).anyMatch(e -> e.contains("unavailable day"));
        assertThat(errors).anyMatch(e -> e.contains("Overlapping tasks"));
    }

    @Test
    void rescheduleRejectsUnknownTaskAndOverload() {
        UUID realId = UUID.randomUUID();
        UUID fakeId = UUID.randomUUID();
        LocalDate today = LocalDate.of(2026, 1, 5); // Monday
        StudyTask task = StudyTask.builder()
                .id(realId)
                .title("Graphs BFS")
                .estimatedMinutes(90)
                .sprint(Sprint.builder().sprintDate(today.minusDays(2)).build())
                .build();

        AiRescheduleSchema badProposal = new AiRescheduleSchema(
                true, "Moving tasks", List.of(),
                List.of(new AiRescheduleSchema.RescheduledTaskItem(
                        fakeId.toString(), "2026-01-05", "18:00", "19:30", 90, "HIGH", "Catch up"
                ))
        );

        List<String> errors = validator.validateReschedule(
                badProposal, List.of(task), today, today.plusDays(5),
                Map.of(today, 60), weekdayAvailability(2.0, false), false
        );
        assertThat(errors).anyMatch(e -> e.contains("Unknown or non-overdue taskId"));
        assertThat(errors).anyMatch(e -> e.contains("must include all 1 overdue tasks"));
    }

    @Test
    void infeasibleRescheduleWithExplanationIsAccepted() {
        AiRescheduleSchema honest = new AiRescheduleSchema(
                false,
                "Deadline is tomorrow and 10 hours remain while only 2 hours are available.",
                List.of("Extend deadline by 4 days", "Increase daily hours to 5h"),
                List.of()
        );
        List<String> errors = validator.validateReschedule(
                honest, List.of(), LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 6),
                Map.of(), weekdayAvailability(2.0, false), false
        );
        assertThat(errors).isEmpty();
    }
}
