package com.studysprint.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.studysprint.ai.dto.ai.AiRescheduleDtos.TaskChangeItem;
import com.studysprint.ai.entity.*;
import com.studysprint.ai.entity.enums.*;
import com.studysprint.ai.repository.*;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.util.JsonUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiRescheduleServiceTest {

    @Mock private StudyPlanRepository planRepository;
    @Mock private StudyTaskRepository taskRepository;
    @Mock private SprintRepository sprintRepository;
    @Mock private PlanRevisionRepository revisionRepository;
    @Mock private AiGenerationHistoryRepository historyRepository;
    @Mock private AvailabilityService availabilityService;
    @Mock private com.studysprint.ai.ai.GeminiAiService geminiAiService;
    @Mock private SprintProgressService sprintProgressService;
    @Mock private CurrentUserService currentUserService;

    @Test
    void acceptRescheduleNeverModifiesCompletedTasks() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        JsonUtil jsonUtil = new JsonUtil(mapper);
        AiRescheduleService service = new AiRescheduleService(
                planRepository, taskRepository, sprintRepository, revisionRepository,
                historyRepository, availabilityService, geminiAiService,
                sprintProgressService, currentUserService, jsonUtil
        );

        User user = User.builder().id(UUID.randomUUID()).timezone("UTC").build();
        StudyPlan plan = StudyPlan.builder().id(UUID.randomUUID()).user(user).status(StudyPlanStatus.ACTIVE).build();
        UUID completedTaskId = UUID.randomUUID();
        Sprint origSprint = Sprint.builder().id(UUID.randomUUID()).studyPlan(plan).sprintNumber(1).sprintDate(LocalDate.now().minusDays(1)).build();
        StudyTask completedTask = StudyTask.builder()
                .id(completedTaskId)
                .user(user)
                .studyPlan(plan)
                .sprint(origSprint)
                .status(TaskStatus.COMPLETED)
                .estimatedMinutes(60)
                .build();

        TaskChangeItem change = new TaskChangeItem(
                completedTaskId, "Already Done", "Math",
                origSprint.getSprintDate(), LocalDate.now().plusDays(1),
                "18:00-19:00", "19:00-20:00", 60, "HIGH", "test"
        );
        PlanRevision revision = PlanRevision.builder()
                .id(UUID.randomUUID())
                .studyPlan(plan)
                .user(user)
                .revisionNumber(1)
                .status(RevisionStatus.PROPOSED)
                .deadlineFeasible(true)
                .afterSnapshotJson(jsonUtil.toJson(List.of(change)))
                .beforeSnapshotJson("[]")
                .alternativeSuggestions("[]")
                .build();

        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(planRepository.findByIdAndUserId(plan.getId(), user.getId())).thenReturn(Optional.of(plan));
        when(revisionRepository.findByIdAndStudyPlanIdAndUserId(revision.getId(), plan.getId(), user.getId()))
                .thenReturn(Optional.of(revision));
        when(sprintRepository.findByStudyPlanIdOrderBySprintNumberAsc(plan.getId())).thenReturn(List.of(origSprint));
        when(taskRepository.findByIdAndUserIdWithContext(completedTaskId, user.getId())).thenReturn(Optional.of(completedTask));
        when(taskRepository.findByPlanAndUserWithSprint(plan.getId(), user.getId())).thenReturn(List.of(completedTask));
        when(revisionRepository.save(any(PlanRevision.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = service.acceptReschedule(plan.getId(), revision.getId());

        assertThat(result.status()).isEqualTo(RevisionStatus.ACCEPTED);
        assertThat(completedTask.getSprint()).isEqualTo(origSprint);
        verify(taskRepository, never()).save(completedTask);
    }
}
