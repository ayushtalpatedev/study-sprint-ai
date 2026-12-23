package com.studysprint.ai.controller;

import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.dto.profile.StudentProfileRequest;
import com.studysprint.ai.dto.profile.StudentProfileResponse;
import com.studysprint.ai.service.StudentProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/students")
@RequiredArgsConstructor
@Tag(name = "Student Profile", description = "Dynamic student education profile and subjects")
public class StudentProfileController {

    private final StudentProfileService studentProfileService;

    @GetMapping("/profile")
    @Operation(summary = "Get current student's profile and subjects")
    public ResponseEntity<ApiResponse<StudentProfileResponse>> getProfile() {
        return ResponseEntity.ok(ApiResponse.ok(studentProfileService.getProfile()));
    }

    @PutMapping("/profile")
    @Operation(summary = "Create or update current student's profile and subjects")
    public ResponseEntity<ApiResponse<StudentProfileResponse>> updateProfile(
            @Valid @RequestBody StudentProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Profile saved successfully.", studentProfileService.updateProfile(request)));
    }
}
