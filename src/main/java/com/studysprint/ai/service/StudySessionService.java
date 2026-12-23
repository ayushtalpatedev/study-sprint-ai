package com.studysprint.ai.service;

import com.studysprint.ai.dto.session.StartSessionRequest;
import com.studysprint.ai.dto.session.StudySessionResponse;
import com.studysprint.ai.entity.StudySession;
import com.studysprint.ai.entity.StudyTask;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.enums.StudySessionStatus;
import com.studysprint.ai.entity.enums.TaskStatus;
import com.studysprint.ai.exception.BadRequestException;
import com.studysprint.ai.exception.ResourceNotFoundException;
import com.studysprint.ai.repository.StudySessionRepository;
import com.studysprint.ai.repository.StudyTaskRepository;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.util.TimezoneUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StudySessionService {

    private final StudySessionRepository sessionRepository;
    private final StudyTaskRepository taskRepository;
    private final DailyActivityService dailyActivityService;
    private final CurrentUserService currentUserService;

    @Transactional
    public StudySessionResponse startSession(StartSessionRequest request) {
        User user = currentUserService.getCurrentUser();
        StudyTask task = taskRepository.findByIdAndUserIdWithContext(request.taskId(), user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));

        // Auto-pause any other currently active session for this user
        List<StudySession> active = sessionRepository.findByUserIdAndStatusIn(user.getId(), List.of(StudySessionStatus.ACTIVE));
        Instant now = Instant.now();
        for (StudySession s : active) {
            accumulateElapsed(s, now);
            s.setStatus(StudySessionStatus.PAUSED);
            s.setPausedAt(now);
            sessionRepository.save(s);
        }

        if (task.getStatus() == TaskStatus.PENDING) {
            task.setStatus(TaskStatus.IN_PROGRESS);
            taskRepository.save(task);
        }

        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        StudySession session = StudySession.builder()
                .user(user)
                .task(task)
                .status(StudySessionStatus.ACTIVE)
                .startedAt(now)
                .lastResumedAt(now)
                .durationSeconds(0)
                .activityDate(today)
                .build();
        session = sessionRepository.save(session);
        return toResponse(session);
    }

    @Transactional
    public StudySessionResponse pauseSession(UUID sessionId) {
        User user = currentUserService.getCurrentUser();
        StudySession session = sessionRepository.findByIdAndUserIdWithTask(sessionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Study session not found."));

        if (session.getStatus() != StudySessionStatus.ACTIVE) {
            throw new BadRequestException("Only active study sessions can be paused.");
        }
        Instant now = Instant.now();
        accumulateElapsed(session, now);
        session.setStatus(StudySessionStatus.PAUSED);
        session.setPausedAt(now);
        return toResponse(sessionRepository.save(session));
    }

    @Transactional
    public StudySessionResponse resumeSession(UUID sessionId) {
        User user = currentUserService.getCurrentUser();
        StudySession session = sessionRepository.findByIdAndUserIdWithTask(sessionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Study session not found."));

        if (session.getStatus() != StudySessionStatus.PAUSED) {
            throw new BadRequestException("Only paused study sessions can be resumed.");
        }
        Instant now = Instant.now();
        session.setStatus(StudySessionStatus.ACTIVE);
        session.setLastResumedAt(now);
        session.setPausedAt(null);
        return toResponse(sessionRepository.save(session));
    }

    @Transactional
    public StudySessionResponse completeSession(UUID sessionId) {
        User user = currentUserService.getCurrentUser();
        StudySession session = sessionRepository.findByIdAndUserIdWithTask(sessionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Study session not found."));

        if (session.getStatus() == StudySessionStatus.COMPLETED) {
            return toResponse(session);
        }
        Instant now = Instant.now();
        if (session.getStatus() == StudySessionStatus.ACTIVE) {
            accumulateElapsed(session, now);
        }
        session.setStatus(StudySessionStatus.COMPLETED);
        session.setEndedAt(now);
        session = sessionRepository.save(session);

        int minutes = Math.max(1, (int) Math.round(session.getDurationSeconds() / 60.0));
        dailyActivityService.recordSessionCompleted(user, session.getActivityDate(), minutes);
        return toResponse(session);
    }

    private void accumulateElapsed(StudySession session, Instant now) {
        Instant from = session.getLastResumedAt() != null ? session.getLastResumedAt() : session.getStartedAt();
        long deltaSeconds = Math.max(0, Duration.between(from, now).getSeconds());
        session.setDurationSeconds(session.getDurationSeconds() + (int) deltaSeconds);
        session.setLastResumedAt(now);
    }

    private StudySessionResponse toResponse(StudySession s) {
        return new StudySessionResponse(
                s.getId(),
                s.getTask().getId(),
                s.getTask().getTitle(),
                s.getStatus(),
                s.getStartedAt(),
                s.getLastResumedAt(),
                s.getPausedAt(),
                s.getEndedAt(),
                s.getDurationSeconds(),
                s.getActivityDate()
        );
    }
}
