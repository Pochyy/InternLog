package com.internlog.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.internlog.app.data.WeekDto
import com.internlog.app.ui.reports.ReportsContent
import com.internlog.app.ui.reports.ReportsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReportsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun weekCardRendersAndOpensDetail() {
        var openedWeek = ""

        composeRule.setContent {
            ReportsContent(
                state = ReportsUiState(
                    isLoading = false,
                    weeks = listOf(
                        WeekDto(
                            weekNumber = 1,
                            weekStart = "2026-11-02",
                            weekEnd = "2026-11-08",
                            totalMinutes = 960,
                            totalHours = 16.0,
                            hasSavedReport = true,
                            reportId = "report-1"
                        )
                    )
                ),
                onOpenWeek = { openedWeek = it }
            )
        }

        composeRule.onNodeWithText("Week 1").assertExists()
        composeRule.onNodeWithText("2026-11-02 to 2026-11-08 · 16.0 h").assertExists()
        composeRule.onNodeWithText("Saved").assertExists()

        composeRule.onNodeWithTag("report_week_2026-11-02").performClick()
        composeRule.runOnIdle { assertEquals("2026-11-02", openedWeek) }
    }
}
