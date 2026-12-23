package com.studysprint.ai.controller;

import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.dto.session.StartSessionRequest;
import com.studysprint.ai.dto.session.StudySessionResponse;
import com.studysprint.ai.service.StudySessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/study-sessions")
@RequiredArgsConstructor
@Tag(name = "Study Sessions", description = "Live study timer session tracking")
public class StudySessionController {

    private final StudySessionService studySessionService;

    @PostMapping("/start")
    @Operation(summary = "Start a study session for a task")
    public ResponseEntity<ApiResponse<StudySessionResponse>> start(@Valid @RequestBody StartSessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Study session started.", studySessionService.startSession(request)));
    }

    @PostMapping("/{sessionId}/pause")
    @Operation(summary = "Pause an active study session")
    public ResponseEntity<ApiResponse<StudySessionResponse>> pause(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(ApiResponse.ok("Session paused.", studySessionService.pauseSession(sessionId)));
    }

    @PostMapping("/{sessionId}/resume")
    @Operation(summary = "Resume a paused study session")
    public ResponseEntity<ApiResponse<StudySessionResponse>> resume(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(ApiResponse.ok("Session resumed.", studySessionService.resumeSession(sessionId)));
    }

    @PostMapping("/{sessionId}/complete")
    @Operation(summary = "Complete a study session and record minutes to daily activity")
    public ResponseEntity<ApiResponse<StudySessionResponse>> complete(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(ApiResponse.ok("Study session recorded.", studySessionService.completeSession(sessionId)));
    }
}
