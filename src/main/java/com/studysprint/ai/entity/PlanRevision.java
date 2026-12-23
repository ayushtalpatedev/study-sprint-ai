package com.studysprint.ai.entity;

import com.studysprint.ai.entity.enums.RevisionStatus;
import com.studysprint.ai.entity.enums.RevisionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "plan_revisions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_plan_revision_num", columnNames = {"study_plan_id", "revision_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_plan_id", nullable = false)
    private StudyPlan studyPlan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "revision_number", nullable = false)
    private int revisionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "revision_type", nullable = false, length = 30)
    @Builder.Default
    private RevisionType revisionType = RevisionType.AI_RESCHEDULE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    @Builder.Default
    private RevisionStatus status = RevisionStatus.PROPOSED;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "deadline_feasible", nullable = false)
    @Builder.Default
    private boolean deadlineFeasible = true;

    @Column(name = "alternative_suggestions", columnDefinition = "TEXT")
    private String alternativeSuggestions;

    @Column(name = "before_snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String beforeSnapshotJson;

    @Column(name = "after_snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String afterSnapshotJson;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
