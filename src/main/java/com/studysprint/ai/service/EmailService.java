package com.studysprint.ai.service;

import com.studysprint.ai.config.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppProperties appProperties;

    @Async
    public void sendVerificationEmail(String toEmail, String fullName, String rawToken) {
        String verifyUrl = appProperties.getFrontendUrl() + "/verify-email?token=" + rawToken;
        String safeName = HtmlUtils.htmlEscape(fullName);
        String html = buildTemplate(
                "Verify your StudySprint AI account",
                "Welcome aboard, " + safeName + "!",
                "Thanks for joining StudySprint AI. Confirm your email address to activate your account and build your first AI-powered study roadmap.",
                "Verify Email Address",
                verifyUrl,
                "This verification link expires in " + appProperties.getTokens().getEmailVerificationHours() + " hours. If you did not create this account, you can safely ignore this email."
        );
        sendEmail(toEmail, "Verify your StudySprint AI email", html, verifyUrl);
    }

    @Async
    public void sendRegistrationSuccessEmail(String toEmail, String fullName) {
        String loginUrl = appProperties.getFrontendUrl() + "/login";
        String safeName = HtmlUtils.htmlEscape(fullName);
        String html = buildTemplate(
                "Your StudySprint AI account is verified",
                "You're all set, " + safeName + "!",
                "Your email has been verified. Sign in now to configure your study profile, set weekly availability, and generate your personalized roadmap with Gemini AI.",
                "Open StudySprint AI",
                loginUrl,
                "Plan Smarter. Study Consistently. Achieve More."
        );
        sendEmail(toEmail, "Welcome to StudySprint AI", html, loginUrl);
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String fullName, String rawToken) {
        String resetUrl = appProperties.getFrontendUrl() + "/reset-password?token=" + rawToken;
        String safeName = HtmlUtils.htmlEscape(fullName);
        String html = buildTemplate(
                "Reset your password",
                "Password reset request for " + safeName,
                "We received a request to reset the password for your StudySprint AI account. Click the button below to choose a new password.",
                "Reset Password",
                resetUrl,
                "This link is single-use and expires in " + appProperties.getTokens().getPasswordResetMinutes() + " minutes. If you didn't request a password reset, please ignore this email."
        );
        sendEmail(toEmail, "Reset your StudySprint AI password", html, resetUrl);
    }

    @Async
    public void sendWeeklyProgressEmail(String toEmail, String fullName, int completedTasks, int studyMinutes, int currentStreak) {
        String dashboardUrl = appProperties.getFrontendUrl() + "/analytics";
        String safeName = HtmlUtils.htmlEscape(fullName);
        String body = String.format(
                "Here is your StudySprint AI progress snapshot:<br/><br/>"
                + "<strong>Tasks Completed:</strong> %d<br/>"
                + "<strong>Study Time:</strong> %.1f hours<br/>"
                + "<strong>Current Streak:</strong> %d days<br/><br/>"
                + "Keep showing up consistently to hit your target deadline.",
                completedTasks, studyMinutes / 60.0, currentStreak
        );
        String html = buildTemplate(
                "Your weekly study recap",
                "Great work this week, " + safeName + "!",
                body,
                "View Full Analytics",
                dashboardUrl,
                "Plan Smarter. Study Consistently. Achieve More."
        );
        sendEmail(toEmail, "Your StudySprint AI Weekly Progress Report", html, dashboardUrl);
    }

    private void sendEmail(String to, String subject, String htmlContent, String fallbackUrlLog) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (!appProperties.getMail().isEnabled() || sender == null) {
            log.info("[MAIL DISABLED] Would send '{}' to {} | action URL: {}", subject, to, fallbackUrlLog);
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(appProperties.getMail().getFrom());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            sender.send(message);
            log.info("Email sent '{}' to {}", subject, to);
        } catch (MessagingException | RuntimeException ex) {
            log.error("Failed to send email '{}' to {}: {}", subject, to, ex.getMessage());
        }
    }

    private String buildTemplate(String preheader, String heading, String bodyHtml, String ctaLabel, String ctaUrl, String footerNote) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"></head>
                <body style="margin:0;padding:0;background-color:#f4f5f7;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#111827;">
                  <div style="display:none;max-height:0;overflow:hidden;">%s</div>
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:560px;background:#ffffff;border-radius:14px;overflow:hidden;border:1px solid #e5e7eb;">
                          <tr>
                            <td style="padding:24px 32px;background:#0f172a;color:#ffffff;">
                              <span style="font-size:20px;font-weight:700;letter-spacing:-0.02em;">StudySprint <span style="color:#818cf8;">AI</span></span>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:32px;">
                              <h1 style="margin:0 0 14px;font-size:22px;font-weight:700;color:#0f172a;">%s</h1>
                              <p style="margin:0 0 24px;font-size:15px;line-height:1.6;color:#374151;">%s</p>
                              <a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#ffffff;text-decoration:none;font-weight:600;font-size:14px;border-radius:8px;">%s</a>
                              <p style="margin:24px 0 0;font-size:12px;line-height:1.5;color:#6b7280;word-break:break-all;">Or open this link directly:<br/><a href="%s" style="color:#4f46e5;">%s</a></p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:18px 32px;background:#f9fafb;border-top:1px solid #e5e7eb;font-size:12px;color:#6b7280;">%s</td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(preheader, heading, bodyHtml, ctaUrl, ctaLabel, ctaUrl, ctaUrl, footerNote);
    }
}
