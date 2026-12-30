package com.internlog.service;

import com.internlog.config.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.slf4j.LoggerFactory;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.*;

@Service
@org.springframework.context.annotation.Profile("!test")
public class AccountMailService {
    // The raw code exists only in memory, never in the database or API response.
    public record Delivery(String email, String purpose, String code) {
        @Override public String toString() { return "Account mail (redacted)"; }
    }
    private final EmailService email;
    private final AppProperties properties;
    private final ExecutorService executor = new ThreadPoolExecutor(1, 2, 30L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64), r -> { Thread t = new Thread(r, "account-mail"); t.setDaemon(true); return t; });
    public AccountMailService(EmailService email, AppProperties properties) {
        this.email = email;
        this.properties = properties;
    }

    @TransactionalEventListener
    public void afterCommit(Delivery delivery) {
        try {
            executor.execute(() -> {
                try {
                    String base = properties.getReminders().getAppBaseUrl().replaceAll("/+$", "");
                    boolean reset = "RESET".equals(delivery.purpose());
                    String text = "Your InternLog " + (reset ? "password recovery" : "email verification")
                            + " code (valid for 15 minutes):\n" + delivery.code()
                            + "\nOpen " + base + (reset ? "/reset-password" : "/verify-email")
                            + " and enter the code. If you did not request this, ignore this email.";
                    EmailService.EmailResult result = email.sendEmail(delivery.email(),
                            reset ? "InternLog password recovery" : "InternLog email verification", text, null);
                    if (!result.ok()) LoggerFactory.getLogger(getClass()).warn("Account mail not accepted; user may request a new code.");
                } catch (RuntimeException ex) {
                    LoggerFactory.getLogger(getClass()).warn("Account mail failed; no credentials logged.");
                }
            });
        } catch (RejectedExecutionException ex) {
            LoggerFactory.getLogger(getClass()).warn("Account mail queue full; user may request a new code.");
        }
    }

    @PreDestroy public void stop() { executor.shutdownNow(); }
}