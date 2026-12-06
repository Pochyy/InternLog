package com.internlog.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.internlog.app.data.DailyRowDto
import com.internlog.app.data.SavedReportDto
import com.internlog.app.data.WeeklyDetailDto
import com.internlog.app.ui.reports.ReportDetailActions
import com.internlog.app.ui.reports.ReportDetailContent
import com.internlog.app.ui.reports.ReportDetailUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReportDetailScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun detail(saved: SavedReportDto?) = WeeklyDetailDto(
        weekNumber = 1,
        weekStart = "2026-11-02",
        weekEnd = "2026-11-08",
        totalMinutes = 960,
        totalHours = 16.0,
        dailyRows = listOf(
            DailyRowDto(
                date = "2026-11-03",
                day = "Tuesday",
                timeIn = "08:00",
                timeOut = "17:00",
                breakMinutes = 60,
                hours = 8.0,
                status = "completed"
            )
        ),
        savedReport = saved
    )

    @Test
    fun summaryIsEditableAndSaveFires() {
        var saveCalls = 0
        var summaryValue = "Initial summary"

        composeRule.setContent {
            var state by remember {
                mutableStateOf(
                    ReportDetailUiState(
                        isLoading = false,
                        weekStart = "2026-11-02",
                        detail = detail(null),
                        summary = "Initial summary"
                    )
                )
            }

            ReportDetailContent(
                state = state,
                actions = ReportDetailActions(
                    onSummaryChange = {
                        summaryValue = it
                        state = state.copy(summary = it)
                    },
                    onSaveSummary = { saveCalls += 1 }
                )
            )
        }

        composeRule.onNodeWithText("2026-11-03 (Tuesday)").assertExists()
        composeRule
            .onNodeWithTag("report_summary")
            .performScrollTo()
            .performTextReplacement("Edited weekly summary")
        composeRule.runOnIdle { assertEquals("Edited weekly summary", summaryValue) }

        composeRule.onNodeWithTag("report_save").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(1, saveCalls) }
    }

    @Test
    fun downloadIsDisabledWithoutSavedReport() {
        composeRule.setContent {
            ReportDetailContent(
                state = ReportDetailUiState(
                    isLoading = false,
                    weekStart = "2026-11-02",
                    detail = detail(null)
                ),
                actions = ReportDetailActions()
            )
        }

        composeRule.onNodeWithTag("reports_download").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Save the summary before downloading the PDF.").assertExists()
    }

    @Test
    fun downloadIsEnabledWithSavedReport() {
        composeRule.setContent {
            ReportDetailContent(
                state = ReportDetailUiState(
                    isLoading = false,
                    weekStart = "2026-11-02",
                    detail = detail(
                        SavedReportDto(
                            reportId = "report-1",
                            weekStart = "2026-11-02",
                            weekEnd = "2026-11-08",
                            totalMinutes = 960,
                            summary = "Saved summary"
                        )
                    )
                ),
                actions = ReportDetailActions()
            )
        }

        composeRule.onNodeWithTag("reports_download").performScrollTo().assertIsEnabled()
    }
}
