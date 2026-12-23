package com.studysprint.ai.service;

import com.studysprint.ai.config.AppProperties;
import com.studysprint.ai.dto.auth.*;
import com.studysprint.ai.entity.EmailVerificationToken;
import com.studysprint.ai.entity.PasswordResetToken;
import com.studysprint.ai.entity.Role;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.enums.RoleName;
import com.studysprint.ai.entity.enums.StudyPlanStatus;
import com.studysprint.ai.exception.*;
import com.studysprint.ai.repository.*;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.security.JwtTokenProvider;
import com.studysprint.ai.security.UserPrincipal;
import com.studysprint.ai.util.TimezoneUtil;
import com.studysprint.ai.util.TokenUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EmailVerificationTokenRepository verificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final StudyPlanRepository studyPlanRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailService emailService;
    private final CurrentUserService currentUserService;
    private final AppProperties appProperties;

    public record LoginResult(String jwt, AuthUserResponse user) {}

    @Transactional
    public void register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        Role studentRole = roleRepository.findByName(RoleName.ROLE_STUDENT)
                .orElseThrow(() -> new IllegalStateException("ROLE_STUDENT not initialized in database."));

        String timezone = TimezoneUtil.safeZoneId(request.timezone()).getId();

        User user = User.builder()
                .fullName(request.fullName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .emailVerified(false)
                .active(true)
                .timezone(timezone)
                .roles(Set.of(studentRole))
                .build();

        user = userRepository.save(user);

        String rawToken = TokenUtil.generateSecureToken();
        EmailVerificationToken tokenEntity = EmailVerificationToken.builder()
                .user(user)
                .tokenHash(TokenUtil.sha256Hex(rawToken))
                .expiresAt(Instant.now().plus(appProperties.getTokens().getEmailVerificationHours(), ChronoUnit.HOURS))
                .build();
        verificationTokenRepository.save(tokenEntity);

        emailService.sendVerificationEmail(user.getEmail(), user.getFullName(), rawToken);
        log.info("Registered new student account id={}", user.getId());
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadRequestException("Verification token is required.");
        }
        String tokenHash = TokenUtil.sha256Hex(rawToken.trim());
        EmailVerificationToken token = verificationTokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or expired verification link."));

        if (token.getUsedAt() != null) {
            throw new BadRequestException("This verification link has already been used.");
        }
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("This verification link has expired. Please request a new one.");
        }

        User user = token.getUser();
        user.setEmailVerified(true);
        token.setUsedAt(Instant.now());
        verificationTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());

        userRepository.save(user);
        verificationTokenRepository.save(token);

        emailService.sendRegistrationSuccessEmail(user.getEmail(), user.getFullName());
        log.info("Verified email for user id={}", user.getId());
    }

    @Transactional(readOnly = true)
    public LoginResult login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        log.info("LOGIN ATTEMPT RECEIVED");
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> {

                    return  new BadCredentialsException("Invalid email or password.");
                        });

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {


            throw new BadCredentialsException("Invalid email or password.");
        }
        if (!user.isActive() || user.getDeletedAt() != null) {

            throw new ForbiddenException("Your account has been deactivated. Contact support.");
        }
        if (!user.isEmailVerified()) {

            throw new ForbiddenException("Please verify your email address before signing in.");
        }

        UserPrincipal principal = new UserPrincipal(user);
        String jwt = jwtTokenProvider.generateToken(principal);
        return new LoginResult(jwt, toAuthUserResponse(user));
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(normalizedEmail).ifPresent(user -> {
            if (!user.isActive() || user.getDeletedAt() != null) {
                return;
            }
            passwordResetTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());
            String rawToken = TokenUtil.generateSecureToken();
            PasswordResetToken resetToken = PasswordResetToken.builder()
                    .user(user)
                    .tokenHash(TokenUtil.sha256Hex(rawToken))
                    .expiresAt(Instant.now().plus(appProperties.getTokens().getPasswordResetMinutes(), ChronoUnit.MINUTES))
                    .build();
            passwordResetTokenRepository.save(resetToken);
            emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), rawToken);

        });
        // Always succeed silently to prevent email enumeration
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String tokenHash = TokenUtil.sha256Hex(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset link."));

        if (resetToken.getUsedAt() != null) {
            throw new BadRequestException("This password reset link has already been used.");
        }
        if (resetToken.getExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("This password reset link has expired.");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        resetToken.setUsedAt(Instant.now());
        passwordResetTokenRepository.invalidateActiveTokensForUser(user.getId(), Instant.now());

        userRepository.save(user);
        passwordResetTokenRepository.save(resetToken);
        log.info("Password reset completed for user id={}", user.getId());
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getCurrentUserInfo() {
        User user = currentUserService.getCurrentUser();
        return toAuthUserResponse(user);
    }

    private AuthUserResponse toAuthUserResponse(User user) {
        Set<String> roles = user.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toSet());
        boolean hasActivePlan = !studyPlanRepository
                .findByUserIdAndStatusOrderByCreatedAtDesc(user.getId(), StudyPlanStatus.ACTIVE)
                .isEmpty();
        boolean hasAnyPlan = !studyPlanRepository
                .findByUserIdOrderByCreatedAtDesc(user.getId())
                .isEmpty();
        return new AuthUserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.isEmailVerified(),
                user.getTimezone(),
                roles,
                hasActivePlan,
                hasAnyPlan,
                user.getCreatedAt()
        );
    }
}
