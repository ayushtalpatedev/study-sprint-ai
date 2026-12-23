package com.studysprint.ai.service;

import com.studysprint.ai.entity.Sprint;
import com.studysprint.ai.entity.StudyTask;
import com.studysprint.ai.entity.enums.SprintStatus;
import com.studysprint.ai.entity.enums.TaskStatus;
import com.studysprint.ai.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SprintProgressService {

    private final SprintRepository sprintRepository;

    @Transactional
    public void recalculate(Sprint sprint, LocalDate today) {
        List<StudyTask> tasks = sprint.getTasks();
        int total = tasks.size();
        int completed = 0;
        int pending = 0;
        int totalMinutes = 0;

        for (StudyTask t : tasks) {
            totalMinutes += t.getEstimatedMinutes();
            if (t.getStatus() == TaskStatus.COMPLETED) {
                completed++;
            } else if (t.getStatus() == TaskStatus.PENDING || t.getStatus() == TaskStatus.IN_PROGRESS) {
                pending++;
            }
        }

        double pct = total == 0 ? 0.0 : (completed * 100.0) / total;
        sprint.setCompletedTaskCount(completed);
        sprint.setPendingTaskCount(pending);
        sprint.setEstimatedHours(BigDecimal.valueOf(totalMinutes / 60.0).setScale(2, RoundingMode.HALF_UP));
        sprint.setCompletionPercentage(BigDecimal.valueOf(pct).setScale(2, RoundingMode.HALF_UP));

        if (total > 0 && completed == total) {
            sprint.setStatus(SprintStatus.COMPLETED);
        } else if (sprint.getSprintDate().isBefore(today) && pending > 0) {
            sprint.setStatus(SprintStatus.MISSED);
        } else if (sprint.getSprintDate().isEqual(today)) {
            sprint.setStatus(SprintStatus.ACTIVE);
        } else {
            sprint.setStatus(SprintStatus.UPCOMING);
        }

        sprintRepository.save(sprint);
    }
}
