package com.internlog.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.internlog.app.ui.journals.JournalEditorActions
import com.internlog.app.ui.journals.JournalEditorContent
import com.internlog.app.ui.journals.JournalEditorUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class JournalEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aiDraftIsEditableAndSaveUsesEditedText() {
        var saveCalls = 0
        var draftValue = "Original AI draft"

        composeRule.setContent {
            var state by remember {
                mutableStateOf(
                    JournalEditorUiState(
                        entryDate = "2026-12-05",
                        rawNotes = "Worked on API validation and added regression tests.",
                        aiDraft = "Original AI draft"
                    )
                )
            }

            JournalEditorContent(
                state = state,
                actions = JournalEditorActions(
                    onAiDraftChange = {
                        draftValue = it
                        state = state.copy(aiDraft = it)
                    },
                    onSave = { saveCalls += 1 }
                )
            )
        }

        composeRule.onNodeWithTag("journal_ai_draft").assertExists()
        composeRule
            .onNodeWithTag("journal_ai_draft")
            .performScrollTo()
            .performTextReplacement("Edited draft text")

        composeRule.runOnIdle { assertEquals("Edited draft text", draftValue) }

        composeRule.onNodeWithTag("journal_save").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(1, saveCalls) }
        composeRule.onNodeWithTag("journal_save").assertExists()
    }
}
