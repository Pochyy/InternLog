package com.internlog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

class GoogleAuthTest extends IntegrationTestSupport {
    private static final MockWebServer GOOGLE = new MockWebServer();

    static {
        try {
            GOOGLE.start();
        } catch (Exception error) {
            throw new IllegalStateException("Unable to start Google mock", error);
        }
    }

    @DynamicPropertySource
    static void googleProperties(DynamicPropertyRegistry registry) {
        registry.add("app.google.token-info-url", () -> GOOGLE.url("/tokeninfo").toString());
    }

    @AfterAll
    static void stopMock() throws Exception {
        GOOGLE.shutdown();
    }

    @org.springframework.beans.factory.annotation.Autowired
    com.internlog.config.JwtService jwt;

    @Test
    void enablingPasswordPreservesOriginalAuthenticationTime() throws Exception {
        String email = uniqueEmail("enable-password");
        String passwordSession = register(email);
        var user = users.findByEmailIgnoreCase(email).orElseThrow();
        user.setGoogleId("synthetic-enable-sub");
        user.setPasswordState("DISABLED");
        user = users.saveAndFlush(user);
        long started = System.currentTimeMillis() - 60_000L;
        String googleSession = jwt.generate(user, "google", started);
        String body = objectMapper.writeValueAsString(Map.of("password", "NewPassword123!"));
        String response = mockMvc.perform(auth(post("/api/auth/enable-password"), googleSession)
                .contentType("application/json").content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String next = objectMapper.readTree(response).path("data").path("token").asText();
        org.junit.jupiter.api.Assertions.assertEquals(started, ((Number) jwt.parse(next).get("auth_time")).longValue());
        mockMvc.perform(auth(get("/api/logs"), googleSession)).andExpect(status().isUnauthorized());
        mockMvc.perform(auth(get("/api/logs"), passwordSession)).andExpect(status().isUnauthorized());
        mockMvc.perform(auth(get("/api/logs"), next)).andExpect(status().isOk());
    }

    @Test
    void googleSignInCreatesSessionAndUser() throws Exception {
        GOOGLE.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""
                        {
                          "aud": "android-client-id",
                          "email": "google.student@example.com",
                          "email_verified": "true",
                          "sub": "google-subject-1",
                          "name": "Google Student",
                          "exp": 4102444800
                        }
                        """));

        String body = objectMapper.writeValueAsString(Map.of("id_token", "valid-google-token"));
        String response = mockMvc.perform(post("/api/auth/google")
                        .contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.email").value("google.student@example.com"))
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(response).path("data").path("token").asText();
        mockMvc.perform(get("/api/logs").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        token = verify("google.student@example.com", token);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value("google.student@example.com"));
    }
    @Test
    void matchingEmailDoesNotLinkUntilExplicitAuthenticatedRequest() throws Exception {
        String email = uniqueEmail("google-conflict");
        String token = register(email);
        String userId = users.findByEmailIgnoreCase(email).orElseThrow().getUserId();
        String googleBody = "{\"aud\":\"android-client-id\",\"email\":\"" + email
                + "\",\"email_verified\":true,\"sub\":\"linked-sub-2\",\"name\":\"Synthetic\",\"exp\":4102444800}";
        GOOGLE.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type","application/json").setBody(googleBody));
        String body = objectMapper.writeValueAsString(Map.of("id_token","synthetic-google-token"));
        mockMvc.perform(post("/api/auth/google").contentType("application/json").content(body))
                .andExpect(status().isConflict());
        org.junit.jupiter.api.Assertions.assertNull(users.findById(userId).orElseThrow().getGoogleId());
        GOOGLE.enqueue(new MockResponse().setResponseCode(200).setHeader("Content-Type","application/json").setBody(googleBody));
        mockMvc.perform(auth(post("/api/auth/google/link"), token).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.user_id").value(userId))
                .andExpect(jsonPath("$.data.user.google_linked").value(true));
        org.junit.jupiter.api.Assertions.assertEquals("linked-sub-2",users.findById(userId).orElseThrow().getGoogleId());
        mockMvc.perform(auth(get("/api/logs"),token)).andExpect(status().isUnauthorized());
    }
}
