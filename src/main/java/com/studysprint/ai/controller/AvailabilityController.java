package com.studysprint.ai.controller;

import com.studysprint.ai.dto.availability.WeeklyAvailabilityRequest;
import com.studysprint.ai.dto.availability.WeeklyAvailabilityResponse;
import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.service.AvailabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/availability")
@RequiredArgsConstructor
@Tag(name = "Weekly Availability", description = "Manage daily study windows, break durations, and overlap-checked slots")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    @GetMapping
    @Operation(summary = "Get current student's weekly availability")
    public ResponseEntity<ApiResponse<WeeklyAvailabilityResponse>> getAvailability() {
        return ResponseEntity.ok(ApiResponse.ok(availabilityService.getAvailability()));
    }

    @PutMapping
    @Operation(summary = "Update weekly availability with slot overlap validation")
    public ResponseEntity<ApiResponse<WeeklyAvailabilityResponse>> updateAvailability(
            @Valid @RequestBody WeeklyAvailabilityRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Weekly availability saved.", availabilityService.updateAvailability(request)));
    }
}
