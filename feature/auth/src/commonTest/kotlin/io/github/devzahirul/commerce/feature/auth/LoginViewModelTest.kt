package io.github.devzahirul.commerce.feature.auth

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.domain.validation.CredentialsValidator
import io.github.devzahirul.commerce.core.testing.FakeAuthRepository
import io.github.devzahirul.commerce.core.testing.runViewModelTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoginViewModelTest {
    private val auth = FakeAuthRepository()
    private val vm by lazy { LoginViewModel(auth) }

    private fun LoginViewModel.fill(
        email: String,
        password: String,
        name: String = "",
    ) {
        onAction(LoginAction.EmailChanged(email))
        onAction(LoginAction.PasswordChanged(password))
        if (name.isNotEmpty()) onAction(LoginAction.NameChanged(name))
    }

    @Test
    fun `invalid input is rejected locally without a network call`() =
        runViewModelTest {
            vm.fill("nope", "")
            vm.onAction(LoginAction.Submit)
            advanceUntilIdle()

            assertTrue(CredentialsValidator.FIELD_EMAIL in vm.state.value.fieldErrors)
            assertTrue(auth.loginAttempts.isEmpty())
        }

    @Test
    fun `editing a field clears its error`() =
        runViewModelTest {
            vm.fill("nope", "")
            vm.onAction(LoginAction.Submit)
            vm.onAction(LoginAction.EmailChanged("ada@example.com"))
            assertFalse(CredentialsValidator.FIELD_EMAIL in vm.state.value.fieldErrors)
        }

    @Test
    fun `successful login flags signedIn and ignores double submit`() =
        runViewModelTest {
            auth.gate = CompletableDeferred()
            vm.fill("ada@example.com", "secret")
            vm.onAction(LoginAction.Submit)
            runCurrent()
            assertTrue(vm.state.value.isSubmitting)
            vm.onAction(LoginAction.Submit) // double tap while in flight

            auth.gate!!.complete(Unit)
            advanceUntilIdle()
            assertTrue(vm.state.value.isSignedIn)
            assertEquals(1, auth.loginAttempts.size)
        }

    @Test
    fun `server rejection shows a message and keeps the user on the form`() =
        runViewModelTest {
            auth.failure = AppError.Unauthorized
            vm.fill("ada@example.com", "wrong")
            vm.onAction(LoginAction.Submit)
            advanceUntilIdle()

            assertEquals("Email or password is incorrect.", vm.state.value.errorMessage)
            assertFalse(vm.state.value.isSignedIn)
            assertFalse(vm.state.value.isSubmitting)
        }

    @Test
    fun `register mode validates name and password strength`() =
        runViewModelTest {
            vm.onAction(LoginAction.ToggleMode)
            vm.fill("ada@example.com", "short")
            vm.onAction(LoginAction.Submit)
            advanceUntilIdle()
            assertEquals(setOf(CredentialsValidator.FIELD_NAME, CredentialsValidator.FIELD_PASSWORD), vm.state.value.fieldErrors.keys)
        }

    @Test
    fun `register maps server field errors onto the form`() =
        runViewModelTest {
            auth.failure = AppError.Validation("Account exists", mapOf("email" to "Email already registered"))
            vm.onAction(LoginAction.ToggleMode)
            vm.fill("ada@example.com", "letters123", name = "Ada")
            vm.onAction(LoginAction.Submit)
            advanceUntilIdle()
            assertEquals("Email already registered", vm.state.value.fieldErrors["email"])
        }

    @Test
    fun `demo credentials can be prefilled`() =
        runViewModelTest {
            vm.onAction(LoginAction.UseDemoAccount)
            assertTrue(
                vm.state.value.email
                    .isNotBlank(),
            )
            assertNull(vm.state.value.errorMessage)
        }
}
