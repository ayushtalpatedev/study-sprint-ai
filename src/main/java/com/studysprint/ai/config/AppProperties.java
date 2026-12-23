package com.studysprint.ai.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {

    private String baseUrl = "http://localhost:8080";
    private String frontendUrl = "http://localhost:5173";
    private Cors cors = new Cors();
    private Jwt jwt = new Jwt();
    private Mail mail = new Mail();
    private Tokens tokens = new Tokens();
    private Streak streak = new Streak();
    private Ai ai = new Ai();
    private RateLimit rateLimit = new RateLimit();

    @Getter
    @Setter
    public static class Cors {
        private String allowedOrigins = "http://localhost:5173";
    }

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long expirationMs = 86_400_000L;
        private String cookieName = "STUDYSPRINT_TOKEN";
        private boolean cookieSecure = false;
        private String cookieSameSite = "Lax";
    }

    @Getter
    @Setter
    public static class Mail {
        private String from = "no-reply@studysprint.ai";
        private boolean enabled = true;
    }

    @Getter
    @Setter
    public static class Tokens {
        private int emailVerificationHours = 24;
        private int passwordResetMinutes = 30;
    }

    @Getter
    @Setter
    public static class Streak {
        private int minStudyMinutes = 25;
    }

    @Getter
    @Setter
    public static class Ai {
        private int maxRetries = 2;
        private String model = "gemini-2.5-flash";
    }

    @Getter
    @Setter
    public static class RateLimit {
        private int authRequestsPerMinute = 20;
        private int aiRequestsPerMinute = 10;
    }
}
