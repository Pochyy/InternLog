package com.internlog.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.internlog.app.data.LogDto
import com.internlog.app.data.MetricsDto
import com.internlog.app.data.TodayData
import com.internlog.app.ui.timelogs.TimeLogsActions
import com.internlog.app.ui.timelogs.TimeLogsContent
import com.internlog.app.ui.timelogs.TimeLogsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TimeLogsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun activeSessionShowsTimeOutAction() {
        var submits = 0

        composeRule.setContent {
            TimeLogsContent(
                state = TimeLogsUiState(
                    isLoading = false,
                    today = TodayData(
                        date = "2026-12-06",
                        activeSession = LogDto(
                            logId = "log-1",
                            logDate = "2026-12-06",
                            timeIn = "08:00",
                            status = "in_progress"
                        )
                    ),
                    summary = MetricsDto(profileConfigured = true)
                ),
                actions = TimeLogsActions(onSubmitTimeOut = { submits += 1 })
            )
        }

        composeRule.onNodeWithTag("time_out_button").assertExists()
        composeRule.onNodeWithTag("time_out_button").performClick()
        composeRule.runOnIdle { assertEquals(1, submits) }
    }

    @Test
    fun noActiveSessionShowsTimeInAction() {
        var submits = 0

        composeRule.setContent {
            TimeLogsContent(
                state = TimeLogsUiState(
                    isLoading = false,
                    today = TodayData(date = "2026-12-06", log = null, activeSession = null),
                    logDate = "2026-12-06",
                    summary = MetricsDto(profileConfigured = true)
                ),
                actions = TimeLogsActions(onSubmitTimeIn = { submits += 1 })
            )
        }

        composeRule.onNodeWithTag("time_in_button").assertExists()
        composeRule.onNodeWithTag("time_in_button").performClick()
        composeRule.runOnIdle { assertEquals(1, submits) }
    }

    @Test
    fun historyRendersCompletedRow() {
        composeRule.setContent {
            TimeLogsContent(
                state = TimeLogsUiState(
                    isLoading = false,
                    today = TodayData(date = "2026-12-06", log = null, activeSession = null),
                    logs = listOf(
                        LogDto(
                            logId = "log-9",
                            logDate = "2026-12-05",
                            timeIn = "08:00",
                            timeOut = "17:00",
                            breakMinutes = 60,
                            renderedMinutes = 480,
                            status = "completed",
                            hoursRendered = 8.0
                        )
                    ),
                    summary = MetricsDto(profileConfigured = true)
                ),
                actions = TimeLogsActions()
            )
        }

        composeRule.onNodeWithText("2026-12-05").assertExists()
        composeRule.onNodeWithText("Completed").assertExists()
        composeRule.onNodeWithText("08:00 to 17:00 · 8.0 h · break 60 min").assertExists()
    }
}
