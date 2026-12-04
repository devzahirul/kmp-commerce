package io.github.devzahirul.commerce.feature.checkout

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.IdGenerator
import io.github.devzahirul.commerce.core.common.isRetryable
import io.github.devzahirul.commerce.core.common.userMessage
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRepository
import io.github.devzahirul.commerce.core.domain.usecase.CheckoutDetails
import io.github.devzahirul.commerce.core.domain.usecase.PlaceOrderUseCase
import io.github.devzahirul.commerce.core.domain.validation.AddressValidator
import io.github.devzahirul.commerce.core.domain.validation.FieldErrors
import io.github.devzahirul.commerce.core.model.Address
import io.github.devzahirul.commerce.core.model.Cart
import io.github.devzahirul.commerce.core.model.PaymentMethod
import io.github.devzahirul.commerce.core.model.PriceBreakdown
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.ShippingMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class CheckoutUiState(
    val cart: Cart = Cart.EMPTY,
    val address: Address = Address("", "", "", "", "", ""),
    val shippingMethod: ShippingMethod = ShippingMethod.STANDARD,
    val paymentMethod: PaymentMethod = PaymentMethod.CARD,
    val promoInput: String = "",
    val appliedPromotion: Promotion? = null,
    val promoError: String? = null,
    val isApplyingPromo: Boolean = false,
    val breakdown: PriceBreakdown = PriceCalculator().calculate(Cart.EMPTY.subtotal),
    val fieldErrors: FieldErrors = emptyMap(),
    val errorMessage: String? = null,
    val isPlacingOrder: Boolean = false,
    val requiresSignIn: Boolean = false,
    val placedOrderId: String? = null,
)

sealed interface CheckoutAction {
    data class AddressChanged(val field: String, val value: String) : CheckoutAction

    data class ShippingSelected(val method: ShippingMethod) : CheckoutAction

    data class PaymentSelected(val method: PaymentMethod) : CheckoutAction

    data class PromoChanged(val code: String) : CheckoutAction

    data object ApplyPromo : CheckoutAction

    data object PlaceOrder : CheckoutAction
}

class CheckoutViewModel(
    cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    private val placeOrder: PlaceOrderUseCase,
    private val priceCalculator: PriceCalculator,
    private val idGenerator: IdGenerator,
) : ViewModel() {
    private val _state = MutableStateFlow(CheckoutUiState())
    val state: StateFlow<CheckoutUiState> = _state.asStateFlow()

    /**
     * Idempotency key for the *current attempt*. Kept across ambiguous failures (timeout, 5xx:
     * the order may have been created) so the retry is de-duplicated server-side; rotated after a
     * definitive rejection (the server created nothing, and the next request may differ).
     */
    private var idempotencyKey: String = idGenerator.newId()

    init {
        cartRepository.cart.onEach { cart -> updatePriced { it.copy(cart = cart) } }.launchIn(viewModelScope)
    }

    fun onAction(action: CheckoutAction) {
        when (action) {
            is CheckoutAction.AddressChanged -> {
                _state.update {
                    it.copy(address = it.address.with(action.field, action.value), fieldErrors = it.fieldErrors - action.field)
                }
            }

            is CheckoutAction.ShippingSelected -> {
                updatePriced { it.copy(shippingMethod = action.method) }
            }

            is CheckoutAction.PaymentSelected -> {
                _state.update { it.copy(paymentMethod = action.method) }
            }

            is CheckoutAction.PromoChanged -> {
                _state.update { it.copy(promoInput = action.code, promoError = null) }
            }

            CheckoutAction.ApplyPromo -> {
                applyPromo()
            }

            CheckoutAction.PlaceOrder -> {
                submit()
            }
        }
    }

    private fun applyPromo() {
        val code = _state.value.promoInput.trim()
        if (code.isEmpty() || _state.value.isApplyingPromo) return
        _state.update { it.copy(isApplyingPromo = true, promoError = null) }
        viewModelScope.launch {
            val result = orderRepository.validatePromo(code)
            updatePriced {
                when (result) {
                    is AppResult.Success -> it.copy(isApplyingPromo = false, appliedPromotion = result.value)
                    is AppResult.Failure -> it.copy(isApplyingPromo = false, appliedPromotion = null, promoError = result.error.userMessage)
                }
            }
        }
    }

    private fun submit() {
        val s = _state.value
        if (s.isPlacingOrder || s.placedOrderId != null) return
        val errors = AddressValidator.validate(s.address)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(fieldErrors = errors, errorMessage = "Please complete your shipping address.") }
            return
        }
        _state.update { it.copy(isPlacingOrder = true, errorMessage = null) }
        viewModelScope.launch {
            val details = CheckoutDetails(s.address, s.shippingMethod, s.paymentMethod, s.appliedPromotion?.code)
            when (val result = placeOrder(details, idempotencyKey)) {
                is AppResult.Success -> {
                    idempotencyKey = idGenerator.newId()
                    _state.update { it.copy(isPlacingOrder = false, placedOrderId = result.value.id.value) }
                }

                is AppResult.Failure -> {
                    if (!result.error.isRetryable) idempotencyKey = idGenerator.newId()
                    _state.update {
                        it.copy(
                            isPlacingOrder = false,
                            requiresSignIn = result.error == AppError.Unauthorized,
                            errorMessage = result.error.userMessage,
                            fieldErrors = (result.error as? AppError.Validation)?.fieldErrors.orEmpty(),
                        )
                    }
                }
            }
        }
    }

    /** Any change to cart, shipping or promotion re-prices through the single domain calculator. */
    private inline fun updatePriced(crossinline transform: (CheckoutUiState) -> CheckoutUiState) =
        _state.update { old ->
            val next = transform(old)
            next.copy(breakdown = priceCalculator.calculate(next.cart.subtotal, next.shippingMethod, next.appliedPromotion))
        }
}

private fun Address.with(
    field: String,
    value: String,
): Address =
    when (field) {
        AddressValidator.FIELD_FULL_NAME -> copy(fullName = value)
        AddressValidator.FIELD_LINE1 -> copy(line1 = value)
        AddressValidator.FIELD_CITY -> copy(city = value)
        AddressValidator.FIELD_POSTAL_CODE -> copy(postalCode = value)
        AddressValidator.FIELD_COUNTRY -> copy(country = value)
        FIELD_LINE2 -> copy(line2 = value)
        else -> this
    }

const val FIELD_LINE2 = "line2"
