package com.studysprint.ai.service;

import com.studysprint.ai.config.AppProperties;
import com.studysprint.ai.dto.analytics.AnalyticsDtos.*;
import com.studysprint.ai.entity.*;
import com.studysprint.ai.entity.enums.StudyPlanStatus;
import com.studysprint.ai.entity.enums.TaskStatus;
import com.studysprint.ai.repository.*;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.util.StreakCalculator;
import com.studysprint.ai.util.TimezoneUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final StudyPlanRepository planRepository;
    private final StudyTaskRepository taskRepository;
    private final DailyActivityRepository activityRepository;
    private final CurrentUserService currentUserService;
    private final AppProperties appProperties;

    @Transactional(readOnly = true)
    public OverviewResponse getOverview() {
        User user = currentUserService.getCurrentUser();
        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        int minMins = appProperties.getStreak().getMinStudyMinutes();

        List<StudyPlan> activePlans = planRepository.findByUserIdAndStatusOrderByCreatedAtDesc(user.getId(), StudyPlanStatus.ACTIVE);
        StudyPlan primaryPlan = activePlans.isEmpty() ? null : activePlans.getFirst();

        List<StudyTask> allTasks = taskRepository.findByUserId(user.getId());
        int totalTasks = allTasks.size();
        int completedTasks = (int) allTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        int pendingTasks = (int) allTasks.stream().filter(t -> t.getStatus() == TaskStatus.PENDING || t.getStatus() == TaskStatus.IN_PROGRESS).count();
        double overallPct = totalTasks == 0 ? 0.0 : round2((completedTasks * 100.0) / totalTasks);

        List<StudyTask> todayTasks = taskRepository.findTodayTasks(user.getId(), today);
        int todayCompleted = (int) todayTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        int todayRemaining = (int) todayTasks.stream().filter(t -> t.getStatus() == TaskStatus.PENDING || t.getStatus() == TaskStatus.IN_PROGRESS).count();

        int overdueCount = taskRepository.findAllOverdueActiveTasks(user.getId(), today).size();

        // Weekly completion rate (last 7 days inclusive)
        LocalDate weekStart = today.minusDays(6);
        List<StudyTask> weekTasks = allTasks.stream()
                .filter(t -> {
                    LocalDate d = t.getSprint().getSprintDate();
                    return !d.isBefore(weekStart) && !d.isAfter(today);
                })
                .toList();
        int weekDone = (int) weekTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        double weeklyRate = weekTasks.isEmpty() ? 0.0 : round2((weekDone * 100.0) / weekTasks.size());

        List<DailyActivity> activities = activityRepository.findByUserIdOrderByActivityDateAsc(user.getId());
        StreakCalculator.StreakStats streaks = StreakCalculator.calculate(activities, today, minMins);
        long totalMinutes = activityRepository.sumStudyMinutesByUserId(user.getId());
        int todayStudyMinutes = activityRepository.findByUserIdAndActivityDate(user.getId(), today)
                .map(DailyActivity::getStudyMinutes).orElse(0);

        List<DeadlineItem> deadlines = activePlans.stream()
                .map(p -> {
                    List<StudyTask> pTasks = taskRepository.findByPlanAndUserWithSprint(p.getId(), user.getId());
                    int pDone = (int) pTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
                    double pPct = pTasks.isEmpty() ? 0.0 : round2((pDone * 100.0) / pTasks.size());
                    return new DeadlineItem(
                            p.getId(),
                            p.getTitle(),
                            p.getTargetDate(),
                            ChronoUnit.DAYS.between(today, p.getTargetDate()),
                            pPct
                    );
                })
                .sorted(Comparator.comparing(DeadlineItem::targetDate))
                .toList();

        return new OverviewResponse(
                primaryPlan != null ? primaryPlan.getId() : null,
                primaryPlan != null ? primaryPlan.getTitle() : null,
                overallPct,
                weeklyRate,
                totalTasks,
                completedTasks,
                pendingTasks,
                overdueCount,
                round2(totalMinutes / 60.0),
                todayCompleted,
                todayRemaining,
                todayStudyMinutes,
                streaks.currentStreak(),
                streaks.longestStreak(),
                streaks.totalActiveDays(),
                deadlines
        );
    }

    @Transactional(readOnly = true)
    public ActivityCalendarResponse getActivityCalendar(Integer daysBack) {
        User user = currentUserService.getCurrentUser();
        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        int range = (daysBack == null || daysBack < 30 || daysBack > 366) ? 365 : daysBack;
        LocalDate startDate = today.minusDays(range - 1);

        List<DailyActivity> allActivities = activityRepository.findByUserIdOrderByActivityDateAsc(user.getId());
        StreakCalculator.StreakStats streaks = StreakCalculator.calculate(
                allActivities, today, appProperties.getStreak().getMinStudyMinutes()
        );

        Map<LocalDate, DailyActivity> byDate = new HashMap<>();
        for (DailyActivity a : allActivities) {
            byDate.put(a.getActivityDate(), a);
        }

        List<DayActivityItem> calendarDays = new ArrayList<>();
        Map<YearMonth, int[]> monthlyMap = new LinkedHashMap<>();
        int totalTasks = 0;
        int totalMinutes = 0;

        for (LocalDate d = startDate; !d.isAfter(today); d = d.plusDays(1)) {
            DailyActivity a = byDate.get(d);
            int tasks = a != null ? a.getCompletedTasks() : 0;
            int mins = a != null ? a.getStudyMinutes() : 0;
            int sessions = a != null ? a.getSessionCount() : 0;
            int score = a != null ? a.getActivityScore() : 0;
            int level = a != null ? a.getActivityLevel() : 0;

            totalTasks += tasks;
            totalMinutes += mins;

            calendarDays.add(new DayActivityItem(d, tasks, mins, sessions, score, level));

            YearMonth ym = YearMonth.from(d);
            int[] bucket = monthlyMap.computeIfAbsent(ym, k -> new int[3]);
            if (StreakCalculator.isQualifyingDay(tasks, mins, appProperties.getStreak().getMinStudyMinutes())) {
                bucket[0]++;
            }
            bucket[1] += tasks;
            bucket[2] += mins;
        }

        List<MonthlySummaryItem> monthlySummaries = monthlyMap.entrySet().stream()
                .map(e -> new MonthlySummaryItem(e.getKey().toString(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                .toList();

        return new ActivityCalendarResponse(
                streaks.currentStreak(),
                streaks.longestStreak(),
                streaks.totalActiveDays(),
                totalTasks,
                round2(totalMinutes / 60.0),
                calendarDays,
                monthlySummaries
        );
    }

    @Transactional(readOnly = true)
    public List<SubjectAnalyticsItem> getSubjectAnalytics() {
        UUID userId = currentUserService.getCurrentUserId();
        List<StudyTask> tasks = taskRepository.findByUserId(userId);
        Map<String, List<StudyTask>> bySubject = new LinkedHashMap<>();
        for (StudyTask t : tasks) {
            bySubject.computeIfAbsent(t.getSubjectName(), k -> new ArrayList<>()).add(t);
        }

        return bySubject.entrySet().stream()
                .map(e -> {
                    List<StudyTask> list = e.getValue();
                    int total = list.size();
                    int done = (int) list.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
                    int pending = (int) list.stream().filter(t -> t.getStatus() == TaskStatus.PENDING || t.getStatus() == TaskStatus.IN_PROGRESS).count();
                    int estMinutes = list.stream().mapToInt(StudyTask::getEstimatedMinutes).sum();
                    return new SubjectAnalyticsItem(
                            e.getKey(),
                            total,
                            done,
                            pending,
                            total == 0 ? 0.0 : round2((done * 100.0) / total),
                            round2(estMinutes / 60.0)
                    );
                })
                .sorted(Comparator.comparing(SubjectAnalyticsItem::subjectName))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<WeeklyAnalyticsItem> getWeeklyAnalytics() {
        User user = currentUserService.getCurrentUser();
        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        List<StudyTask> tasks = taskRepository.findByUserId(user.getId());
        List<DailyActivity> activities = activityRepository.findByUserIdAndActivityDateBetweenOrderByActivityDateAsc(
                user.getId(), today.minusWeeks(8), today
        );

        Map<LocalDate, Integer> minutesByDate = new HashMap<>();
        for (DailyActivity a : activities) {
            minutesByDate.put(a.getActivityDate(), a.getStudyMinutes());
        }

        List<WeeklyAnalyticsItem> weeks = new ArrayList<>();
        for (int i = 7; i >= 0; i--) {
            LocalDate end = today.minusDays(i * 7L);
            LocalDate start = end.minusDays(6);

            List<StudyTask> inWeek = tasks.stream()
                    .filter(t -> {
                        LocalDate d = t.getSprint().getSprintDate();
                        return !d.isBefore(start) && !d.isAfter(end);
                    })
                    .toList();
            int done = (int) inWeek.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
            int mins = 0;
            for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                mins += minutesByDate.getOrDefault(d, 0);
            }
            double pct = inWeek.isEmpty() ? 0.0 : round2((done * 100.0) / inWeek.size());
            weeks.add(new WeeklyAnalyticsItem(
                    start.getMonth().name().substring(0, 3) + " " + start.getDayOfMonth(),
                    start,
                    end,
                    inWeek.size(),
                    done,
                    pct,
                    mins
            ));
        }
        return weeks;
    }

    @Transactional(readOnly = true)
    public StreakResponse getStreaks() {
        User user = currentUserService.getCurrentUser();
        LocalDate today = TimezoneUtil.todayFor(user.getTimezone());
        int threshold = appProperties.getStreak().getMinStudyMinutes();

        List<DailyActivity> all = activityRepository.findByUserIdOrderByActivityDateAsc(user.getId());
        StreakCalculator.StreakStats stats = StreakCalculator.calculate(all, today, threshold);
        long completedTasks = activityRepository.sumCompletedTasksByUserId(user.getId());
        long totalMinutes = activityRepository.sumStudyMinutesByUserId(user.getId());

        return new StreakResponse(
                stats.currentStreak(),
                stats.longestStreak(),
                stats.totalActiveDays(),
                stats.activeToday(),
                threshold,
                completedTasks,
                round2(totalMinutes / 60.0)
        );
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
