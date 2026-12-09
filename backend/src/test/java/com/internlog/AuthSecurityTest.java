package com.internlog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AuthSecurityTest extends IntegrationTestSupport {
    @Test
    void registerValidRequestReturns201() throws Exception {
        String email = uniqueEmail("valid");
        String body = objectMapper.writeValueAsString(Map.of(
                "full_name", "Valid Student",
                "email", email,
                "password", "Password123!",
                "confirm_password", "Password123!"));

        mockMvc.perform(post("/api/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.email").value(email));
    }

    @Test
    void registerInvalidRequestReturns400() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "full_name", "X",
                "email", "not-an-email",
                "password", "123",
                "confirm_password", "123"));

        mockMvc.perform(post("/api/auth/register").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void loginValidRequestReturns200() throws Exception {
        String email = uniqueEmail("login");
        register(email);
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email, "password", "Password123!"));

        mockMvc.perform(post("/api/auth/login").contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    void corsAllowsConfiguredOriginAndRejectsOthers() throws Exception {
        mockMvc.perform(get("/api/health").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(get("/api/health").header("Origin", "http://evil.example"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void unauthenticatedCoreEndpointReturns401() throws Exception {
        mockMvc.perform(get("/api/logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }
}
