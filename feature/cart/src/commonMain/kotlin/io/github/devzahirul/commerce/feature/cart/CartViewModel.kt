package io.github.devzahirul.commerce.feature.cart

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.devzahirul.commerce.core.domain.usecase.CartSummary
import io.github.devzahirul.commerce.core.domain.usecase.ObserveCartSummaryUseCase
import io.github.devzahirul.commerce.core.domain.usecase.UpdateCartQuantityUseCase
import io.github.devzahirul.commerce.core.model.ProductId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Immutable
data class CartUiState(val summary: CartSummary? = null) {
    val isLoading: Boolean get() = summary == null
    val isEmpty: Boolean get() = summary?.cart?.isEmpty == true
}

sealed interface CartAction {
    data class Increment(val productId: ProductId) : CartAction

    data class Decrement(val productId: ProductId) : CartAction

    data class Remove(val productId: ProductId) : CartAction
}

/**
 * Pure projection of the persisted cart: no local copy of cart state that could drift.
 * `WhileSubscribed(5s)` stops the DB observation when the screen is gone, but survives
 * configuration changes (rotation) without re-querying.
 */
class CartViewModel(
    observeCartSummary: ObserveCartSummaryUseCase,
    private val updateQuantity: UpdateCartQuantityUseCase,
) : ViewModel() {
    val state: StateFlow<CartUiState> =
        observeCartSummary()
            .map { CartUiState(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CartUiState())

    /** Serialises mutations so rapid taps apply in order against fresh persisted state. */
    private val mutations = Mutex()

    fun onAction(action: CartAction) {
        viewModelScope.launch {
            mutations.withLock {
                when (action) {
                    is CartAction.Increment -> updateQuantity.adjust(action.productId, +1)
                    is CartAction.Decrement -> updateQuantity.adjust(action.productId, -1)
                    is CartAction.Remove -> updateQuantity(action.productId, 0)
                }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
