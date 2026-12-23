package com.studysprint.ai.controller;

import com.studysprint.ai.config.AppProperties;
import com.studysprint.ai.dto.auth.*;
import com.studysprint.ai.dto.common.ApiResponse;
import com.studysprint.ai.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Registration, email verification, cookie-based JWT login, password reset")
public class AuthController {

    private final AuthService authService;
    private final AppProperties appProperties;

    @GetMapping("/csrf")
    @Operation(summary = "Issue CSRF token cookie for SPA clients")
    public ResponseEntity<ApiResponse<Map<String, String>>> getCsrfToken(CsrfToken csrfToken) {
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "headerName", csrfToken.getHeaderName(),
                "token", csrfToken.getToken()
        )));
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new student account and send verification email")
    public ResponseEntity<ApiResponse<Void>> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.okMessage("Account created. Please check your email to verify your account before signing in."));
    }

    @GetMapping("/verify-email")
    @Operation(summary = "Verify user email using single-use token")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@RequestParam("token") String token) {
        authService.verifyEmail(token);
        return ResponseEntity.ok(ApiResponse.okMessage("Email verified successfully. You can now sign in."));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate verified user and set HttpOnly JWT cookie")
    public ResponseEntity<ApiResponse<AuthUserResponse>> login(@Valid @RequestBody LoginRequest request,
                                                               HttpServletResponse response) {
        AuthService.LoginResult result = authService.login(request);
        ResponseCookie cookie = ResponseCookie.from(appProperties.getJwt().getCookieName(), result.jwt())
                .httpOnly(true)
                .secure(appProperties.getJwt().isCookieSecure())
                .path("/")
                .maxAge(Duration.ofMillis(appProperties.getJwt().getExpirationMs()))
                .sameSite(appProperties.getJwt().getCookieSameSite())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok(ApiResponse.ok("Signed in successfully.", result.user()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Clear HttpOnly authentication cookie")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(appProperties.getJwt().getCookieName(), "")
                .httpOnly(true)
                .secure(appProperties.getJwt().isCookieSecure())
                .path("/")
                .maxAge(Duration.ZERO)
                .sameSite(appProperties.getJwt().getCookieSameSite())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok(ApiResponse.okMessage("Signed out successfully."));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset email")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.okMessage(
                "If an account with that email exists, a password reset link has been sent."));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using a single-use expiring token")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.okMessage("Password reset successfully. You can now sign in."));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user")
    public ResponseEntity<ApiResponse<AuthUserResponse>> me() {
        return ResponseEntity.ok(ApiResponse.ok(authService.getCurrentUserInfo()));
    }
}
