package com.studysprint.ai.controller;

import com.studysprint.ai.dto.ai.AiRescheduleDtos.*;
import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.dto.common.PageResponse;
import com.studysprint.ai.service.AiRescheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@Tag(name = "AI Rescheduler & History", description = "Gemini-powered missed task rescheduling with preview and history")
public class AiRescheduleController {

    private final AiRescheduleService rescheduleService;

    @PostMapping("/reschedule/{planId}")
    @Operation(summary = "Generate an AI reschedule preview for overdue tasks without overwriting the active plan")
    public ResponseEntity<ApiResponse<ReschedulePreviewResponse>> reschedule(
            @PathVariable UUID planId,
            @RequestBody(required = false) RescheduleRequest request) {
        RescheduleRequest effective = request != null ? request : new RescheduleRequest(null, false);
        return ResponseEntity.ok(ApiResponse.ok("Reschedule proposal ready for review.", rescheduleService.proposeReschedule(planId, effective)));
    }

    @PostMapping("/reschedule/{planId}/accept")
    @Operation(summary = "Accept and persist a proposed reschedule revision")
    public ResponseEntity<ApiResponse<ReschedulePreviewResponse>> accept(
            @PathVariable UUID planId,
            @Valid @RequestBody RevisionActionRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Schedule updated successfully.", rescheduleService.acceptReschedule(planId, request.revisionId())));
    }

    @PostMapping("/reschedule/{planId}/reject")
    @Operation(summary = "Reject a proposed reschedule revision")
    public ResponseEntity<ApiResponse<Void>> reject(
            @PathVariable UUID planId,
            @Valid @RequestBody RevisionActionRequest request) {
        rescheduleService.rejectReschedule(planId, request.revisionId());
        return ResponseEntity.ok(ApiResponse.okMessage("Reschedule proposal rejected."));
    }

    @GetMapping("/history")
    @Operation(summary = "View AI generation and reschedule audit history")
    public ResponseEntity<ApiResponse<PageResponse<AiHistoryItem>>> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<AiHistoryItem> result = rescheduleService.getAiHistory(PageRequest.of(page, Math.min(size, 50)));
        return ResponseEntity.ok(ApiResponse.ok(new PageResponse<>(
                result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast()
        )));
    }
}
