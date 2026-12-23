package com.studysprint.ai.util;

import com.studysprint.ai.entity.DailyActivity;
import com.studysprint.ai.service.DailyActivityService;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.repository.DailyActivityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
class DailyActivityAndStreakTest {

    @Mock private DailyActivityRepository repository;
    @InjectMocks private DailyActivityService dailyActivityService;

    @Test
    void multipleTasksOnSameDateUpdateSingleRecordWithoutDuplicates() {
        User user = User.builder().id(UUID.randomUUID()).build();
        LocalDate date = LocalDate.of(2026, 3, 10);
        DailyActivity existing = DailyActivity.builder()
                .user(user).activityDate(date).completedTasks(1).studyMinutes(30).build();

        when(repository.findByUserIdAndActivityDate(user.getId(), date)).thenReturn(Optional.of(existing));
        when(repository.save(any(DailyActivity.class))).thenAnswer(inv -> inv.getArgument(0));

        DailyActivity updated = dailyActivityService.recordTaskCompleted(user, date, 45);

        assertThat(updated.getCompletedTasks()).isEqualTo(2);
        assertThat(updated.getStudyMinutes()).isEqualTo(75);
        assertThat(updated.getActivityScore()).isEqualTo(115);
        assertThat(updated.getActivityLevel()).isEqualTo(3);
        verify(repository, times(1)).save(existing);
    }

    @Test
    void loginAloneWithZeroActivityDoesNotIncreaseStreak() {
        LocalDate today = LocalDate.of(2026, 3, 10);
        DailyActivity emptyRow = DailyActivity.builder()
                .activityDate(today).completedTasks(0).studyMinutes(0).build();

        StreakCalculator.StreakStats stats = StreakCalculator.calculate(List.of(emptyRow), today, 25);
        assertThat(stats.currentStreak()).isZero();
        assertThat(stats.longestStreak()).isZero();
        assertThat(stats.totalActiveDays()).isZero();
        assertThat(stats.activeToday()).isFalse();
    }

    @Test
    void missedDayBreaksCurrentStreakWhilePreservingLongest() {
        LocalDate today = LocalDate.of(2026, 3, 10);
        List<DailyActivity> rows = List.of(
                DailyActivity.builder().activityDate(today.minusDays(8)).completedTasks(1).studyMinutes(30).build(),
                DailyActivity.builder().activityDate(today.minusDays(7)).completedTasks(1).studyMinutes(40).build(),
                DailyActivity.builder().activityDate(today.minusDays(6)).completedTasks(2).studyMinutes(50).build(),
                DailyActivity.builder().activityDate(today.minusDays(5)).completedTasks(1).studyMinutes(25).build(),
                // gap on day -4 and -3
                DailyActivity.builder().activityDate(today.minusDays(1)).completedTasks(1).studyMinutes(30).build(),
                DailyActivity.builder().activityDate(today).completedTasks(0).studyMinutes(30).build()
        );

        StreakCalculator.StreakStats stats = StreakCalculator.calculate(rows, today, 25);
        assertThat(stats.longestStreak()).isEqualTo(4);
        assertThat(stats.currentStreak()).isEqualTo(2);
        assertThat(stats.totalActiveDays()).isEqualTo(6);
        assertThat(stats.activeToday()).isTrue();
    }
}
