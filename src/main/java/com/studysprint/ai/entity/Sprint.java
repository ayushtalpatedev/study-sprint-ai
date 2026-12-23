package com.studysprint.ai.entity;

import com.studysprint.ai.entity.enums.SprintStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "sprints", uniqueConstraints = {
        @UniqueConstraint(name = "uq_sprint_plan_num", columnNames = {"study_plan_id", "sprint_number"}),
        @UniqueConstraint(name = "uq_sprint_plan_date", columnNames = {"study_plan_id", "sprint_date"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sprint {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_plan_id", nullable = false)
    private StudyPlan studyPlan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_week_id")
    private PlanWeek planWeek;

    @Column(name = "sprint_number", nullable = false)
    private int sprintNumber;

    @Column(name = "sprint_date", nullable = false)
    private LocalDate sprintDate;

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @Column(name = "focus_summary", columnDefinition = "TEXT")
    private String focusSummary;

    @Column(name = "estimated_hours", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal estimatedHours = BigDecimal.ZERO;

    @Column(name = "completed_task_count", nullable = false)
    @Builder.Default
    private int completedTaskCount = 0;

    @Column(name = "pending_task_count", nullable = false)
    @Builder.Default
    private int pendingTaskCount = 0;

    @Column(name = "completion_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal completionPercentage = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    @Builder.Default
    private SprintStatus status = SprintStatus.UPCOMING;

    @OneToMany(mappedBy = "sprint", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("scheduledStartTime ASC, createdAt ASC")
    @Builder.Default
    private List<StudyTask> tasks = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
