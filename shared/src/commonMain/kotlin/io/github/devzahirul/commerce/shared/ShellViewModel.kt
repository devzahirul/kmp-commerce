package io.github.devzahirul.commerce.shared

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class ShellUiState(val cartCount: Int = 0, val isSignedIn: Boolean = false)

/** App-wide chrome state: cart badge and auth status. */
class ShellViewModel(cartRepository: CartRepository, private val authRepository: AuthRepository) : ViewModel() {
    val state: StateFlow<ShellUiState> =
        combine(cartRepository.cart, authRepository.session) { cart, session ->
            ShellUiState(cartCount = cart.itemCount, isSignedIn = session != null)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ShellUiState(isSignedIn = authRepository.session.value != null))

    fun isSignedIn(): Boolean = authRepository.session.value != null
}
