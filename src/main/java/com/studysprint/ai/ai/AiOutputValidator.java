package com.studysprint.ai.ai;

import com.studysprint.ai.entity.StudyTask;
import com.studysprint.ai.entity.WeeklyAvailability;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;

@Component
public class AiOutputValidator {

    public List<String> validateRoadmap(AiRoadmapSchema roadmap,
                                        LocalDate startDate,
                                        LocalDate targetDate,
                                        List<WeeklyAvailability> availability,
                                        boolean allowUnavailableDays) {
        List<String> errors = new ArrayList<>();
        if (roadmap == null) {
            errors.add("Roadmap payload is null.");
            return errors;
        }
        if (isBlank(roadmap.planTitle())) errors.add("planTitle is required.");
        if (isBlank(roadmap.overview())) errors.add("overview is required.");
        if (roadmap.weeks() == null || roadmap.weeks().isEmpty()) {
            errors.add("At least one week must be generated.");
            return errors;
        }

        Map<DayOfWeek, WeeklyAvailability> availMap = new EnumMap<>(DayOfWeek.class);
        for (WeeklyAvailability wa : availability) {
            availMap.put(wa.getDayOfWeek(), wa);
        }

        Set<LocalDate> seenDates = new HashSet<>();
        int totalTasks = 0;

        for (AiRoadmapSchema.WeekPlan week : roadmap.weeks()) {
            if (week.weekNumber() < 1) {
                errors.add("Invalid weekNumber: " + week.weekNumber());
            }
            if (week.dailySprints() == null || week.dailySprints().isEmpty()) {
                errors.add("Week " + week.weekNumber() + " contains no dailySprints.");
                continue;
            }
            for (AiRoadmapSchema.DaySprint sprint : week.dailySprints()) {
                LocalDate sprintDate;
                try {
                    sprintDate = LocalDate.parse(sprint.date());
                } catch (Exception e) {
                    errors.add("Invalid sprint date format: " + sprint.date());
                    continue;
                }
                if (sprintDate.isBefore(startDate) || sprintDate.isAfter(targetDate)) {
                    errors.add("Sprint date " + sprintDate + " is outside plan range [" + startDate + ", " + targetDate + "].");
                }
                if (!seenDates.add(sprintDate)) {
                    errors.add("Duplicate sprint date generated: " + sprintDate);
                }

                WeeklyAvailability dayAvail = availMap.get(sprintDate.getDayOfWeek());
                if (!allowUnavailableDays && dayAvail != null && !dayAvail.isEnabled()) {
                    errors.add("Tasks were scheduled on unavailable day " + sprintDate + " (" + sprintDate.getDayOfWeek() + ").");
                }

                if (sprint.tasks() == null || sprint.tasks().isEmpty()) {
                    errors.add("Sprint " + sprint.sprintNumber() + " (" + sprintDate + ") has no tasks.");
                    continue;
                }

                int dailyMinutes = 0;
                List<TimeInterval> intervals = new ArrayList<>();
                for (AiRoadmapSchema.TaskItem task : sprint.tasks()) {
                    totalTasks++;
                    if (isBlank(task.title())) errors.add("Task missing title on " + sprintDate);
                    if (isBlank(task.subjectName())) errors.add("Task missing subjectName on " + sprintDate);
                    if (isBlank(task.topic())) errors.add("Task missing topic on " + sprintDate);
                    if (task.estimatedMinutes() < 5 || task.estimatedMinutes() > 480) {
                        errors.add("Task '" + task.title() + "' has invalid estimatedMinutes=" + task.estimatedMinutes());
                    }
                    dailyMinutes += task.estimatedMinutes();

                    if (!isBlank(task.scheduledStartTime()) && !isBlank(task.scheduledEndTime())) {
                        try {
                            LocalTime start = LocalTime.parse(task.scheduledStartTime());
                            LocalTime end = LocalTime.parse(task.scheduledEndTime());
                            if (!end.isAfter(start)) {
                                errors.add("Task '" + task.title() + "' end time must be after start time on " + sprintDate);
                            } else {
                                intervals.add(new TimeInterval(start, end, task.title()));
                            }
                        } catch (DateTimeParseException e) {
                            errors.add("Task '" + task.title() + "' has invalid time format on " + sprintDate);
                        }
                    }
                }

                if (dayAvail != null && dayAvail.isEnabled()) {
                    int maxAllowed = (int) Math.round(dayAvail.getMaxStudyHours().doubleValue() * 60);
                    if (dailyMinutes > maxAllowed) {
                        errors.add(String.format(
                                "Sprint date %s exceeds max allowed duration (%d min > %d min).",
                                sprintDate, dailyMinutes, maxAllowed
                        ));
                    }
                }

                intervals.sort(Comparator.comparing(TimeInterval::start));
                for (int i = 1; i < intervals.size(); i++) {
                    if (intervals.get(i).start().isBefore(intervals.get(i - 1).end())) {
                        errors.add("Overlapping tasks on " + sprintDate + ": '"
                                + intervals.get(i - 1).label() + "' and '" + intervals.get(i).label() + "'.");
                    }
                }
            }
        }

        if (totalTasks == 0) {
            errors.add("Generated roadmap contains zero study tasks.");
        }
        return errors;
    }

