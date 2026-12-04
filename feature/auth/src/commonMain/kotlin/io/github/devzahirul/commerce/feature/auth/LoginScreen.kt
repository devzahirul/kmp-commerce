package io.github.devzahirul.commerce.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.devzahirul.commerce.core.designsystem.component.FormTextField
import io.github.devzahirul.commerce.core.designsystem.component.PrimaryButton
import io.github.devzahirul.commerce.core.domain.validation.CredentialsValidator
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LoginRoute(
    onSignedIn: () -> Unit,
    viewModel: LoginViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSignedIn) { if (state.isSignedIn) onSignedIn() }
    LoginScreen(state, viewModel::onAction)
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    onAction: (LoginAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (state.isRegister) "Create account" else "Welcome back", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (state.isRegister) "Join to track orders and check out faster." else "Sign in to check out and see your orders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (state.isRegister) {
                FormTextField(state.name, {
                    onAction(LoginAction.NameChanged(it))
                }, "Full name", error = state.fieldErrors[CredentialsValidator.FIELD_NAME])
            }
            FormTextField(
                state.email,
                { onAction(LoginAction.EmailChanged(it)) },
                "Email",
                error = state.fieldErrors[CredentialsValidator.FIELD_EMAIL],
                keyboardType = KeyboardType.Email,
            )
            FormTextField(
                state.password,
                { onAction(LoginAction.PasswordChanged(it)) },
                "Password",
                error = state.fieldErrors[CredentialsValidator.FIELD_PASSWORD],
                isPassword = true,
            )
            state.errorMessage?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("login-error"),
                )
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton(if (state.isRegister) "Create account" else "Sign in", onClick = {
                onAction(LoginAction.Submit)
            }, loading = state.isSubmitting)
            TextButton(onClick = { onAction(LoginAction.ToggleMode) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (state.isRegister) "Already have an account? Sign in" else "New here? Create an account")
            }
            if (!state.isRegister) {
                TextButton(onClick = { onAction(LoginAction.UseDemoAccount) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Use demo account")
                }
            }
        }
    }
}
