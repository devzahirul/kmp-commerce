package io.github.devzahirul.commerce.core.model

/**
 * A cart line keeps a *snapshot* of title/price/stock so the cart renders offline.
 * The server re-prices on order placement, so a stale snapshot can never under-charge.
 */
data class CartItem(
    val productId: ProductId,
    val title: String,
    val imageUrl: String,
    val unitPrice: Money,
    val quantity: Int,
    val stock: Int,
) {
    val lineTotal: Money get() = unitPrice * quantity
    val canIncrement: Boolean get() = quantity < stock
}

data class Cart(val items: List<CartItem>) {
    val isEmpty: Boolean get() = items.isEmpty()
    val itemCount: Int get() = items.sumOf { it.quantity }
    val currency: Currency get() = items.firstOrNull()?.unitPrice?.currency ?: DEFAULT_CURRENCY
    val subtotal: Money get() = items.fold(Money.zero(currency)) { acc, item -> acc + item.lineTotal }

    companion object {
        val DEFAULT_CURRENCY = Currency.USD
        val EMPTY = Cart(emptyList())
    }
}

data class PriceBreakdown(
    val subtotal: Money,
    val discount: Money,
    val shipping: Money,
    val tax: Money,
) {
    val total: Money get() = subtotal - discount + shipping + tax
}
