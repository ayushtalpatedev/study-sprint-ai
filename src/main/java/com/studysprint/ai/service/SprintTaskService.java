package com.studysprint.ai.service;

import com.studysprint.ai.dto.sprint.SprintResponse;
import com.studysprint.ai.dto.task.UpdateTaskRequest;
import com.studysprint.ai.dto.task.UpdateTaskStatusRequest;
import com.studysprint.ai.entity.*;
import com.studysprint.ai.entity.enums.StudyPlanStatus;
import com.studysprint.ai.entity.enums.TaskStatus;
import com.studysprint.ai.exception.BadRequestException;
import com.studysprint.ai.exception.ResourceNotFoundException;
import com.studysprint.ai.repository.*;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.util.TimezoneUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SprintTaskService {

    private final StudyPlanRepository planRepository;
    private final SprintRepository sprintRepository;
    private final StudyTaskRepository taskRepository;
    private final TaskCompletionRepository completionRepository;
    private final DailyActivityService dailyActivityService;
    private final SprintProgressService sprintProgressService;
    private final CurrentUserService currentUserService;

    @Transactional(readOnly = true)
    public List<SprintResponse> getPlanSprints(UUID planId) {
        UUID userId = currentUserService.getCurrentUserId();
        planRepository.findByIdAndUserId(planId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Study plan not found."));
        return sprintRepository.findByStudyPlanIdWithTasks(planId).stream()
                .map(this::toSprintResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SprintResponse getSprint(UUID sprintId) {
        UUID userId = currentUserService.getCurrentUserId();
        Sprint sprint = sprintRepository.findByIdAndUserIdWithTasks(sprintId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found."));
        return toSprintResponse(sprint);
    }

    @Transactional(readOnly = true)
    public List<SprintResponse.TaskResponse> getTodayTasks() {
        User user = currentUserService.getCurrentUser();
        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        return taskRepository.findTodayTasks(user.getId(), today).stream()
                .map(this::toTaskResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SprintResponse.TaskResponse getTask(UUID taskId) {
        UUID userId = currentUserService.getCurrentUserId();
        StudyTask task = taskRepository.findByIdAndUserIdWithContext(taskId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        return toTaskResponse(task);
    }

    @Transactional
    public SprintResponse.TaskResponse updateTaskStatus(UUID taskId, UpdateTaskStatusRequest request) {
        User user = currentUserService.getCurrentUser();
        StudyTask task = taskRepository.findByIdAndUserIdWithContext(taskId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));

        TaskStatus previousStatus = task.getStatus();
        TaskStatus nextStatus = request.status();
        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());

        if (previousStatus != nextStatus) {
            task.setStatus(nextStatus);
            if (nextStatus == TaskStatus.COMPLETED) {
                task.setCompletedAt(Instant.now());
                int minutes = request.actualMinutes() != null ? request.actualMinutes() : task.getEstimatedMinutes();
                completionRepository.save(TaskCompletion.builder()
                        .user(user)
                        .task(task)
                        .actualMinutes(minutes)
                        .completionNote(request.completionNote())
                        .activityDate(today)
                        .completedAt(Instant.now())
                        .build());
                dailyActivityService.recordTaskCompleted(user, today, request.actualMinutes() != null ? request.actualMinutes() : 0);
            } else if (previousStatus == TaskStatus.COMPLETED) {
                LocalDate prevDate = task.getCompletedAt() != null
                        ? TimezoneUtil.dateFor(task.getCompletedAt(), user.getTimezone())
                        : today;
                task.setCompletedAt(null);
                dailyActivityService.recordTaskUncompleted(user, prevDate);
            }
            task = taskRepository.save(task);
        }

        // Recalculate sprint progress and check if entire plan is completed
        Sprint sprint = sprintRepository.findByIdAndUserIdWithTasks(task.getSprint().getId(), user.getId())
                .orElse(task.getSprint());
        sprintProgressService.recalculate(sprint, today);

        StudyPlan plan = task.getStudyPlan();
        if (plan.getStatus() == StudyPlanStatus.ACTIVE) {
            List<StudyTask> allTasks = taskRepository.findByPlanAndUserWithSprint(plan.getId(), user.getId());
            boolean allDone = !allTasks.isEmpty() && allTasks.stream().allMatch(t -> t.getStatus() == TaskStatus.COMPLETED);
            if (allDone) {
                plan.setStatus(StudyPlanStatus.COMPLETED);
                planRepository.save(plan);
            }
        }

        return toTaskResponse(task);
    }

    @Transactional
    public SprintResponse.TaskResponse updateTask(UUID taskId, UpdateTaskRequest request) {
        User user = currentUserService.getCurrentUser();
        StudyTask task = taskRepository.findByIdAndUserIdWithContext(taskId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));

        if (task.getStatus() == TaskStatus.COMPLETED) {
            throw new BadRequestException("Completed tasks cannot be modified.");
        }
        if (request.scheduledStartTime() != null && request.scheduledEndTime() != null
                && !request.scheduledEndTime().isAfter(request.scheduledStartTime())) {
            throw new BadRequestException("Scheduled end time must be after start time.");
        }

        task.setTitle(request.title().trim());
        task.setDescription(request.description());
        task.setCompletionCriteria(request.completionCriteria());
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        task.setEstimatedMinutes(request.estimatedMinutes());
        task.setScheduledStartTime(request.scheduledStartTime());
        task.setScheduledEndTime(request.scheduledEndTime());
        task = taskRepository.save(task);

        Sprint sprint = sprintRepository.findByIdAndUserIdWithTasks(task.getSprint().getId(), user.getId())
                .orElse(task.getSprint());
        sprintProgressService.recalculate(sprint, TimezoneUtil.todayFor(user.getTimezone()));

        return toTaskResponse(task);
    }

    public SprintResponse toSprintResponse(Sprint sprint) {
        List<SprintResponse.TaskResponse> taskDtos = sprint.getTasks().stream()
                .map(this::toTaskResponse)
                .toList();
        return new SprintResponse(
                sprint.getId(),
                sprint.getStudyPlan().getId(),
                sprint.getSprintNumber(),
                sprint.getSprintDate(),
                sprint.getTitle(),
                sprint.getFocusSummary(),
                sprint.getEstimatedHours(),
                sprint.getCompletedTaskCount(),
                sprint.getPendingTaskCount(),
                sprint.getCompletionPercentage(),
                sprint.getStatus(),
                taskDtos
        );
    }

    public SprintResponse.TaskResponse toTaskResponse(StudyTask t) {
        return new SprintResponse.TaskResponse(
                t.getId(),
                t.getStudyPlan().getId(),
                t.getSprint().getId(),
                t.getSprint().getSprintDate(),
                t.getSprint().getSprintNumber(),
                t.getSubjectName(),
                t.getTopic(),
                t.getTitle(),
                t.getDescription(),
                t.getCompletionCriteria(),
                t.getTaskType(),
                t.getPriority(),
                t.getEstimatedMinutes(),
                t.getScheduledStartTime(),
                t.getScheduledEndTime(),
                t.getStatus(),
                t.isSuggestedTopic(),
                t.isMilestone(),
                t.getCompletedAt()
        );
    }
}
