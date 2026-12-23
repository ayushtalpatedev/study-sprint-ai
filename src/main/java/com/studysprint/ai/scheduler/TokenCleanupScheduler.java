package com.studysprint.ai.scheduler;

import com.studysprint.ai.repository.EmailVerificationTokenRepository;
import com.studysprint.ai.repository.PasswordResetTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class TokenCleanupScheduler {

    private final EmailVerificationTokenRepository verificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanupExpiredTokens() {
        Instant cutoff = Instant.now().minus(1, ChronoUnit.DAYS);
        int deletedVerification = verificationTokenRepository.deleteExpiredOrUsed(cutoff);
        int deletedResets = passwordResetTokenRepository.deleteExpiredOrUsed(cutoff);
        log.info("Token cleanup complete: removed {} verification and {} reset tokens", deletedVerification, deletedResets);
    }
}
