package io.github.devzahirul.commerce.feature.catalog

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.userMessage
import io.github.devzahirul.commerce.core.domain.repository.ProductRepository
import io.github.devzahirul.commerce.core.domain.usecase.AddToCartUseCase
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ProductDetailUiState(
    val product: Product? = null,
    val isLoading: Boolean = true,
    val error: AppError? = null,
    val quantity: Int = 1,
    val isAddingToCart: Boolean = false,
    /** Transient message (snackbar). Modelled as state + an ack action, per Android's UI-event guidance. */
    val message: String? = null,
) {
    val canIncrement: Boolean get() = product != null && quantity < product.stock
    val canDecrement: Boolean get() = quantity > 1
    val canAddToCart: Boolean get() = product?.isInStock == true && !isAddingToCart
}

sealed interface ProductDetailAction {
    data object Increment : ProductDetailAction

    data object Decrement : ProductDetailAction

    data object AddToCart : ProductDetailAction

    data object Retry : ProductDetailAction

    data object MessageShown : ProductDetailAction
}

class ProductDetailViewModel(
    private val productId: ProductId,
    private val repository: ProductRepository,
    private val addToCart: AddToCartUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(ProductDetailUiState())
    val state: StateFlow<ProductDetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun onAction(action: ProductDetailAction) {
        when (action) {
            ProductDetailAction.Increment -> _state.update { if (it.canIncrement) it.copy(quantity = it.quantity + 1) else it }
            ProductDetailAction.Decrement -> _state.update { if (it.canDecrement) it.copy(quantity = it.quantity - 1) else it }
            ProductDetailAction.AddToCart -> add()
            ProductDetailAction.Retry -> load()
            ProductDetailAction.MessageShown -> _state.update { it.copy(message = null) }
        }
    }

    private fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.getProduct(productId)) {
                is AppResult.Success -> _state.update { it.copy(isLoading = false, product = result.value) }
                is AppResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }

    private fun add() {
        val s = _state.value
        val product = s.product ?: return
        if (!s.canAddToCart) return
        _state.update { it.copy(isAddingToCart = true) }
        viewModelScope.launch {
            val message =
                when (val result = addToCart(product, s.quantity)) {
                    is AppResult.Success -> "Added ${s.quantity} to cart"
                    is AppResult.Failure -> result.error.userMessage
                }
            _state.update { it.copy(isAddingToCart = false, message = message) }
        }
    }
}
