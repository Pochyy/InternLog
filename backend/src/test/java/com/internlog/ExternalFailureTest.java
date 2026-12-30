package com.internlog;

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

@org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
class ExternalFailureTest extends IntegrationTestSupport {
    private static final MockWebServer GEMINI = new MockWebServer();

    static {
        try {
            GEMINI.start();
        } catch (Exception error) {
            throw new IllegalStateException("Unable to start Gemini mock", error);
        }
    }

    @DynamicPropertySource
    static void geminiProperties(DynamicPropertyRegistry registry) {
        registry.add("app.gemini.base-url", () -> GEMINI.url("/").toString());
        registry.add("app.gemini.api-key", () -> "test-key");
        registry.add("app.google.token-info-url", () -> GEMINI.url("/tokeninfo").toString());
    }

    @AfterAll
    static void stopMock() throws Exception {
        GEMINI.shutdown();
    }

    @Test
    void googleVerificationFailureReturnsControlledError() throws Exception {
        GEMINI.enqueue(new MockResponse()
                .setResponseCode(500)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"error\":\"provider down\"}"));

        String body = objectMapper.writeValueAsString(Map.of("id_token", "test-token"));
        mockMvc.perform(post("/api/auth/google")
                        .contentType("application/json").content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
        org.junit.jupiter.api.Assertions.assertNotNull(GEMINI.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS));
    }

    @Test
    void geminiFailureReturns502WithoutCrashing(org.springframework.boot.test.system.CapturedOutput output) throws Exception {
        GEMINI.enqueue(new MockResponse()
                .setResponseCode(500)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"error\":\"SYNTHETIC_PRIVATE_PROVIDER_PAYLOAD\"}"));

        String token = register(uniqueEmail("gemini"));
        String body = objectMapper.writeValueAsString(Map.of(
                "raw_notes", "Worked on the integration and documented the timeout behavior."));

        mockMvc.perform(post("/api/journals/ai-polish")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("returned an error")));
        var sent = GEMINI.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS);
        org.junit.jupiter.api.Assertions.assertNotNull(sent);
        org.junit.jupiter.api.Assertions.assertNull(sent.getRequestUrl().queryParameter("key"));
        org.junit.jupiter.api.Assertions.assertEquals("test-key", sent.getHeader("x-goog-api-key"));
        org.junit.jupiter.api.Assertions.assertFalse(output.getAll().contains("SYNTHETIC_PRIVATE_PROVIDER_PAYLOAD"));
    }
}
