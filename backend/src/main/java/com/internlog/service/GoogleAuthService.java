package com.internlog.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.internlog.common.ApiException;
import com.internlog.config.AppProperties;
import com.internlog.config.HttpClientFactory;
import com.internlog.config.JwtService;
import java.net.SocketTimeoutException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Service
public class GoogleAuthService {
    public record GoogleProfile(String sub, String email, String name, String picture) {
    }

    private static final Logger log = LoggerFactory.getLogger(GoogleAuthService.class);
    private final AppProperties properties;
    private final HttpClientFactory clients;
    private final JwtService jwtService;

    public GoogleAuthService(AppProperties properties, HttpClientFactory clients, JwtService jwtService) {
        this.properties = properties;
        this.clients = clients;
        this.jwtService = jwtService;
    }

    public boolean isGoogleConfigured() {
        AppProperties.Google google = properties.getGoogle();
        return notBlank(google.getClientId()) && notBlank(google.getClientSecret())
                && notBlank(google.getRedirectUri());
    }

    public boolean isAndroidGoogleConfigured() {
        return notBlank(properties.getGoogle().getAndroidClientId());
    }

    public String createState() {
        return jwtService.createState();
    }

    public void verifyState(String state) {
        try {
            jwtService.verifyState(state);
        } catch (Exception error) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Invalid or expired Google sign-in state. Please try again.");
        }
    }

    public String buildAuthUrl(String state) {
        AppProperties.Google google = properties.getGoogle();
        String params = "client_id=" + encode(google.getClientId())
                + "&redirect_uri=" + encode(google.getRedirectUri())
                + "&response_type=code"
                + "&scope=" + encode("openid email profile")
                + "&access_type=online"
                + "&prompt=select_account"
                + "&include_granted_scopes=true"
                + (state == null || state.isBlank() ? "" : "&state=" + encode(state));
        return "https://accounts.google.com/o/oauth2/v2/auth?" + params;
    }

    public String exchangeCodeForIdToken(String code) {
        AppProperties.Google google = properties.getGoogle();
        RestClient client = clients.create("");
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", google.getClientId());
        form.add("client_secret", google.getClientSecret());
        form.add("code", code);
        form.add("redirect_uri", google.getRedirectUri());
        form.add("grant_type", "authorization_code");

        try {
            JsonNode response = client.post()
                    .uri(google.getTokenUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);
            String idToken = response == null ? null : response.path("id_token").asText(null);
            if (idToken == null || idToken.isBlank()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED,
                        "Google sign-in did not return an identity token. Please try again.");
            }
            return idToken;
        } catch (RestClientResponseException error) {
            log.error("Google token exchange failed status={}", error.getStatusCode().value());
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Google authorization could not be completed. Please try again.");
        } catch (ResourceAccessException error) {
            log.error("Google token exchange network error: {}", error.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Unable to reach Google sign-in. Please try again.");
        } catch (ApiException error) {
            throw error;
        } catch (Exception error) {
            log.error("Google token exchange error: {}", error.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Unable to reach Google sign-in. Please try again.");
        }
    }

    public GoogleProfile verifyIdToken(String idToken, java.util.List<String> allowedAudiences) {
        AppProperties.Google google = properties.getGoogle();
        RestClient client = clients.create("");
        String url = google.getTokenInfoUrl() + "?id_token=" + encode(idToken);

        try {
            JsonNode data = client.get().uri(url).retrieve().body(JsonNode.class);
            if (data == null) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Google credential. Please try again.");
            }
            String audience = data.path("aud").asText("");
            if (!allowedAudiences.contains(audience)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Google credential. Please try again.");
            }
            boolean verified = data.path("email_verified").asBoolean(false)
                    || "true".equals(data.path("email_verified").asText());
            if (!verified) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Your Google email address is not verified.");
            }
            String email = data.path("email").asText("").trim().toLowerCase();
            String sub = data.path("sub").asText("");
            long exp = data.path("exp").asLong(0);
            if (email.isEmpty() || sub.isEmpty() || exp * 1000L <= System.currentTimeMillis()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Google credential. Please try again.");
            }
            return new GoogleProfile(sub, email, data.path("name").asText(""),
                    data.path("picture").asText(""));
        } catch (RestClientResponseException error) {
            log.error("Google tokeninfo rejected credential status={}", error.getStatusCode().value());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Google credential. Please try again.");
        } catch (ResourceAccessException error) {
            log.error("Google tokeninfo network error: {}", error.getMessage());
            boolean timeout = error.getCause() instanceof SocketTimeoutException;
            throw new ApiException(timeout ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY,
                    "Unable to verify the Google credential. Please try again.");
        } catch (ApiException error) {
            throw error;
        } catch (Exception error) {
            log.error("Google tokeninfo error: {}", error.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Unable to verify the Google credential. Please try again.");
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
