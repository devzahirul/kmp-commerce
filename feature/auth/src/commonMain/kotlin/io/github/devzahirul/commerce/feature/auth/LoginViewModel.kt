package io.github.devzahirul.commerce.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.userMessage
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.domain.validation.CredentialsValidator
import io.github.devzahirul.commerce.core.domain.validation.FieldErrors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LoginUiState(
    val isRegister: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val fieldErrors: FieldErrors = emptyMap(),
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
    /** One-shot outcome modelled as state; the screen navigates when it becomes true. */
    val isSignedIn: Boolean = false,
)

sealed interface LoginAction {
    data class NameChanged(val value: String) : LoginAction

    data class EmailChanged(val value: String) : LoginAction

    data class PasswordChanged(val value: String) : LoginAction

    data object ToggleMode : LoginAction

    data object Submit : LoginAction

    data object UseDemoAccount : LoginAction
}

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onAction(action: LoginAction) {
        when (action) {
            is LoginAction.NameChanged -> {
                _state.update {
                    it.copy(
                        name = action.value,
                        fieldErrors =
                            it.fieldErrors - CredentialsValidator.FIELD_NAME,
                    )
                }
            }

            is LoginAction.EmailChanged -> {
                _state.update {
                    it.copy(
                        email = action.value,
                        fieldErrors =
                            it.fieldErrors - CredentialsValidator.FIELD_EMAIL,
                    )
                }
            }

            is LoginAction.PasswordChanged -> {
                _state.update { it.copy(password = action.value, fieldErrors = it.fieldErrors - CredentialsValidator.FIELD_PASSWORD) }
            }

            LoginAction.ToggleMode -> {
                _state.update { it.copy(isRegister = !it.isRegister, fieldErrors = emptyMap(), errorMessage = null) }
            }

            LoginAction.UseDemoAccount -> {
                _state.update {
                    it.copy(
                        isRegister = false,
                        email = DEMO_EMAIL,
                        password = DEMO_PASSWORD,
                        fieldErrors = emptyMap(),
                        errorMessage = null,
                    )
                }
            }

            LoginAction.Submit -> {
                submit()
            }
        }
    }

    private fun submit() {
        val s = _state.value
        if (s.isSubmitting) return
        val errors =
            if (s.isRegister) {
                CredentialsValidator.validateRegistration(s.name, s.email, s.password)
            } else {
                CredentialsValidator.validateLogin(s.email, s.password)
            }
        if (errors.isNotEmpty()) {
            _state.update { it.copy(fieldErrors = errors) }
            return
        }
        _state.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            val result =
                if (s.isRegister) {
                    authRepository.register(
                        s.name,
                        s.email,
                        s.password,
                    )
                } else {
                    authRepository.login(s.email, s.password)
                }
            _state.update {
                when (result) {
                    is AppResult.Success -> {
                        it.copy(isSubmitting = false, isSignedIn = true)
                    }

                    is AppResult.Failure -> {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = result.error.toLoginMessage(),
                            fieldErrors = (result.error as? AppError.Validation)?.fieldErrors.orEmpty(),
                        )
                    }
                }
            }
        }
    }

    private fun AppError.toLoginMessage(): String = if (this == AppError.Unauthorized) "Email or password is incorrect." else userMessage

    companion object {
        // Mirrors the mock backend's seeded account; removed once a real backend is wired (#21).
        const val DEMO_EMAIL = "demo@kmp.shop"
        const val DEMO_PASSWORD = "Password123"
    }
}
