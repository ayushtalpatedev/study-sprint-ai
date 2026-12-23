package com.studysprint.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "daily_activity", uniqueConstraints = {
        @UniqueConstraint(name = "uq_daily_activity_user_date", columnNames = {"user_id", "activity_date"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(name = "completed_tasks", nullable = false)
    @Builder.Default
    private int completedTasks = 0;

    @Column(name = "study_minutes", nullable = false)
    @Builder.Default
    private int studyMinutes = 0;

    @Column(name = "session_count", nullable = false)
    @Builder.Default
    private int sessionCount = 0;

    @Column(name = "activity_score", nullable = false)
    @Builder.Default
    private int activityScore = 0;

    @Column(name = "activity_level", nullable = false)
    @Builder.Default
    private int activityLevel = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
