package com.internlog.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {
    private String timezone = "Asia/Manila";
    private boolean seedDemo = true;
    private Jwt jwt = new Jwt();
    private Cors cors = new Cors();
    private RateLimit rateLimit = new RateLimit();
    private Reminders reminders = new Reminders();
    private Gemini gemini = new Gemini();
    private Brevo brevo = new Brevo();
    private Google google = new Google();

    @Getter
    @Setter
    public static class Jwt {
        private String secret = "internlog_super_secret_jwt_key_2026_it342_sia";
        private long expiresHours = 24;
    }

    @Getter
    @Setter
    public static class Cors {
        private String origins = "http://localhost:5173,http://127.0.0.1:5173";
    }

    @Getter
    @Setter
    public static class RateLimit {
        private int globalMax = 1200;
        private int authMax = 100;
        private int windowSeconds = 900;
        private boolean disabled = false;
    }

    @Getter
    @Setter
    public static class Reminders {
        private boolean enabled = false;
        private int hour = 18;
        private String weeklyDay = "Friday";
        private String appBaseUrl = "http://localhost:5173";
    }

    @Getter
    @Setter
    public static class Gemini {
        private String apiKey = "";
        private String model = "gemini-3.5-flash-lite";
        private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
    }

    @Getter
    @Setter
    public static class Brevo {
        private String apiKey = "";
        private String senderEmail = "";
        private String senderName = "InternLog";
        private String baseUrl = "https://api.brevo.com/v3";
    }

    @Getter
    @Setter
    public static class Google {
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "";
        private String androidClientId = "";
        private String tokenUrl = "https://oauth2.googleapis.com/token";
        private String tokenInfoUrl = "https://oauth2.googleapis.com/tokeninfo";
    }
}
