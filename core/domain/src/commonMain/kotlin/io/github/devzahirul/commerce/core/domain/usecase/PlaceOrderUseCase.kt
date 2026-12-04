package io.github.devzahirul.commerce.core.domain.usecase

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.onSuccess
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRequest
import io.github.devzahirul.commerce.core.domain.repository.OrderRequestLine
import io.github.devzahirul.commerce.core.domain.validation.AddressValidator
import io.github.devzahirul.commerce.core.model.Address
import io.github.devzahirul.commerce.core.model.Order
import io.github.devzahirul.commerce.core.model.PaymentMethod
import io.github.devzahirul.commerce.core.model.ShippingMethod

data class CheckoutDetails(
    val address: Address,
    val shippingMethod: ShippingMethod,
    val paymentMethod: PaymentMethod,
    val promoCode: String?,
)

/**
 * Orchestrates order placement. Invariants (each covered by a test):
 * - requires an authenticated session
 * - refuses an empty cart and an invalid address *before* any network call
 * - passes the caller's idempotency key through unchanged (retries reuse it)
 * - clears the cart **only** after the server confirms the order
 */
class PlaceOrderUseCase(
    private val authRepository: AuthRepository,
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
) {
    suspend operator fun invoke(
        details: CheckoutDetails,
        idempotencyKey: String,
    ): AppResult<Order> {
        if (authRepository.session.value == null) return AppResult.Failure(AppError.Unauthorized)

        val cart = cartRepository.current()
        if (cart.isEmpty) return AppResult.Failure(AppError.Validation("Your cart is empty"))

        val addressErrors = AddressValidator.validate(details.address)
        if (addressErrors.isNotEmpty()) {
            return AppResult.Failure(AppError.Validation("Please fix the highlighted fields", addressErrors))
        }

        val request =
            OrderRequest(
                lines = cart.items.map { OrderRequestLine(it.productId, it.quantity) },
                shippingAddress = details.address,
                shippingMethod = details.shippingMethod,
                paymentMethod = details.paymentMethod,
                promoCode = details.promoCode?.trim()?.takeIf { it.isNotEmpty() },
            )
        return orderRepository.placeOrder(request, idempotencyKey).onSuccess { cartRepository.clear() }
    }
}
