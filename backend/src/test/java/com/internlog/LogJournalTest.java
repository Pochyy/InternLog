package com.internlog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LogJournalTest extends IntegrationTestSupport {
    @Test
    void timeInAndOutUpdatesMetrics() throws Exception {
        String email = uniqueEmail("logs");
        String token = register(email);
        String start = pastWeek();
        configureProfile(token, start);
        createLog(token, LocalDate.parse(start).plusDays(1).toString());

        mockMvc.perform(auth(get("/api/logs/summary"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rendered_hours").value(8.0))
                .andExpect(jsonPath("$.data.completed_days").value(1));
    }

    @Test
    void invalidTimeLogReturns400() throws Exception {
        String token = register(uniqueEmail("invalidlog"));
        configureProfile(token, pastWeek());
        String body = objectMapper.writeValueAsString(Map.of(
                "log_date", LocalDate.parse(pastWeek()).plusDays(1).toString(),
                "time_in", "8:00",
                "break_minutes", 60));

        mockMvc.perform(auth(post("/api/logs/time-in"), token)
                        .contentType("application/json").content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherUserCannotChangeALog() throws Exception {
        String owner = register(uniqueEmail("owner"));
        String start = pastWeek();
        configureProfile(owner, start);
        String logId = createLog(owner, LocalDate.parse(start).plusDays(1).toString());

        String other = register(uniqueEmail("other"));
        String body = objectMapper.writeValueAsString(Map.of(
                "log_date", LocalDate.parse(start).plusDays(1).toString(),
                "time_in", "08:00",
                "time_out", "18:00",
                "break_minutes", 60));

        mockMvc.perform(auth(put("/api/logs/" + logId), other)
                        .contentType("application/json").content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void journalsSupportSearchAndRejectAnotherUser() throws Exception {
        String owner = register(uniqueEmail("journal"));
        String date = LocalDate.parse(pastWeek()).plusDays(1).toString();
        String journalId = createJournal(owner, date, "Investigated the integration timeout bug.");

        mockMvc.perform(auth(get("/api/journals?q=timeout"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.journals[0].journal_id").value(journalId));

        String other = register(uniqueEmail("journalother"));
        mockMvc.perform(auth(get("/api/journals/" + journalId), other))
                .andExpect(status().isNotFound());
    }

    @Test
    void journalsArePaginated() throws Exception {
        String token = register(uniqueEmail("journal-pages"));
        createJournal(token, pastWeek(), "First synthetic journal entry.");
        createJournal(token, LocalDate.parse(pastWeek()).plusDays(1).toString(), "Second synthetic journal entry.");
        mockMvc.perform(auth(get("/api/journals?limit=1&page=2"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.journals.length()").value(1))
                .andExpect(jsonPath("$.data.pagination.total").value(2));
    }

    @Test
    void logsArePaginated() throws Exception {
        String token = register(uniqueEmail("pages"));
        String start = pastWeek();
        configureProfile(token, start);
        createLog(token, LocalDate.parse(start).plusDays(1).toString());
        createLog(token, LocalDate.parse(start).plusDays(2).toString());

        mockMvc.perform(auth(get("/api/logs?limit=1&page=2"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.logs.length()").value(1))
                .andExpect(jsonPath("$.data.pagination.total").value(2))
                .andExpect(jsonPath("$.data.pagination.total_pages").value(2));
    }
}
