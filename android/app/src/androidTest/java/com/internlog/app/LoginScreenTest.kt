package com.internlog.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.internlog.app.ui.auth.LoginContent
import com.internlog.app.ui.auth.LoginUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LoginScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rendersFieldsAndSubmits() {
        var submits = 0

        composeRule.setContent {
            LoginContent(
                state = LoginUiState(),
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePassword = {},
                onSubmit = { submits += 1 },
                onRegister = {},
                onForgotPassword = {}
            )
        }

        composeRule.onNodeWithTag("login_email").assertExists()
        composeRule.onNodeWithTag("login_password").assertExists()
        composeRule.onNodeWithTag("login_submit").performClick()
        composeRule.runOnIdle { assertEquals(1, submits) }
    }

    @Test
    fun typingInvokesCallbacks() {
        var email = ""
        var password = ""

        composeRule.setContent {
            var state by remember { mutableStateOf(LoginUiState()) }
            LoginContent(
                state = state,
                onEmailChange = {
                    email = it
                    state = state.copy(email = it)
                },
                onPasswordChange = {
                    password = it
                    state = state.copy(password = it)
                },
                onTogglePassword = {},
                onSubmit = {},
                onRegister = {},
                onForgotPassword = {}
            )
        }

        composeRule.onNodeWithTag("login_email").performTextInput("student@test.edu.ph")
        composeRule.onNodeWithTag("login_password").performTextInput("secret123")

        composeRule.runOnIdle {
            assertEquals("student@test.edu.ph", email)
            assertEquals("secret123", password)
        }
    }

    @Test
    fun errorStateDisplaysAlert() {
        composeRule.setContent {
            LoginContent(
                state = LoginUiState(error = "Invalid credentials."),
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePassword = {},
                onSubmit = {},
                onRegister = {},
                onForgotPassword = {}
            )
        }

        composeRule.onNodeWithText("Invalid credentials.").assertExists()
    }

    @Test
    fun googleButtonRendersAndInvokesCallback() {
        var clicks = 0

        composeRule.setContent {
            LoginContent(
                state = LoginUiState(googleAvailable = true),
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePassword = {},
                onSubmit = {},
                onRegister = {},
                onForgotPassword = {},
                onGoogleSignIn = { clicks += 1 }
            )
        }

        composeRule.onNodeWithTag("login_google").assertExists()
        composeRule.onNodeWithTag("login_google").performClick()
        composeRule.runOnIdle { assertEquals(1, clicks) }
    }
}
