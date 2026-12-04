package io.github.devzahirul.commerce.feature.orders

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRepository
import io.github.devzahirul.commerce.core.model.Order
import io.github.devzahirul.commerce.core.model.OrderId
import io.github.devzahirul.commerce.core.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AccountUiState(
    val user: User? = null,
    val orders: List<Order> = emptyList(),
    val isLoading: Boolean = true,
    val error: AppError? = null,
    val isSignedOut: Boolean = false,
)

sealed interface AccountAction {
    data object Retry : AccountAction

    data object SignOut : AccountAction
}

class AccountViewModel(private val authRepository: AuthRepository, private val orderRepository: OrderRepository) : ViewModel() {
    private val _state = MutableStateFlow(AccountUiState(user = authRepository.session.value?.user))
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun onAction(action: AccountAction) {
        when (action) {
            AccountAction.Retry -> {
                load()
            }

            AccountAction.SignOut -> {
                viewModelScope.launch {
                    authRepository.logout()
                    _state.update { it.copy(isSignedOut = true) }
                }
            }
        }
    }

    private fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = orderRepository.getOrders()) {
                is AppResult.Success -> {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            orders =
                                result.value.sortedByDescending { o ->
                                    o.createdAt
                                },
                        )
                    }
                }

                is AppResult.Failure -> {
                    _state.update { it.copy(isLoading = false, error = result.error) }
                }
            }
        }
    }
}

@Immutable
data class OrderDetailUiState(val order: Order? = null, val isLoading: Boolean = true, val error: AppError? = null)

class OrderDetailViewModel(private val orderId: OrderId, private val orderRepository: OrderRepository) : ViewModel() {
    private val _state = MutableStateFlow(OrderDetailUiState())
    val state: StateFlow<OrderDetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = orderRepository.getOrder(orderId)) {
                is AppResult.Success -> _state.update { it.copy(isLoading = false, order = result.value) }
                is AppResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }
}
