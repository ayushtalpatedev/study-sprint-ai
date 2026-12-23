package com.studysprint.ai.entity;

import com.studysprint.ai.entity.enums.DifficultyLevel;
import com.studysprint.ai.entity.enums.EducationCategory;
import com.studysprint.ai.entity.enums.PreferredStudyTime;
import com.studysprint.ai.entity.enums.PreparationLevel;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "student_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "education_category", nullable = false, length = 40)
    private EducationCategory educationCategory;

    @Column(name = "current_level", length = 100)
    private String currentLevel;

    @Column(name = "institution_or_board", length = 160)
    private String institutionOrBoard;

    @Column(name = "branch", length = 120)
    private String branch;

    @Column(name = "year_or_semester", length = 60)
    private String yearOrSemester;

    @Column(name = "exam_name", length = 160)
    private String examName;

    @Enumerated(EnumType.STRING)
    @Column(name = "preparation_level", nullable = false, length = 40)
    @Builder.Default
    private PreparationLevel preparationLevel = PreparationLevel.BEGINNER;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty_preference", nullable = false, length = 40)
    @Builder.Default
    private DifficultyLevel difficultyPreference = DifficultyLevel.BALANCED;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_study_time", nullable = false, length = 40)
    @Builder.Default
    private PreferredStudyTime preferredStudyTime = PreferredStudyTime.MORNING;

    @Column(name = "daily_study_hours", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal dailyStudyHours = BigDecimal.valueOf(3.00);

    @Column(name = "target_date")
    private LocalDate targetDate;

    @Column(name = "study_goal", columnDefinition = "TEXT")
    private String studyGoal;

    @Column(name = "additional_instructions", columnDefinition = "TEXT")
    private String additionalInstructions;

    @Column(name = "allow_unavailable_days", nullable = false)
    @Builder.Default
    private boolean allowUnavailableDays = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
