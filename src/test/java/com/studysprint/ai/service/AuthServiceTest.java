package com.studysprint.ai.service;

import com.studysprint.ai.config.AppProperties;
import com.studysprint.ai.dto.auth.LoginRequest;
import com.studysprint.ai.dto.auth.RegisterRequest;
import com.studysprint.ai.dto.auth.ResetPasswordRequest;
import com.studysprint.ai.entity.EmailVerificationToken;
import com.studysprint.ai.entity.PasswordResetToken;
import com.studysprint.ai.entity.Role;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.enums.RoleName;
import com.studysprint.ai.exception.BadRequestException;
import com.studysprint.ai.exception.ConflictException;
import com.studysprint.ai.exception.ForbiddenException;
import com.studysprint.ai.repository.*;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.security.JwtTokenProvider;
import com.studysprint.ai.util.TokenUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
    @Mock private EmailVerificationTokenRepository verificationTokenRepository;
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
        props.getJwt().setSecret("dGhpc2lzYXRlc3RzZWNyZXRrZXlmb3JzdHVkeXNwcmludGFpYmFja2VuZDIwMjZzdHJvbmc=");
        props.getJwt().setExpirationMs(3600000);
        jwtTokenProvider = new JwtTokenProvider(props);
        jwtTokenProvider.init();

        authService = new AuthService(
                userRepository, roleRepository, verificationTokenRepository,
                passwordResetTokenRepository, studyPlanRepository, passwordEncoder,
                jwtTokenProvider, emailService, currentUserService, props
        );
    }

    @Test
    void unverifiedUserCannotLogin() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .fullName("Aarav")
                .email("aarav@example.com")
                .passwordHash(passwordEncoder.encode("Strong@123"))
                .emailVerified(false)
                .active(true)
                .roles(Set.of(Role.builder().name(RoleName.ROLE_STUDENT).build()))
                .build();
        when(userRepository.findByEmailIgnoreCase("aarav@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("aarav@example.com", "Strong@123")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("verify your email");
    }

    @Test
    void verifiedUserCanLoginAndReceiveValidJwt() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(userId)
                .fullName("Meera")
                .email("meera@example.com")
                .passwordHash(passwordEncoder.encode("Strong@123"))
                .emailVerified(true)
                .active(true)
                .timezone("Asia/Kolkata")
                .roles(Set.of(Role.builder().name(RoleName.ROLE_STUDENT).build()))
                .build();
        when(userRepository.findByEmailIgnoreCase("meera@example.com")).thenReturn(Optional.of(user));
        when(studyPlanRepository.findByUserIdAndStatusOrderByCreatedAtDesc(eq(userId), any())).thenReturn(List.of());
        when(studyPlanRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(List.of());

        AuthService.LoginResult result = authService.login(new LoginRequest("meera@example.com", "Strong@123"));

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
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("test@example.com", "Wrong@999")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void registerHashesPasswordAndStoresHashedToken() {
        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_STUDENT))
                .thenReturn(Optional.of(Role.builder().id(UUID.randomUUID()).name(RoleName.ROLE_STUDENT).build()));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        authService.register(new RegisterRequest("New Student", "new@example.com", "Strong@123", "Asia/Kolkata"));

        ArgumentCaptor<EmailVerificationToken> tokenCap = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(verificationTokenRepository).save(tokenCap.capture());
        ArgumentCaptor<String> rawTokenCap = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(eq("new@example.com"), eq("New Student"), rawTokenCap.capture());

        String raw = rawTokenCap.getValue();
        assertThat(tokenCap.getValue().getTokenHash()).isNotEqualTo(raw);
        assertThat(tokenCap.getValue().getTokenHash()).isEqualTo(TokenUtil.sha256Hex(raw));
    }

    @Test
    void duplicateEmailRejected() {
        when(userRepository.existsByEmailIgnoreCase("dup@example.com")).thenReturn(true);
        assertThatThrownBy(() -> authService.register(new RegisterRequest("Dup", "dup@example.com", "Strong@123", "UTC")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void expiredVerificationTokenRejected() {
        User user = User.builder().id(UUID.randomUUID()).email("u@example.com").build();
        String raw = "expired-token";
        EmailVerificationToken token = EmailVerificationToken.builder()
                .user(user)
                .tokenHash(TokenUtil.sha256Hex(raw))
                .expiresAt(Instant.now().minus(1, ChronoUnit.HOURS))
                .build();
        when(verificationTokenRepository.findByTokenHashWithUser(token.getTokenHash())).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> authService.verifyEmail(raw))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void resetPasswordInvalidatesTokenAndUpdatesHash() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("reset@example.com")
                .passwordHash(passwordEncoder.encode("Old@12345"))
                .build();
        String raw = "valid-reset";
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(TokenUtil.sha256Hex(raw))
                .expiresAt(Instant.now().plus(15, ChronoUnit.MINUTES))
                .build();
        when(passwordResetTokenRepository.findByTokenHashWithUser(resetToken.getTokenHash()))
                .thenReturn(Optional.of(resetToken));

        authService.resetPassword(new ResetPasswordRequest(raw, "NewStrong@123"));

        assertThat(passwordEncoder.matches("NewStrong@123", user.getPasswordHash())).isTrue();
        assertThat(resetToken.getUsedAt()).isNotNull();
    }
}
