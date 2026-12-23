
package com.studysprint.ai.service;

import com.studysprint.ai.config.AppProperties;
import com.studysprint.ai.dto.auth.LoginRequest;
import com.studysprint.ai.dto.auth.RegisterRequest;
import com.studysprint.ai.dto.auth.ResetPasswordRequest;
import com.studysprint.ai.entity.Role;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.enums.RoleName;
import com.studysprint.ai.exception.ConflictException;
import com.studysprint.ai.repository.PasswordResetTokenRepository;
import com.studysprint.ai.repository.RoleRepository;
import com.studysprint.ai.repository.StudyPlanRepository;
import com.studysprint.ai.repository.UserRepository;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private StudyPlanRepository studyPlanRepository;
    @Mock private EmailService emailService;
    @Mock private CurrentUserService currentUserService;

    private PasswordEncoder passwordEncoder;
    private JwtTokenProvider jwtTokenProvider;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);

        AppProperties props = new AppProperties();
        props.getJwt().setSecret(
                "dGhpc2lzYXRlc3RzZWNyZXRrZXlmb3JzdHVkeXNwcmludGFpYmFja2VuZDIwMjZzdHJvbmc="
        );
        props.getJwt().setExpirationMs(3600000);

        jwtTokenProvider = new JwtTokenProvider(props);
        jwtTokenProvider.init();

        authService = new AuthService(
                userRepository,
                roleRepository,
                passwordResetTokenRepository,
                studyPlanRepository,
                passwordEncoder,
                jwtTokenProvider,
                emailService,
                currentUserService,
                props
        );
    }

    @Test
    void userCanLoginAndReceiveValidJwt() {
        UUID userId = UUID.randomUUID();

        User user = User.builder()
                .id(userId)
                .fullName("Meera")
                .email("meera@example.com")
                .passwordHash(passwordEncoder.encode("Strong@123"))
                .emailVerified(true)
                .active(true)
                .timezone("Asia/Kolkata")
                .roles(Set.of(
                        Role.builder()
                                .name(RoleName.ROLE_STUDENT)
                                .build()
                ))
                .build();

        when(userRepository.findByEmailIgnoreCase("meera@example.com"))
                .thenReturn(Optional.of(user));

        when(studyPlanRepository.findByUserIdAndStatusOrderByCreatedAtDesc(eq(userId), any()))
                .thenReturn(List.of());

        when(studyPlanRepository.findByUserIdOrderByCreatedAtDesc(userId))
                .thenReturn(List.of());

        AuthService.LoginResult result = authService.login(
                new LoginRequest("meera@example.com", "Strong@123")
        );

        assertThat(result.jwt()).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(result.jwt())).isTrue();
        assertThat(jwtTokenProvider.getUserIdFromToken(result.jwt())).isEqualTo(userId);
        assertThat(result.user().email()).isEqualTo("meera@example.com");
    }

    @Test
    void wrongPasswordRejected() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("test@example.com")
                .passwordHash(passwordEncoder.encode("Strong@123"))
                .emailVerified(true)
                .active(true)
                .build();

        when(userRepository.findByEmailIgnoreCase("test@example.com"))
                .thenReturn(Optional.of(user));

        assertThatThrownBy(() ->
                authService.login(
                        new LoginRequest("test@example.com", "Wrong@999")
                )
        ).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void registerCreatesVerifiedUserWithoutVerificationEmail() {
        when(userRepository.existsByEmailIgnoreCase("new@example.com"))
                .thenReturn(false);

        when(roleRepository.findByName(RoleName.ROLE_STUDENT))
                .thenReturn(Optional.of(
                        Role.builder()
                                .id(UUID.randomUUID())
                                .name(RoleName.ROLE_STUDENT)
                                .build()
                ));

        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User user = inv.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        authService.register(
                new RegisterRequest(
                        "New Student",
                        "new@example.com",
                        "Strong@123",
                        "Asia/Kolkata"
                )
        );

        verify(userRepository).save(argThat(user ->
                user.isEmailVerified()
        ));

        verify(emailService, never()).sendVerificationEmail(
                anyString(),
                anyString(),
                anyString()
        );
    }

    @Test
    void duplicateEmailRejected() {
        when(userRepository.existsByEmailIgnoreCase("dup@example.com"))
                .thenReturn(true);

        assertThatThrownBy(() ->
                authService.register(
                        new RegisterRequest(
                                "Dup",
                                "dup@example.com",
                                "Strong@123",
                                "UTC"
                        )
                )
        ).isInstanceOf(ConflictException.class);
    }

    @Test
    void resetPasswordInvalidatesTokenAndUpdatesHash() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("reset@example.com")
                .passwordHash(passwordEncoder.encode("Old@12345"))
                .build();

        String raw = "valid-reset";

        com.studysprint.ai.entity.PasswordResetToken resetToken =
                com.studysprint.ai.entity.PasswordResetToken.builder()
                        .user(user)
                        .tokenHash(
                                com.studysprint.ai.util.TokenUtil.sha256Hex(raw)
                        )
                        .expiresAt(
                                java.time.Instant.now().plus(
                                        15,
                                        java.time.temporal.ChronoUnit.MINUTES
                                )
                        )
                        .build();

        when(passwordResetTokenRepository.findByTokenHashWithUser(resetToken.getTokenHash()))
                .thenReturn(Optional.of(resetToken));

        authService.resetPassword(
                new ResetPasswordRequest(raw, "NewStrong@123")
        );

        assertThat(
                passwordEncoder.matches("NewStrong@123", user.getPasswordHash())
        ).isTrue();

        assertThat(resetToken.getUsedAt()).isNotNull();
    }
}
