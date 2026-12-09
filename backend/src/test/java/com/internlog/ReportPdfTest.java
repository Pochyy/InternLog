package com.internlog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class ReportPdfTest extends IntegrationTestSupport {
    @Test
    void weeklyReportSavesAndDownloadsRealPdf() throws Exception {
        String token = register(uniqueEmail("report"));
        String week = weekStart(today());
        configureProfile(token, week);
        createLog(token, LocalDate.parse(week).plusDays(1).toString());
        String reportId = saveReport(token, week, "Weekly summary for testing.");

        mockMvc.perform(auth(get("/api/reports/weeks"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weeks[0].has_saved_report").value(true));

        MvcResult result = mockMvc.perform(auth(get("/api/reports/weekly/" + reportId + "/pdf"), token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();

        byte[] pdf = result.getResponse().getContentAsByteArray();
        org.junit.jupiter.api.Assertions.assertTrue(pdf.length > 1500);
        org.junit.jupiter.api.Assertions.assertEquals("%PDF", new String(pdf, 0, 4));
    }

    @Test
    void anotherUserCannotDownloadTheReport() throws Exception {
        String owner = register(uniqueEmail("reportowner"));
        String week = weekStart(today());
        configureProfile(owner, week);
        createLog(owner, LocalDate.parse(week).plusDays(1).toString());
        String reportId = saveReport(owner, week, "Owner summary.");

        String other = register(uniqueEmail("reportother"));
        mockMvc.perform(auth(get("/api/reports/weekly/" + reportId + "/pdf"), other))
                .andExpect(status().isNotFound());
    }

    @Test
    void blankSummaryReturns400() throws Exception {
        String token = register(uniqueEmail("reportinvalid"));
        String week = weekStart(today());
        configureProfile(token, week);
        String body = objectMapper.writeValueAsString(Map.of(
                "week_start", week, "summary", "   "));

        mockMvc.perform(auth(post("/api/reports/weekly"), token)
                        .contentType("application/json").content(body))
                .andExpect(status().isBadRequest());
    }
}
