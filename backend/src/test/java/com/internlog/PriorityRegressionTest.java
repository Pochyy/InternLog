package com.internlog;

import com.internlog.service.MetricsService;
import com.internlog.service.ReminderClaimService;
import com.internlog.service.EmailService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PriorityRegressionTest extends IntegrationTestSupport {
    @Autowired MetricsService metrics;
    @Autowired ReminderClaimService claims;
    @Autowired com.internlog.repo.PasswordResetTokenRepository resetTokens;

    @Test void verificationAndRecoveryArePrivateAndSingleUse() throws Exception {
        String email = uniqueEmail("recovery");
        String pending = registerPending(email);
        mockMvc.perform(auth(get("/api/logs"), pending)).andExpect(status().isForbidden());
        String token = verify(email, pending);
        mockMvc.perform(auth(get("/api/logs"), pending)).andExpect(status().isUnauthorized());
        var request = Map.of("email", email);
        String existing = mockMvc.perform(post("/api/auth/forgot-password").contentType("application/json")
                .content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String missing = mockMvc.perform(post("/api/auth/forgot-password").contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("email", uniqueEmail("missing"))))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(existing, missing);
        String code = mail.code(email, "RESET");
        assertNotNull(code);
        assertFalse(existing.contains(code));
        assertTrue(resetTokens.findByTokenHash(com.internlog.common.TokenHash.sha256(code)).isPresent());
        String body = objectMapper.writeValueAsString(Map.of("token", code, "new_password", "NewPassword123!", "confirm_password", "NewPassword123!"));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> reset = () -> mockMvc.perform(post("/api/auth/reset-password").contentType("application/json").content(body)).andReturn().getResponse().getStatus();
            var first = pool.submit(reset); var second = pool.submit(reset);
            assertEquals(java.util.Set.of(200,400), java.util.Set.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)));
        } finally { pool.shutdownNow(); }
        mockMvc.perform(auth(get("/api/logs"), token)).andExpect(status().isUnauthorized());
    }

    @Test void legacyPasswordProofAndEmailChangeKeepOriginalAccount() throws Exception {
        String email = uniqueEmail("legacy");
        String full = register(email);
        var user = users.findByEmailIgnoreCase(email).orElseThrow();
        String id = user.getUserId();
        user.setEmailVerified(null); user.setPasswordState(null); users.saveAndFlush(user);
        String response = mockMvc.perform(post("/api/auth/login").contentType("application/json").content(objectMapper.writeValueAsString(Map.of("email", email, "password", "Password123!"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.email_verified").value(false)).andReturn().getResponse().getContentAsString();
        String pending = objectMapper.readTree(response).path("data").path("token").asText();
        String newEmail = uniqueEmail("replacement");
        mockMvc.perform(auth(post("/api/auth/request-email-change"), pending).contentType("application/json").content(objectMapper.writeValueAsString(Map.of("email",newEmail)))).andExpect(status().isOk());
        assertEquals(email, users.findById(id).orElseThrow().getEmail());
        String code = mail.code(newEmail,"EMAIL_CHANGE");
        mockMvc.perform(auth(post("/api/auth/verify-email"), pending).contentType("application/json").content(objectMapper.writeValueAsString(Map.of("code",code))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.user_id").value(id));
        assertEquals(newEmail, users.findById(id).orElseThrow().getEmail());
        mockMvc.perform(auth(get("/api/logs"), full)).andExpect(status().isUnauthorized());
    }

    @Test void invalidCurrentPasswordDoesNotRevoke() throws Exception {
        String token = register(uniqueEmail("wrong-password"));
        mockMvc.perform(auth(put("/api/auth/change-password"),token).contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("current_password","wrong","new_password","NewPassword123!","confirm_password","NewPassword123!"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(get("/api/logs"),token)).andExpect(status().isOk());
    }

    @Test void concurrentTimeInOnlyCreatesOneActiveLog() throws Exception {
        String token = register(uniqueEmail("concurrency"));
        configureProfile(token,pastWeek());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        try {
            java.util.function.Function<String,Callable<Integer>> task = date -> () -> {
                ready.countDown(); assertTrue(ready.await(5,TimeUnit.SECONDS));
                return mockMvc.perform(auth(post("/api/logs/time-in"),token).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("log_date",date,"time_in","08:00","break_minutes",60))))
                        .andReturn().getResponse().getStatus();
            };
            var a = pool.submit(task.apply(pastWeek()));
            var b = pool.submit(task.apply(LocalDate.parse(pastWeek()).plusDays(1).toString()));
            assertEquals(java.util.Set.of(201,409), java.util.Set.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS)));
        } finally {pool.shutdownNow();}
    }

    @Test void forecastSkipsCompletedToday() {
        assertEquals("2026-12-28", metrics.computeEstimatedCompletionDate("2026-12-01",400,392,8,
            "Monday,Tuesday,Wednesday,Thursday,Friday","2026-12-25",true));
    }

    @Test void rejectsStartDateThatWouldInvalidateAttendance() throws Exception {
        String token = register(uniqueEmail("dates"));
        configureProfile(token,pastWeek());
        createLog(token,pastWeek());
        mockMvc.perform(auth(put("/api/profile"),token).contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("company_name","Test Company","required_hours",486,"start_date",today(),"working_days","Monday"))))
                .andExpect(status().isConflict());
    }

    @Test void staleReportCannotExportUntilReviewed() throws Exception {
        String token = register(uniqueEmail("report"));
        configureProfile(token,pastWeek());
        createLog(token,pastWeek());
        String originalRevision = reportRevision(token,pastWeek());
        String id = saveReport(token,pastWeek(),"Reviewed summary.");
        mockMvc.perform(auth(get("/api/reports/weekly/"+id+"/pdf"),token)).andExpect(status().isOk());
        createJournal(token,pastWeek(),"New source");
        mockMvc.perform(auth(get("/api/reports/weekly").param("week_start",pastWeek()),token)).andExpect(jsonPath("$.data.stale").value(true));
        mockMvc.perform(auth(get("/api/reports/weekly/"+id+"/pdf"),token)).andExpect(status().isConflict());
        mockMvc.perform(auth(put("/api/reports/weekly/"+id),token).contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("summary","Reviewed summary.","source_revision",originalRevision))))
                .andExpect(status().isConflict());
        String revision = reportRevision(token,pastWeek());
        mockMvc.perform(auth(put("/api/reports/weekly/"+id),token).contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("summary","Reviewed updated sources.","source_revision",revision))))
                .andExpect(status().isOk());
        mockMvc.perform(auth(get("/api/reports/weekly/"+id+"/pdf"),token)).andExpect(status().isOk());
    }

    @Test void reminderClaimAndRetryAreExclusive() throws Exception {
        String email = uniqueEmail("claim");
        register(email);
        String id = users.findByEmailIgnoreCase(email).orElseThrow().getUserId();
        Instant now = Instant.now();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var a = pool.submit(() -> claims.claim(id,"unlogged_day",today(),now));
            var b = pool.submit(() -> claims.claim(id,"unlogged_day",today(),now));
            var ca = a.get(20,TimeUnit.SECONDS); var cb = b.get(20,TimeUnit.SECONDS);
            assertTrue((ca == null) != (cb == null));
            var claim = ca != null ? ca : cb;
            claims.finish(id,claim,new EmailService.EmailResult(false,429,null,"rate limit"),now);
            assertNull(claims.claim(id,"unlogged_day",today(),now.plusSeconds(10)));
            var retry = claims.claim(id,"unlogged_day",today(),now.plusSeconds(901));
            assertNotNull(retry);
            claims.finish(id,retry,new EmailService.EmailResult(false,504,null,"timeout"),now.plusSeconds(902));
            assertNull(claims.claim(id,"unlogged_day",today(),now.plusSeconds(99999)));
        } finally {pool.shutdownNow();}
    }
    @Test void expiredAndLegacyResetCodesAreRejected() throws Exception {
        String email = uniqueEmail("expired");
        register(email);
        mockMvc.perform(post("/api/auth/forgot-password").contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("email",email)))).andExpect(status().isOk());
        String code = mail.code(email,"RESET");
        var record = resetTokens.findByTokenHash(com.internlog.common.TokenHash.sha256(code)).orElseThrow();
        record.setExpiresAt(Instant.now().minusSeconds(1).toString()); resetTokens.saveAndFlush(record);
        String body = objectMapper.writeValueAsString(Map.of("token",code,"new_password","NewPassword123!","confirm_password","NewPassword123!"));
        mockMvc.perform(post("/api/auth/reset-password").contentType("application/json").content(body)).andExpect(status().isBadRequest());
        record.setExpiresAt(Instant.now().plusSeconds(900).toString()); record.setPurpose(null); resetTokens.saveAndFlush(record);
        mockMvc.perform(post("/api/auth/reset-password").contentType("application/json").content(body)).andExpect(status().isBadRequest());
    }

    @Test void missingWeakJwtSecretRejected() {
        var properties = new com.internlog.config.AppProperties();
        assertThrows(IllegalStateException.class, () -> new com.internlog.config.JwtService(properties));
        properties.getJwt().setSecret("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        assertThrows(IllegalStateException.class, () -> new com.internlog.config.JwtService(properties));
        properties.getJwt().setSecret("synthetic-test-key-0123456789-ABCDEFG-not-for-use");
        assertNotNull(new com.internlog.config.JwtService(properties));
        assertFalse(properties.isSeedDemo());
    }
}