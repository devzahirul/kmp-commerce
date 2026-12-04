package io.github.devzahirul.commerce.core.domain.usecase

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import io.github.devzahirul.commerce.core.model.Cart
import io.github.devzahirul.commerce.core.model.CartItem
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.PriceBreakdown
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/*
 * Use cases exist only where there is a business rule to own. Pure pass-throughs
 * (e.g. "GetProductUseCase" that just calls the repository) are deliberately NOT created:
 * they add indirection without behaviour. Features call repositories directly for those.
 */

/** Adds [quantity] of [product], merging with an existing line. Stock is a hard limit. */
class AddToCartUseCase(private val cartRepository: CartRepository) {
    suspend operator fun invoke(
        product: Product,
        quantity: Int = 1,
    ): AppResult<Int> {
        require(quantity > 0) { "quantity must be positive" }
        if (!product.isInStock) return AppResult.Failure(AppError.Conflict("${product.title} is out of stock"))
        val existing =
            cartRepository
                .current()
                .items
                .firstOrNull { it.productId == product.id }
                ?.quantity ?: 0
        val newQuantity = existing + quantity
        if (newQuantity > product.stock) {
            return AppResult.Failure(AppError.Conflict("Only ${product.stock} of ${product.title} available"))
        }
        cartRepository.upsert(
            CartItem(
                productId = product.id,
                title = product.title,
                imageUrl = product.imageUrl,
                unitPrice = product.price,
                quantity = newQuantity,
                stock = product.stock,
            ),
        )
        return AppResult.Success(newQuantity)
    }
}

/** Sets an absolute quantity: <= 0 removes the line, above stock is clamped to stock. */
class UpdateCartQuantityUseCase(private val cartRepository: CartRepository) {
    /**
     * Relative change computed from the *persisted* quantity, never from (possibly stale) UI state:
     * three quick taps on "−" must remove three items, not one (lost-update race).
     */
    suspend fun adjust(
        productId: ProductId,
        delta: Int,
    ) {
        val line = cartRepository.current().items.firstOrNull { it.productId == productId } ?: return
        invoke(productId, line.quantity + delta)
    }

    suspend operator fun invoke(
        productId: ProductId,
        quantity: Int,
    ) {
        val line = cartRepository.current().items.firstOrNull { it.productId == productId } ?: return
        if (quantity <= 0) {
            cartRepository.remove(productId)
        } else {
            cartRepository.upsert(line.copy(quantity = quantity.coerceAtMost(line.stock)))
        }
    }
}

data class CartSummary(val cart: Cart, val breakdown: PriceBreakdown, val amountToFreeShipping: Money?)

class ObserveCartSummaryUseCase(
    private val cartRepository: CartRepository,
    private val priceCalculator: PriceCalculator,
) {
    operator fun invoke(): Flow<CartSummary> =
        cartRepository.cart.map { cart ->
            CartSummary(
                cart = cart,
                breakdown = priceCalculator.calculate(cart.subtotal),
                amountToFreeShipping = priceCalculator.amountToFreeShipping(cart.subtotal),
            )
        }
}
