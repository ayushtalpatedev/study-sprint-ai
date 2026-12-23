package com.studysprint.ai.controller;

import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.dto.plan.GeneratePlanRequest;
import com.studysprint.ai.dto.plan.StudyPlanResponse;
import com.studysprint.ai.dto.plan.UpdatePlanRequest;
import com.studysprint.ai.dto.sprint.SprintResponse;
import com.studysprint.ai.service.SprintTaskService;
import com.studysprint.ai.service.StudyPlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/study-plans")
@RequiredArgsConstructor
@Tag(name = "Study Plans", description = "AI roadmap generation, preview, activation, regeneration, and archiving")
public class StudyPlanController {

    private final StudyPlanService studyPlanService;
    private final SprintTaskService sprintTaskService;

    @PostMapping("/generate")
    @Operation(summary = "Generate a personalized DRAFT study roadmap using Google Gemini AI")
    public ResponseEntity<ApiResponse<StudyPlanResponse>> generate(@Valid @RequestBody GeneratePlanRequest request) {
        StudyPlanResponse plan = studyPlanService.generatePlan(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Study roadmap generated. Review and activate it when ready.", plan));
    }

    @GetMapping
    @Operation(summary = "List all study plans for the authenticated student")
    public ResponseEntity<ApiResponse<List<StudyPlanResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.ok(studyPlanService.listPlans()));
    }

    @GetMapping("/{planId}")
    @Operation(summary = "Get study plan details (including roadmap preview for DRAFT plans)")
    public ResponseEntity<ApiResponse<StudyPlanResponse>> get(@PathVariable UUID planId) {
        return ResponseEntity.ok(ApiResponse.ok(studyPlanService.getPlan(planId)));
    }

    @PutMapping("/{planId}")
    @Operation(summary = "Update study plan title, goal, or target date")
    public ResponseEntity<ApiResponse<StudyPlanResponse>> update(@PathVariable UUID planId,
                                                                 @Valid @RequestBody UpdatePlanRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Study plan updated.", studyPlanService.updatePlan(planId, request)));
    }

    @PostMapping("/{planId}/activate")
    @Operation(summary = "Activate a DRAFT study plan transactionally creating weeks, sprints, and tasks")
    public ResponseEntity<ApiResponse<StudyPlanResponse>> activate(@PathVariable UUID planId) {
        return ResponseEntity.ok(ApiResponse.ok("Study plan activated! Your daily sprints are ready.", studyPlanService.activatePlan(planId)));
    }

    @PostMapping("/{planId}/regenerate")
    @Operation(summary = "Regenerate a DRAFT roadmap with updated instructions")
    public ResponseEntity<ApiResponse<StudyPlanResponse>> regenerate(@PathVariable UUID planId,
                                                                     @Valid @RequestBody GeneratePlanRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Roadmap regenerated.", studyPlanService.regeneratePlan(planId, request)));
    }

    @PostMapping("/{planId}/archive")
    @Operation(summary = "Archive a study plan without destroying historical activity")
    public ResponseEntity<ApiResponse<StudyPlanResponse>> archive(@PathVariable UUID planId) {
        return ResponseEntity.ok(ApiResponse.ok("Study plan archived.", studyPlanService.archivePlan(planId)));
    }

    @GetMapping("/{planId}/sprints")
    @Operation(summary = "List all sprints and tasks for a study plan")
    public ResponseEntity<ApiResponse<List<SprintResponse>>> getPlanSprints(@PathVariable UUID planId) {
        return ResponseEntity.ok(ApiResponse.ok(sprintTaskService.getPlanSprints(planId)));
    }
}
