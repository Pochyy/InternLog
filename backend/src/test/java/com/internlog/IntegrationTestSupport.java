package com.internlog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.internlog.repo.DailyTimeLogRepository;
import com.internlog.repo.JournalEntryRepository;
import com.internlog.repo.NotificationLogRepository;
import com.internlog.repo.OjtProfileRepository;
import com.internlog.repo.WeeklyReportRepository;
import com.internlog.repo.UserRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {"spring.config.import=", "spring.datasource.url=jdbc:h2:mem:internlog-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop", "app.seed-demo=false", "app.reminders.enabled=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import(IntegrationTestSupport.MailCapture.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public abstract class IntegrationTestSupport {
    @org.springframework.boot.test.context.TestConfiguration
    public static class MailCapture {
        private final java.util.Map<String, String> codes = new java.util.concurrent.ConcurrentHashMap<>();
        @org.springframework.transaction.event.TransactionalEventListener
        public void delivered(com.internlog.service.AccountMailService.Delivery event) {
            codes.put(event.email() + ":" + event.purpose(), event.code());
        }
        public String code(String email, String purpose) { return codes.get(email + ":" + purpose); }
    }
    @Autowired protected MailCapture mail;
    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected UserRepository users;

    @Autowired
    protected OjtProfileRepository profiles;

    @Autowired
    protected DailyTimeLogRepository logs;

    @Autowired
    protected JournalEntryRepository journals;

    @Autowired
    protected WeeklyReportRepository reports;

    @Autowired
    protected NotificationLogRepository notifications;

    protected String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.edu.ph";
    }

    protected String registerPending(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "full_name", "Test Student",
                "email", email,
                "password", "Password123!",
                "confirm_password", "Password123!"));
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return json.path("data").path("token").asText();
    }

    protected String verify(String email, String pending) throws Exception {
        String code = mail.code(email, "VERIFY");
        org.junit.jupiter.api.Assertions.assertNotNull(code);
        String response = mockMvc.perform(auth(post("/api/auth/verify-email"), pending)
                .contentType("application/json").content(objectMapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("token").asText();
    }

    protected String register(String email) throws Exception { return verify(email, registerPending(email)); }

    protected void configureProfile(String token, String startDate) throws Exception {
        configureProfile(token, startDate, "Monday,Tuesday,Wednesday,Thursday,Friday");
    }

    protected void configureProfile(String token, String startDate, String workingDays) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "company_name", "Test Company",
                "required_hours", 486,
                "start_date", startDate,
                "working_days", workingDays));
        mockMvc.perform(put("/api/profile")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isOk());
    }

    protected String createLog(String token, String date) throws Exception {
        String inBody = objectMapper.writeValueAsString(Map.of(
                "log_date", date, "time_in", "08:00", "break_minutes", 60));
        String inResponse = mockMvc.perform(post("/api/logs/time-in")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(inBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String logId = objectMapper.readTree(inResponse).path("data").path("log").path("log_id").asText();

        String outBody = objectMapper.writeValueAsString(Map.of("time_out", "17:00"));
        mockMvc.perform(put("/api/logs/" + logId + "/time-out")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(outBody))
                .andExpect(status().isOk());
        return logId;
    }

    protected String createJournal(String token, String date, String rawNotes) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "entry_date", date,
                "raw_notes", rawNotes));
        String response = mockMvc.perform(post("/api/journals")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("journal").path("journal_id").asText();
    }

    protected String saveReport(String token, String weekStart, String summary) throws Exception {
        String revision = reportRevision(token, weekStart);
        String body = objectMapper.writeValueAsString(Map.of(
                "week_start", weekStart,
                "summary", summary, "source_revision", revision));
        String response = mockMvc.perform(post("/api/reports/weekly")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("report").path("report_id").asText();
    }

    protected String reportRevision(String token, String weekStart) throws Exception {
        String response = mockMvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/reports/weekly").param("week_start", weekStart), token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("source_revision").asText();
    }

    protected String pastWeek() { return weekStart(LocalDate.parse(today()).minusDays(7).toString()); }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    protected String today() {
        return LocalDate.now(ZoneId.of("Asia/Manila")).toString();
    }

    protected String weekStart(String date) {
        return LocalDate.parse(date)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
    }
}
