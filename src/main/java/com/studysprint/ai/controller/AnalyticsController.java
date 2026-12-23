package com.studysprint.ai.controller;

import com.studysprint.ai.dto.analytics.AnalyticsDtos.*;
import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
@Tag(name = "Analytics", description = "Real database-backed learning analytics and contribution calendar")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/overview")
    @Operation(summary = "Get student learning overview metrics")
    public ResponseEntity<ApiResponse<OverviewResponse>> overview() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getOverview()));
    }

    @GetMapping("/activity-calendar")
    @Operation(summary = "Get contribution heatmap activity data and monthly summaries")
    public ResponseEntity<ApiResponse<ActivityCalendarResponse>> activityCalendar(
            @RequestParam(value = "days", required = false, defaultValue = "365") Integer days) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getActivityCalendar(days)));
    }

    @GetMapping("/subjects")
    @Operation(summary = "Get subject-wise completion analytics")
    public ResponseEntity<ApiResponse<List<SubjectAnalyticsItem>>> subjects() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getSubjectAnalytics()));
    }

    @GetMapping("/weekly")
    @Operation(summary = "Get weekly completion rate and study time trend")
    public ResponseEntity<ApiResponse<List<WeeklyAnalyticsItem>>> weekly() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getWeeklyAnalytics()));
    }
}
