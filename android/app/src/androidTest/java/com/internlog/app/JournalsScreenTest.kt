package com.internlog.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.internlog.app.ui.journals.JournalsActions
import com.internlog.app.ui.journals.JournalsContent
import com.internlog.app.ui.journals.JournalsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class JournalsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun searchFieldInvokesFilterCallback() {
        var query = ""

        composeRule.setContent {
            var state by remember { mutableStateOf(JournalsUiState(isLoading = false)) }
            JournalsContent(
                state = state,
                actions = JournalsActions(
                    onQueryChange = {
                        query = it
                        state = state.copy(query = it)
                    }
                )
            )
        }

        composeRule.onNodeWithTag("journal_search").performTextInput("api")
        composeRule.runOnIdle { assertEquals("api", query) }
    }

    @Test
    fun emptyStateRenders() {
        composeRule.setContent {
            JournalsContent(
                state = JournalsUiState(isLoading = false),
                actions = JournalsActions()
            )
        }

        composeRule.onNodeWithText("No journal entries yet.").assertExists()
    }
}
