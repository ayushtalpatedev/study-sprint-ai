package com.studysprint.ai.service;

import com.studysprint.ai.ai.AiRoadmapSchema;
import com.studysprint.ai.ai.GeminiAiService;
import com.studysprint.ai.dto.plan.GeneratePlanRequest;
import com.studysprint.ai.dto.plan.StudyPlanResponse;
import com.studysprint.ai.dto.plan.UpdatePlanRequest;
import com.studysprint.ai.entity.*;
import com.studysprint.ai.entity.enums.*;
import com.studysprint.ai.exception.BadRequestException;
import com.studysprint.ai.exception.ConflictException;
import com.studysprint.ai.exception.ResourceNotFoundException;
import com.studysprint.ai.repository.*;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.util.JsonUtil;
import com.studysprint.ai.util.TimezoneUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class StudyPlanService {

    private final StudyPlanRepository planRepository;
    private final PlanSubjectRepository planSubjectRepository;
    private final PlanWeekRepository planWeekRepository;
    private final SprintRepository sprintRepository;
    private final StudyTaskRepository taskRepository;
    private final SubjectRepository subjectRepository;
    private final AvailabilityService availabilityService;
    private final GeminiAiService geminiAiService;
    private final CurrentUserService currentUserService;
    private final JsonUtil jsonUtil;

    @Transactional
    public StudyPlanResponse generatePlan(GeneratePlanRequest request) {
        User user = currentUserService.getCurrentUser();
        validatePlanDates(request.startDate(), request.targetDate());

        List<WeeklyAvailability> availability = availabilityService.getEntitiesForUser(user.getId());
        long enabledDays = availability.stream().filter(WeeklyAvailability::isEnabled).count();
        if (!request.allowUnavailableDays() && enabledDays == 0) {
            throw new BadRequestException("No study days are enabled in your weekly availability. Enable at least one day first.");
        }

        AiRoadmapSchema roadmap = geminiAiService.generateRoadmap(
                user, request, availability, AiRequestType.PLAN_GENERATION, null
        );

        StudyPlan plan = persistDraftPlan(user, request, roadmap);
        return toResponse(plan, roadmap, true);
    }

    @Transactional
    public StudyPlanResponse regeneratePlan(UUID planId, GeneratePlanRequest request) {
        User user = currentUserService.getCurrentUser();
        StudyPlan existing = planRepository.findByIdAndUserId(planId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        if (existing.getStatus() == StudyPlanStatus.ACTIVE) {
            throw new ConflictException("Active plans cannot be overwritten directly. Archive it or use AI Reschedule.");
        }
        validatePlanDates(request.startDate(), request.targetDate());
        List<WeeklyAvailability> availability = availabilityService.getEntitiesForUser(user.getId());

        AiRoadmapSchema roadmap = geminiAiService.generateRoadmap(
                user, request, availability, AiRequestType.PLAN_REGENERATION, existing
        );

        applyRoadmapMetadata(existing, request, roadmap);
        existing = planRepository.save(existing);
        return toResponse(existing, roadmap, true);
    }

    @Transactional(readOnly = true)
    public List<StudyPlanResponse> listPlans() {
        UUID userId = currentUserService.getCurrentUserId();
        return planRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(p -> toResponse(p, null, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public StudyPlanResponse getPlan(UUID planId) {
        UUID userId = currentUserService.getCurrentUserId();
        StudyPlan plan = planRepository.findByIdAndUserId(planId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        AiRoadmapSchema preview = null;
        if (plan.getStatus() == StudyPlanStatus.DRAFT && plan.getRoadmapPayloadJson() != null) {
            preview = jsonUtil.fromJson(plan.getRoadmapPayloadJson(), AiRoadmapSchema.class);
        }
        return toResponse(plan, preview, plan.getStatus() == StudyPlanStatus.DRAFT);
    }

    @Transactional
    public StudyPlanResponse updatePlan(UUID planId, UpdatePlanRequest request) {
        UUID userId = currentUserService.getCurrentUserId();
        StudyPlan plan = planRepository.findByIdAndUserId(planId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        plan.setTitle(request.title().trim());
        plan.setGoal(request.goal().trim());
        if (request.targetDate() != null) {
            if (request.targetDate().isBefore(plan.getStartDate())) {
                throw new BadRequestException("Target date cannot be before start date.");
            }
            plan.setTargetDate(request.targetDate());
        }
        plan = planRepository.save(plan);
        return toResponse(plan, null, false);
    }

    @Transactional
    public StudyPlanResponse activatePlan(UUID planId) {
        User user = currentUserService.getCurrentUser();
        StudyPlan plan = planRepository.findByIdAndUserId(planId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));

        if (plan.getStatus() == StudyPlanStatus.ACTIVE) {
            throw new ConflictException("This study plan is already active.");
        }
        if (plan.getStatus() == StudyPlanStatus.ARCHIVED) {
            throw new BadRequestException("Archived plans cannot be reactivated.");
        }
        if (plan.getRoadmapPayloadJson() == null || plan.getRoadmapPayloadJson().isBlank()) {
            throw new BadRequestException("No generated roadmap payload found for this plan.");
        }

        AiRoadmapSchema roadmap = jsonUtil.fromJson(plan.getRoadmapPayloadJson(), AiRoadmapSchema.class);
        if (roadmap == null || roadmap.weeks() == null || roadmap.weeks().isEmpty()) {
            throw new BadRequestException("Roadmap payload is invalid.");
        }

        // Prevent duplicate sprint/task creation on re-activation attempts
        if (!sprintRepository.findByStudyPlanIdOrderBySprintNumberAsc(plan.getId()).isEmpty()) {
            throw new ConflictException("Sprints already exist for this study plan.");
        }

        Map<String, Subject> subjectLookup = new HashMap<>();
        for (Subject s : subjectRepository.findByUserIdAndArchivedFalseOrderByNameAsc(user.getId())) {
            subjectLookup.put(s.getName().toLowerCase(), s);
        }

        // Persist plan_subjects idempotently
        List<PlanSubject> existingSubjects = planSubjectRepository.findByStudyPlanId(plan.getId());
        if (existingSubjects.isEmpty() && roadmap.subjectDistribution() != null) {
            for (AiRoadmapSchema.SubjectAllocation alloc : roadmap.subjectDistribution()) {
                Subject linked = subjectLookup.get(alloc.subjectName().toLowerCase());
                planSubjectRepository.save(PlanSubject.builder()
                        .studyPlan(plan)
                        .subject(linked)
                        .subjectName(alloc.subjectName())
                        .allocatedHours(BigDecimal.valueOf(Math.max(0, alloc.allocatedHours())).setScale(2, RoundingMode.HALF_UP))
                        .priority(parseEnum(PriorityLevel.class, alloc.priority(), PriorityLevel.MEDIUM))
                        .difficulty(parseEnum(DifficultyLevel.class, alloc.difficulty(), DifficultyLevel.MEDIUM))
                        .topicsJson(jsonUtil.toJson(alloc.topicsCovered() == null ? List.of() : alloc.topicsCovered()))
                        .build());
            }
        }

        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        int sprintCounter = 1;
        int totalMinutesAll = 0;

        for (AiRoadmapSchema.WeekPlan weekDto : roadmap.weeks()) {
            LocalDate weekStart = parseDateSafe(weekDto.startDate(), plan.getStartDate());
            LocalDate weekEnd = parseDateSafe(weekDto.endDate(), plan.getTargetDate());
            if (weekEnd.isBefore(weekStart)) weekEnd = weekStart;

            PlanWeek week = planWeekRepository.save(PlanWeek.builder()
                    .studyPlan(plan)
                    .weekNumber(weekDto.weekNumber())
                    .title(safeTruncate(weekDto.title(), 180))
                    .milestoneSummary(weekDto.milestoneSummary())
                    .assessmentNote(weekDto.assessmentNote())
                    .startDate(weekStart)
                    .endDate(weekEnd)
                    .estimatedHours(BigDecimal.valueOf(Math.max(0, weekDto.estimatedHours())).setScale(2, RoundingMode.HALF_UP))
                    .build());

            if (weekDto.dailySprints() == null) continue;
            for (AiRoadmapSchema.DaySprint sprintDto : weekDto.dailySprints()) {
                LocalDate sprintDate = LocalDate.parse(sprintDto.date());
                List<AiRoadmapSchema.TaskItem> taskDtos = sprintDto.tasks() == null ? List.of() : sprintDto.tasks();
                int sprintMinutes = taskDtos.stream().mapToInt(AiRoadmapSchema.TaskItem::estimatedMinutes).sum();
                totalMinutesAll += sprintMinutes;

                SprintStatus sprintStatus = sprintDate.isEqual(today) ? SprintStatus.ACTIVE
                        : (sprintDate.isBefore(today) ? SprintStatus.MISSED : SprintStatus.UPCOMING);

                Sprint sprint = sprintRepository.save(Sprint.builder()
                        .studyPlan(plan)
                        .planWeek(week)
                        .sprintNumber(sprintCounter++)
                        .sprintDate(sprintDate)
                        .title(safeTruncate(sprintDto.title(), 180))
                        .focusSummary(sprintDto.focusSummary())
                        .estimatedHours(BigDecimal.valueOf(sprintMinutes / 60.0).setScale(2, RoundingMode.HALF_UP))
                        .completedTaskCount(0)
                        .pendingTaskCount(taskDtos.size())
                        .completionPercentage(BigDecimal.ZERO)
                        .status(sprintStatus)
                        .build());

                int taskIdx = 1;
                for (AiRoadmapSchema.TaskItem taskDto : taskDtos) {
                    Subject linked = subjectLookup.get(taskDto.subjectName().toLowerCase());
                    String sourceKey = String.format("w%d-s%d-t%d", weekDto.weekNumber(), sprint.getSprintNumber(), taskIdx++);
                    StudyTask task = StudyTask.builder()
                            .user(user)
                            .studyPlan(plan)
                            .sprint(sprint)
                            .subject(linked)
                            .subjectName(safeTruncate(taskDto.subjectName(), 120))
                            .topic(safeTruncate(taskDto.topic(), 180))
                            .title(safeTruncate(taskDto.title(), 220))
                            .description(taskDto.description())
                            .completionCriteria(taskDto.completionCriteria())
                            .taskType(parseEnum(TaskType.class, taskDto.taskType(), TaskType.STUDY))
                            .priority(parseEnum(PriorityLevel.class, taskDto.priority(), PriorityLevel.MEDIUM))
                            .estimatedMinutes(Math.max(5, Math.min(480, taskDto.estimatedMinutes())))
                            .scheduledStartTime(parseTimeSafe(taskDto.scheduledStartTime()))
                            .scheduledEndTime(parseTimeSafe(taskDto.scheduledEndTime()))
                            .status(TaskStatus.PENDING)
                            .suggestedTopic(taskDto.suggestedTopic())
                            .milestone(taskDto.isMilestone())
                            .sourceKey(sourceKey)
                            .build();
                    taskRepository.save(task);
                }
            }
        }

        plan.setTotalEstimatedHours(BigDecimal.valueOf(totalMinutesAll / 60.0).setScale(2, RoundingMode.HALF_UP));
        plan.setStatus(StudyPlanStatus.ACTIVE);
        plan.setActivatedAt(Instant.now());
        plan = planRepository.save(plan);

        log.info("Activated study plan id={} for user id={} with {} sprints", plan.getId(), user.getId(), sprintCounter - 1);
        return toResponse(plan, null, false);
    }

    @Transactional
    public StudyPlanResponse archivePlan(UUID planId) {
        UUID userId = currentUserService.getCurrentUserId();
        StudyPlan plan = planRepository.findByIdAndUserId(planId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        plan.setStatus(StudyPlanStatus.ARCHIVED);
        plan.setArchivedAt(Instant.now());
        plan = planRepository.save(plan);
        return toResponse(plan, null, false);
    }

    private StudyPlan persistDraftPlan(User user, GeneratePlanRequest request, AiRoadmapSchema roadmap) {
        StudyPlan plan = StudyPlan.builder()
                .user(user)
                .status(StudyPlanStatus.DRAFT)
                .build();
        applyRoadmapMetadata(plan, request, roadmap);
        return planRepository.save(plan);
    }

    private void applyRoadmapMetadata(StudyPlan plan, GeneratePlanRequest request, AiRoadmapSchema roadmap) {
        long days = Math.max(1, ChronoUnit.DAYS.between(request.startDate(), request.targetDate()) + 1);
        int weeksCount = roadmap.weeks() != null && !roadmap.weeks().isEmpty()
                ? roadmap.weeks().size()
                : (int) Math.ceil(days / 7.0);

        int totalMinutes = 0;
        if (roadmap.weeks() != null) {
            for (AiRoadmapSchema.WeekPlan w : roadmap.weeks()) {
                if (w.dailySprints() != null) {
                    for (AiRoadmapSchema.DaySprint s : w.dailySprints()) {
                        if (s.tasks() != null) {
                            totalMinutes += s.tasks().stream().mapToInt(AiRoadmapSchema.TaskItem::estimatedMinutes).sum();
                        }
                    }
                }
            }
        }

        plan.setTitle(safeTruncate(roadmap.planTitle(), 180));
        plan.setGoal(request.goal().trim());
        plan.setEducationCategory(request.educationCategory());
        plan.setStartDate(request.startDate());
        plan.setTargetDate(request.targetDate());
        plan.setTotalWeeks(Math.max(1, weeksCount));
        plan.setTotalEstimatedHours(BigDecimal.valueOf(totalMinutes / 60.0).setScale(2, RoundingMode.HALF_UP));
        plan.setOverviewText(roadmap.overview());
        plan.setObjectivesJson(jsonUtil.toJson(roadmap.learningObjectives() == null ? List.of() : roadmap.learningObjectives()));
        plan.setSubjectSummaryJson(jsonUtil.toJson(roadmap.subjectDistribution() == null ? List.of() : roadmap.subjectDistribution()));
        plan.setAssessmentSummaryJson(jsonUtil.toJson(roadmap.assessmentPlan() == null ? Map.of() : roadmap.assessmentPlan()));
        plan.setFinalRevisionSummary(roadmap.finalRevisionSummary());
        plan.setRoadmapPayloadJson(jsonUtil.toJson(roadmap));
    }

    private StudyPlanResponse toResponse(StudyPlan plan, AiRoadmapSchema preview, boolean includePreview) {
        List<StudyTask> tasks = plan.getId() != null ? taskRepository.findByPlanAndUserWithSprint(plan.getId(), plan.getUser().getId()) : List.of();
        int totalTasks = tasks.size();
        int completedTasks = (int) tasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        double pct = totalTasks == 0 ? 0.0 : (completedTasks * 100.0) / totalTasks;

        List<StudyPlanResponse.SubjectSummaryDto> subjectDtos = new ArrayList<>();
        if (plan.getSubjectSummaryJson() != null) {
            try {
                AiRoadmapSchema.SubjectAllocation[] allocs = jsonUtil.fromJson(plan.getSubjectSummaryJson(), AiRoadmapSchema.SubjectAllocation[].class);
                if (allocs != null) {
                    for (AiRoadmapSchema.SubjectAllocation a : allocs) {
                        subjectDtos.add(new StudyPlanResponse.SubjectSummaryDto(
                                a.subjectName(),
                                BigDecimal.valueOf(a.allocatedHours()).setScale(2, RoundingMode.HALF_UP),
                                a.priority(),
                                a.difficulty(),
                                a.topicsCovered() == null ? List.of() : a.topicsCovered()
                        ));
                    }
                }
            } catch (Exception ignored) {
            }
        }

        return new StudyPlanResponse(
                plan.getId(),
                plan.getTitle(),
                plan.getGoal(),
                plan.getEducationCategory(),
                plan.getStartDate(),
                plan.getTargetDate(),
                plan.getTotalWeeks(),
                plan.getTotalEstimatedHours(),
                plan.getStatus(),
                plan.getOverviewText(),
                jsonUtil.toStringList(plan.getObjectivesJson()),
                subjectDtos,
                plan.getFinalRevisionSummary(),
                plan.getAssessmentSummaryJson(),
                includePreview ? preview : null,
                totalTasks,
                completedTasks,
                Math.round(pct * 100.0) / 100.0,
                plan.getActivatedAt(),
                plan.getCreatedAt(),
                plan.getUpdatedAt()
        );
    }

    private void validatePlanDates(LocalDate start, LocalDate target) {
        if (target.isBefore(start)) {
            throw new BadRequestException("Target completion date must be on or after start date.");
        }
        long days = ChronoUnit.DAYS.between(start, target);
        if (days > 366) {
            throw new BadRequestException("Study plan duration cannot exceed 12 months. Split longer exams into phases.");
        }
    }

    private LocalDate parseDateSafe(String value, LocalDate fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private LocalTime parseTimeSafe(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalTime.parse(value.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private String safeTruncate(String value, int maxLen) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }
}
