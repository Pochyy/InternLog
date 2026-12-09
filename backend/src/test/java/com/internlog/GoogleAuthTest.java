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
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value("google.student@example.com"));
    }
}
