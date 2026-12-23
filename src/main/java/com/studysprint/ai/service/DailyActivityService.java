package com.studysprint.ai.service;

import com.studysprint.ai.entity.DailyActivity;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.repository.DailyActivityRepository;
import com.studysprint.ai.util.StreakCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class DailyActivityService {

    private final DailyActivityRepository dailyActivityRepository;

    @Transactional
    public DailyActivity recordTaskCompleted(User user, LocalDate activityDate, int minutesDelta) {
        DailyActivity activity = getOrCreate(user, activityDate);
        activity.setCompletedTasks(activity.getCompletedTasks() + 1);
        if (minutesDelta > 0) {
            activity.setStudyMinutes(activity.getStudyMinutes() + minutesDelta);
        }
        recalculateScore(activity);
        return dailyActivityRepository.save(activity);
    }

    @Transactional
    public DailyActivity recordTaskUncompleted(User user, LocalDate activityDate) {
        return dailyActivityRepository.findByUserIdAndActivityDate(user.getId(), activityDate)
                .map(activity -> {
                    activity.setCompletedTasks(Math.max(0, activity.getCompletedTasks() - 1));
                    recalculateScore(activity);
                    return dailyActivityRepository.save(activity);
                })
                .orElse(null);
    }

    @Transactional
    public DailyActivity recordSessionCompleted(User user, LocalDate activityDate, int studyMinutes) {
        DailyActivity activity = getOrCreate(user, activityDate);
        activity.setSessionCount(activity.getSessionCount() + 1);
        if (studyMinutes > 0) {
            activity.setStudyMinutes(activity.getStudyMinutes() + studyMinutes);
        }
        recalculateScore(activity);
        return dailyActivityRepository.save(activity);
    }

    private DailyActivity getOrCreate(User user, LocalDate activityDate) {
        return dailyActivityRepository.findByUserIdAndActivityDate(user.getId(), activityDate)
                .orElseGet(() -> DailyActivity.builder()
                        .user(user)
                        .activityDate(activityDate)
                        .completedTasks(0)
                        .studyMinutes(0)
                        .sessionCount(0)
                        .activityScore(0)
                        .activityLevel(0)
                        .build());
    }

    private void recalculateScore(DailyActivity activity) {
        int score = StreakCalculator.computeActivityScore(activity.getCompletedTasks(), activity.getStudyMinutes());
        activity.setActivityScore(score);
        activity.setActivityLevel(StreakCalculator.computeActivityLevel(score));
    }
}