    public List<String> validateReschedule(AiRescheduleSchema proposal,
                                           List<StudyTask> overdueTasks,
                                           LocalDate today,
                                           LocalDate targetDate,
                                           Map<LocalDate, Integer> existingMinutesByDate,
                                           List<WeeklyAvailability> availability,
                                           boolean allowUnavailableDays) {
        List<String> errors = new ArrayList<>();
        if (proposal == null) {
            errors.add("Reschedule payload is null.");
            return errors;
        }
        if (isBlank(proposal.explanation())) {
            errors.add("explanation is required.");
        }
        if (!proposal.deadlineFeasible()) {
            // Honest infeasible response is valid as long as explanation is provided
            return errors;
        }
        if (proposal.rescheduledTasks() == null || proposal.rescheduledTasks().isEmpty()) {
            errors.add("rescheduledTasks cannot be empty when deadlineFeasible is true.");
            return errors;
        }

        Map<String, StudyTask> overdueMap = new HashMap<>();
        for (StudyTask t : overdueTasks) {
            overdueMap.put(t.getId().toString(), t);
        }
        Map<DayOfWeek, WeeklyAvailability> availMap = new EnumMap<>(DayOfWeek.class);
        for (WeeklyAvailability wa : availability) {
            availMap.put(wa.getDayOfWeek(), wa);
        }

        Set<String> seenIds = new HashSet<>();
        Map<LocalDate, Integer> addedMinutes = new HashMap<>();
        Map<LocalDate, List<TimeInterval>> intervalsByDate = new HashMap<>();

        for (AiRescheduleSchema.RescheduledTaskItem item : proposal.rescheduledTasks()) {
            if (!overdueMap.containsKey(item.taskId())) {
                errors.add("Unknown or non-overdue taskId in proposal: " + item.taskId());
                continue;
            }
            if (!seenIds.add(item.taskId())) {
                errors.add("Duplicate taskId in reschedule proposal: " + item.taskId());
            }
            LocalDate newDate;
            try {
                newDate = LocalDate.parse(item.newDate());
            } catch (Exception e) {
                errors.add("Invalid newDate format: " + item.newDate());
                continue;
            }
            if (newDate.isBefore(today) || newDate.isAfter(targetDate)) {
                errors.add("Proposed date " + newDate + " is outside valid range [" + today + ", " + targetDate + "].");
            }
            WeeklyAvailability dayAvail = availMap.get(newDate.getDayOfWeek());
            if (!allowUnavailableDays && dayAvail != null && !dayAvail.isEnabled()) {
                errors.add("Task " + item.taskId() + " proposed on unavailable day " + newDate);
            }
            if (item.estimatedMinutes() < 5 || item.estimatedMinutes() > 480) {
                errors.add("Invalid estimatedMinutes for task " + item.taskId());
            }
            addedMinutes.merge(newDate, item.estimatedMinutes(), Integer::sum);

            if (!isBlank(item.scheduledStartTime()) && !isBlank(item.scheduledEndTime())) {
                try {
                    LocalTime start = LocalTime.parse(item.scheduledStartTime());
                    LocalTime end = LocalTime.parse(item.scheduledEndTime());
                    if (!end.isAfter(start)) {
                        errors.add("Invalid time slot for task " + item.taskId());
                    } else {
                        intervalsByDate.computeIfAbsent(newDate, k -> new ArrayList<>())
                                .add(new TimeInterval(start, end, item.taskId()));
                    }
                } catch (DateTimeParseException e) {
                    errors.add("Invalid time format for task " + item.taskId());
                }
            }
        }

        if (seenIds.size() != overdueMap.size()) {
            errors.add("Reschedule proposal must include all " + overdueMap.size() + " overdue tasks (found " + seenIds.size() + ").");
        }

        for (Map.Entry<LocalDate, Integer> entry : addedMinutes.entrySet()) {
            LocalDate d = entry.getKey();
            int total = existingMinutesByDate.getOrDefault(d, 0) + entry.getValue();
            WeeklyAvailability dayAvail = availMap.get(d.getDayOfWeek());
            if (dayAvail != null && dayAvail.isEnabled()) {
                int maxAllowed = (int) Math.round(dayAvail.getMaxStudyHours().doubleValue() * 60);
                if (total > maxAllowed) {
                    errors.add(String.format("Date %s would exceed daily limit (%d min > %d min).", d, total, maxAllowed));
                }
            }
        }

        for (Map.Entry<LocalDate, List<TimeInterval>> entry : intervalsByDate.entrySet()) {
            List<TimeInterval> list = entry.getValue();
            list.sort(Comparator.comparing(TimeInterval::start));
            for (int i = 1; i < list.size(); i++) {
                if (list.get(i).start().isBefore(list.get(i - 1).end())) {
                    errors.add("Overlapping rescheduled tasks on " + entry.getKey());
                }
            }
        }

        return errors;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record TimeInterval(LocalTime start, LocalTime end, String label) {}
}
