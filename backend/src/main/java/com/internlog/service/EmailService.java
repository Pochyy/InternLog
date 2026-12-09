package com.internlog.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.internlog.config.AppProperties;
import com.internlog.config.HttpClientFactory;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClient;

@Service
public class EmailService {
    public record EmailResult(boolean ok, int statusCode, String messageId, String error) {
    }

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private final AppProperties properties;
    private final HttpClientFactory clients;

    public EmailService(AppProperties properties, HttpClientFactory clients) {
        this.properties = properties;
        this.clients = clients;
    }

    public EmailResult sendEmail(String to, String subject, String textContent, String htmlContent) {
        String recipient = to == null ? "" : to.trim();
        String emailSubject = subject == null ? "" : subject.trim();
        if (recipient.isEmpty() || emailSubject.isEmpty()) {
            return new EmailResult(false, 400, null, "Recipient and subject are required.");
        }

        AppProperties.Brevo brevo = properties.getBrevo();
        if (brevo.getApiKey() == null || brevo.getApiKey().isBlank()
                || brevo.getSenderEmail() == null || brevo.getSenderEmail().isBlank()) {
            return new EmailResult(false, 503, null, "Email notifications are not configured.");
        }

        try {
            RestClient client = clients.create(brevo.getBaseUrl());
            JsonNode response = client.post()
                    .uri("/smtp/email")
                    .header("api-key", brevo.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "sender", Map.of("name", brevo.getSenderName(), "email", brevo.getSenderEmail()),
                            "to", List.of(Map.of("email", recipient)),
                            "subject", emailSubject,
                            "textContent", textContent == null ? "" : textContent,
                            "htmlContent", htmlContent == null ? "" : htmlContent))
                    .retrieve()
                    .body(JsonNode.class);
            String messageId = response == null ? null : response.path("messageId").asText(null);
            log.info("Email accepted status=201 messageId={}", messageId);
            return new EmailResult(true, 201, messageId, null);
        } catch (RestClientResponseException error) {
            String body = error.getResponseBodyAsString();
            log.error("Brevo error status={} body={}", error.getStatusCode().value(),
                    body.length() > 500 ? body.substring(0, 500) : body);
            return new EmailResult(false, 502, null, "The email provider rejected the message.");
        } catch (ResourceAccessException error) {
            boolean timeout = error.getCause() instanceof SocketTimeoutException
                    || String.valueOf(error.getMessage()).toLowerCase().contains("timed out");
            log.error("Brevo network error: {}", error.getMessage());
            return timeout
                    ? new EmailResult(false, 504, null, "The email provider timed out.")
                    : new EmailResult(false, 502, null, "Unable to reach the email provider.");
        } catch (Exception error) {
            log.error("Brevo unexpected error: {}", error.getMessage());
            return new EmailResult(false, 502, null, "Unable to reach the email provider.");
        }
    }
}
