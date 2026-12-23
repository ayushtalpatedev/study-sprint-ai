package com.studysprint.ai.controller;

import com.studysprint.ai.dto.analytics.AnalyticsDtos.StreakResponse;
import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/streaks")
@RequiredArgsConstructor
@Tag(name = "Streaks", description = "Timezone-aware study streak tracking")
public class StreakController {

    private final AnalyticsService analyticsService;

    @GetMapping
    @Operation(summary = "Get current and longest study streak metrics")
    public ResponseEntity<ApiResponse<StreakResponse>> getStreaks() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getStreaks()));
    }
}
