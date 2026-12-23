package com.studysprint.ai.controller;

import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.dto.sprint.SprintResponse;
import com.studysprint.ai.dto.task.UpdateTaskRequest;
import com.studysprint.ai.dto.task.UpdateTaskStatusRequest;
import com.studysprint.ai.service.SprintTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
@Tag(name = "Tasks", description = "Manage daily study tasks and status persistence")
public class TaskController {

    private final SprintTaskService sprintTaskService;

    @GetMapping("/today")
    @Operation(summary = "Get today's tasks across active study plans")
    public ResponseEntity<ApiResponse<List<SprintResponse.TaskResponse>>> getTodayTasks() {
        return ResponseEntity.ok(ApiResponse.ok(sprintTaskService.getTodayTasks()));
    }

    @GetMapping("/{taskId}")
    @Operation(summary = "Get individual task details")
    public ResponseEntity<ApiResponse<SprintResponse.TaskResponse>> getTask(@PathVariable UUID taskId) {
        return ResponseEntity.ok(ApiResponse.ok(sprintTaskService.getTask(taskId)));
    }

    @PatchMapping("/{taskId}/status")
    @Operation(summary = "Update task status and persist completion/activity metrics")
    public ResponseEntity<ApiResponse<SprintResponse.TaskResponse>> updateStatus(
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateTaskStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Task status updated.", sprintTaskService.updateTaskStatus(taskId, request)));
    }

    @PutMapping("/{taskId}")
    @Operation(summary = "Edit task details (for non-completed tasks)")
    public ResponseEntity<ApiResponse<SprintResponse.TaskResponse>> updateTask(
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateTaskRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Task updated.", sprintTaskService.updateTask(taskId, request)));
    }
}
