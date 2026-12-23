package com.studysprint.ai.controller;

import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.dto.sprint.SprintResponse;
import com.studysprint.ai.service.SprintTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sprints")
@RequiredArgsConstructor
@Tag(name = "Sprints", description = "Daily sprint progress and tasks")
public class SprintController {

    private final SprintTaskService sprintTaskService;

    @GetMapping("/{sprintId}")
    @Operation(summary = "Get sprint details with tasks")
    public ResponseEntity<ApiResponse<SprintResponse>> getSprint(@PathVariable UUID sprintId) {
        return ResponseEntity.ok(ApiResponse.ok(sprintTaskService.getSprint(sprintId)));
    }
}
