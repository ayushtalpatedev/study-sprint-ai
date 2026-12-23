package com.studysprint.ai.service;

import com.studysprint.ai.ai.AiRescheduleSchema;
import com.studysprint.ai.ai.GeminiAiService;
import com.studysprint.ai.dto.ai.AiRescheduleDtos.*;
import com.studysprint.ai.entity.*;
import com.studysprint.ai.entity.enums.*;
import com.studysprint.ai.exception.BadRequestException;
import com.studysprint.ai.exception.ResourceNotFoundException;
import com.studysprint.ai.repository.*;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.util.JsonUtil;
import com.studysprint.ai.util.TimezoneUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiRescheduleService {

    private final StudyPlanRepository planRepository;
    private final StudyTaskRepository taskRepository;
    private final SprintRepository sprintRepository;
    private final PlanRevisionRepository revisionRepository;
    private final AiGenerationHistoryRepository historyRepository;
    private final AvailabilityService availabilityService;
    private final GeminiAiService geminiAiService;
    private final SprintProgressService sprintProgressService;
    private final CurrentUserService currentUserService;
    private final JsonUtil jsonUtil;

    @Transactional
    public ReschedulePreviewResponse proposeReschedule(UUID planId, RescheduleRequest request) {
        User user = currentUserService.getCurrentUser();
        StudyPlan plan = planRepository.findByIdAndUserId(planId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));

        if (plan.getStatus() != StudyPlanStatus.ACTIVE) {
            throw new BadRequestException("Only active study plans can be rescheduled.");
        }

        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        List<StudyTask> allTasks = taskRepository.findByPlanAndUserWithSprint(plan.getId(), user.getId());
        List<StudyTask> overdueTasks = taskRepository.findOverdueTasks(plan.getId(), user.getId(), today);
        int completedCount = (int) allTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();

        if (overdueTasks.isEmpty()) {
            throw new BadRequestException("You have no overdue pending tasks to reschedule!");
        }

        Map<LocalDate, Integer> existingMinutesByDate = new HashMap<>();
        for (StudyTask t : allTasks) {
            LocalDate d = t.getSprint().getSprintDate();
            if (!d.isBefore(today) && (t.getStatus() == TaskStatus.PENDING || t.getStatus() == TaskStatus.IN_PROGRESS)) {
                existingMinutesByDate.merge(d, t.getEstimatedMinutes(), Integer::sum);
            }
        }

        List<WeeklyAvailability> availability = availabilityService.getEntitiesForUser(user.getId());
        AiRescheduleSchema proposal = geminiAiService.generateReschedule(
                user, plan, today, request.allowUnavailableDays(),
                overdueTasks, existingMinutesByDate, availability,
                request.studentNote()
        );

        Map<String, StudyTask> overdueById = new HashMap<>();
        for (StudyTask t : overdueTasks) overdueById.put(t.getId().toString(), t);

        List<TaskChangeItem> beforeItems = overdueTasks.stream()
                .map(t -> new TaskChangeItem(
                        t.getId(), t.getTitle(), t.getSubjectName(),
                        t.getSprint().getSprintDate(), t.getSprint().getSprintDate(),
                        formatTime(t.getScheduledStartTime()) + "-" + formatTime(t.getScheduledEndTime()),
                        formatTime(t.getScheduledStartTime()) + "-" + formatTime(t.getScheduledEndTime()),
                        t.getEstimatedMinutes(), t.getPriority().name(), "Original schedule"
                ))
                .toList();

        List<TaskChangeItem> changeItems = new ArrayList<>();
        if (proposal.deadlineFeasible() && proposal.rescheduledTasks() != null) {
            for (AiRescheduleSchema.RescheduledTaskItem item : proposal.rescheduledTasks()) {
                StudyTask orig = overdueById.get(item.taskId());
                if (orig == null) continue;
                changeItems.add(new TaskChangeItem(
                        orig.getId(),
                        orig.getTitle(),
                        orig.getSubjectName(),
                        orig.getSprint().getSprintDate(),
                        LocalDate.parse(item.newDate()),
                        formatTime(orig.getScheduledStartTime()) + "-" + formatTime(orig.getScheduledEndTime()),
                        safeStr(item.scheduledStartTime()) + "-" + safeStr(item.scheduledEndTime()),
                        item.estimatedMinutes(),
                        item.newPriority() != null ? item.newPriority() : orig.getPriority().name(),
                        item.reason()
                ));
            }
        }

        int nextRev = revisionRepository.findMaxRevisionNumber(plan.getId()) + 1;
        PlanRevision revision = revisionRepository.save(PlanRevision.builder()
                .studyPlan(plan)
                .user(user)
                .revisionNumber(nextRev)
                .revisionType(RevisionType.AI_RESCHEDULE)
                .status(RevisionStatus.PROPOSED)
                .reason(request.studentNote())
                .explanation(proposal.explanation())
                .deadlineFeasible(proposal.deadlineFeasible())
                .alternativeSuggestions(jsonUtil.toJson(proposal.alternativeSuggestions() == null ? List.of() : proposal.alternativeSuggestions()))
                .beforeSnapshotJson(jsonUtil.toJson(beforeItems))
                .afterSnapshotJson(jsonUtil.toJson(changeItems))
                .build());

        return new ReschedulePreviewResponse(
                revision.getId(),
                plan.getId(),
                revision.getRevisionNumber(),
                revision.getStatus(),
                revision.isDeadlineFeasible(),
                revision.getExplanation(),
                proposal.alternativeSuggestions() == null ? List.of() : proposal.alternativeSuggestions(),
                changeItems,
                completedCount,
                revision.getCreatedAt()
        );
    }

    @Transactional
    public ReschedulePreviewResponse acceptReschedule(UUID planId, UUID revisionId) {
        User user = currentUserService.getCurrentUser();
        StudyPlan plan = planRepository.findByIdAndUserId(planId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        PlanRevision revision = revisionRepository.findByIdAndStudyPlanIdAndUserId(revisionId, plan.getId(), user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reschedule proposal not found."));

        if (revision.getStatus() != RevisionStatus.PROPOSED) {
            throw new BadRequestException("This reschedule proposal has already been resolved.");
        }
        if (!revision.isDeadlineFeasible()) {
            throw new BadRequestException("Cannot apply an infeasible reschedule proposal. Adjust your target deadline or daily availability first.");
        }

        TaskChangeItem[] changes = jsonUtil.fromJson(revision.getAfterSnapshotJson(), TaskChangeItem[].class);
        if (changes == null || changes.length == 0) {
            throw new BadRequestException("No task changes found in proposal.");
        }

        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        Set<UUID> touchedSprintIds = new HashSet<>();

        int maxSprintNum = sprintRepository.findByStudyPlanIdOrderBySprintNumberAsc(plan.getId()).stream()
                .mapToInt(Sprint::getSprintNumber).max().orElse(0);

        for (TaskChangeItem change : changes) {
            StudyTask task = taskRepository.findByIdAndUserIdWithContext(change.taskId(), user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + change.taskId()));
            // Safety guard: NEVER modify completed tasks
            if (task.getStatus() == TaskStatus.COMPLETED) {
                continue;
            }
            touchedSprintIds.add(task.getSprint().getId());

            Sprint targetSprint = sprintRepository.findByStudyPlanIdAndSprintDate(plan.getId(), change.afterDate())
                    .orElse(null);
            if (targetSprint == null) {
                maxSprintNum++;
                targetSprint = sprintRepository.save(Sprint.builder()
                        .studyPlan(plan)
                        .sprintNumber(maxSprintNum)
                        .sprintDate(change.afterDate())
                        .title("Rescheduled Sprint — " + change.afterDate())
                        .focusSummary("AI-balanced catch-up study session")
                        .status(change.afterDate().isEqual(today) ? SprintStatus.ACTIVE : SprintStatus.UPCOMING)
                        .build());
            }
            touchedSprintIds.add(targetSprint.getId());

            task.setSprint(targetSprint);
            task.setEstimatedMinutes(Math.max(5, Math.min(480, change.estimatedMinutes())));
            if (change.priority() != null) {
                try {
                    task.setPriority(PriorityLevel.valueOf(change.priority().toUpperCase()));
                } catch (IllegalArgumentException ignored) {}
            }
            if (change.afterTime() != null && change.afterTime().contains("-")) {
                String[] parts = change.afterTime().split("-");
                task.setScheduledStartTime(parseTimeSafe(parts[0]));
                task.setScheduledEndTime(parseTimeSafe(parts[1]));
            }
            taskRepository.save(task);
        }

        for (UUID sId : touchedSprintIds) {
            sprintRepository.findByIdAndUserIdWithTasks(sId, user.getId())
                    .ifPresent(s -> sprintProgressService.recalculate(s, today));
        }

        revision.setStatus(RevisionStatus.ACCEPTED);
        revision.setResolvedAt(Instant.now());
        revision = revisionRepository.save(revision);

        int completedCount = (int) taskRepository.findByPlanAndUserWithSprint(plan.getId(), user.getId()).stream()
                .filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();

        return new ReschedulePreviewResponse(
                revision.getId(),
                plan.getId(),
                revision.getRevisionNumber(),
                revision.getStatus(),
                revision.isDeadlineFeasible(),
                revision.getExplanation(),
                jsonUtil.toStringList(revision.getAlternativeSuggestions()),
                List.of(changes),
                completedCount,
                revision.getCreatedAt()
        );
    }

    @Transactional
    public void rejectReschedule(UUID planId, UUID revisionId) {
        UUID userId = currentUserService.getCurrentUserId();
        PlanRevision revision = revisionRepository.findByIdAndStudyPlanIdAndUserId(revisionId, planId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Reschedule proposal not found."));
        if (revision.getStatus() != RevisionStatus.PROPOSED) {
            throw new BadRequestException("This reschedule proposal has already been resolved.");
        }
        revision.setStatus(RevisionStatus.REJECTED);
        revision.setResolvedAt(Instant.now());
        revisionRepository.save(revision);
    }

    @Transactional(readOnly = true)
    public Page<AiHistoryItem> getAiHistory(Pageable pageable) {
        UUID userId = currentUserService.getCurrentUserId();
        return historyRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(h -> new AiHistoryItem(
                        h.getId(),
                        h.getStudyPlan() != null ? h.getStudyPlan().getId() : null,
                        h.getRequestType(),
                        h.getStatus(),
                        h.getAttemptCount(),
                        h.getModelName(),
                        h.getLatencyMs(),
                        h.getErrorMessage(),
                        h.getCreatedAt()
                ));
    }

    private String formatTime(LocalTime time) {
        return time == null ? "" : time.toString();
    }

    private String safeStr(String s) {
        return s == null ? "" : s.trim();
    }

    private LocalTime parseTimeSafe(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalTime.parse(value.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
