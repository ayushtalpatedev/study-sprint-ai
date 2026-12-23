package com.studysprint.ai.entity;

import com.studysprint.ai.entity.enums.EducationCategory;
import com.studysprint.ai.entity.enums.StudyPlanStatus;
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
@Table(name = "study_plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudyPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @Column(name = "goal", nullable = false, columnDefinition = "TEXT")
    private String goal;

    @Enumerated(EnumType.STRING)
    @Column(name = "education_category", nullable = false, length = 40)
    private EducationCategory educationCategory;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(name = "total_weeks", nullable = false)
    private int totalWeeks;

    @Column(name = "total_estimated_hours", nullable = false, precision = 7, scale = 2)
    @Builder.Default
    private BigDecimal totalEstimatedHours = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private StudyPlanStatus status = StudyPlanStatus.DRAFT;

    @Column(name = "overview_text", columnDefinition = "TEXT")
    private String overviewText;

    @Column(name = "objectives_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String objectivesJson = "[]";

    @Column(name = "subject_summary_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String subjectSummaryJson = "[]";

    @Column(name = "assessment_summary_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String assessmentSummaryJson = "{}";

    @Column(name = "final_revision_summary", columnDefinition = "TEXT")
    private String finalRevisionSummary;

    @Column(name = "roadmap_payload_json", columnDefinition = "TEXT")
    private String roadmapPayloadJson;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @OneToMany(mappedBy = "studyPlan", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<PlanSubject> planSubjects = new ArrayList<>();

    @OneToMany(mappedBy = "studyPlan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("weekNumber ASC")
    @Builder.Default
    private List<PlanWeek> weeks = new ArrayList<>();

    @OneToMany(mappedBy = "studyPlan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sprintNumber ASC")
    @Builder.Default
    private List<Sprint> sprints = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
