package com.studysprint.ai.entity;

import com.studysprint.ai.entity.enums.DifficultyLevel;
import com.studysprint.ai.entity.enums.PriorityLevel;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "plan_subjects", uniqueConstraints = {
        @UniqueConstraint(name = "uq_plan_subject_name", columnNames = {"study_plan_id", "subject_name"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanSubject {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_plan_id", nullable = false)
    private StudyPlan studyPlan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id")
    private Subject subject;

    @Column(name = "subject_name", nullable = false, length = 120)
    private String subjectName;

    @Column(name = "allocated_hours", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal allocatedHours = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    @Builder.Default
    private PriorityLevel priority = PriorityLevel.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 20)
    @Builder.Default
    private DifficultyLevel difficulty = DifficultyLevel.MEDIUM;

    @Column(name = "topics_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String topicsJson = "[]";
}
