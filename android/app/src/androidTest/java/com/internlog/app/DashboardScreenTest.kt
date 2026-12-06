package com.internlog.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.internlog.app.data.MetricsDto
import com.internlog.app.ui.dashboard.DashboardContent
import com.internlog.app.ui.dashboard.DashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DashboardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rendersMetricsAndForecast() {
        composeRule.setContent {
            DashboardContent(
                state = DashboardUiState(
                    isLoading = false,
                    userName = "Demo Student",
                    metrics = MetricsDto(
                        profileConfigured = true,
                        requiredHours = 486.0,
                        renderedHours = 120.0,
                        remainingHours = 366.0,
                        completionPercentage = 24.7,
                        estimatedCompletionDate = "2026-12-20",
                        completedDays = 15,
                        averageDailyHours = 8.0
                    )
                )
            )
        }

        composeRule.onNodeWithText("Hi, Demo Student").assertExists()
        composeRule.onNodeWithText("24.7% complete").assertExists()
        composeRule.onNodeWithText("Forecast completion: 2026-12-20").assertExists()
        composeRule.onNodeWithText("120.0 h").assertExists()
    }

    @Test
    fun missingProfileShowsSetupCallToAction() {
        var setupClicks = 0

        composeRule.setContent {
            DashboardContent(
                state = DashboardUiState(
                    isLoading = false,
                    userName = "New Student",
                    metrics = MetricsDto(profileConfigured = false)
                ),
                onOpenOjtSetup = { setupClicks += 1 }
            )
        }

        composeRule.onNodeWithText("Set up your OJT profile").assertExists()
        composeRule.onNodeWithTag("dashboard_setup_cta").performClick()
        composeRule.runOnIdle { assertEquals(1, setupClicks) }
    }
}
