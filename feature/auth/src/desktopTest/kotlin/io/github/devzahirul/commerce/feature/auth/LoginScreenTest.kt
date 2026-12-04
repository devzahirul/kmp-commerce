package io.github.devzahirul.commerce.feature.auth

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.devzahirul.commerce.core.designsystem.theme.CommerceTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class LoginScreenTest {
    @Test
    fun showsFieldAndServerErrors() =
        runComposeUiTest {
            val state =
                LoginUiState(fieldErrors = mapOf("email" to "Enter a valid email"), errorMessage = "Email or password is incorrect.")
            setContent { CommerceTheme { LoginScreen(state, onAction = {}) } }
            onNodeWithText("Enter a valid email").assertExists()
            onNodeWithTag("login-error").assertExists()
        }

    @Test
    fun registerModeShowsNameField() =
        runComposeUiTest {
            setContent { CommerceTheme { LoginScreen(LoginUiState(isRegister = true), onAction = {}) } }
            onNodeWithText("Full name").assertExists()
            onNodeWithText("Use demo account").assertDoesNotExist()
        }

    @Test
    fun submitSendsAction() =
        runComposeUiTest {
            val actions = mutableListOf<LoginAction>()
            setContent { CommerceTheme { LoginScreen(LoginUiState(), actions::add) } }
            onNodeWithText("Sign in").performClick()
            assertEquals(listOf<LoginAction>(LoginAction.Submit), actions)
        }
}
