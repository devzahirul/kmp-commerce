package io.github.devzahirul.commerce.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CartTest {
    private fun item(
        id: String,
        price: Long,
        qty: Int,
    ) = CartItem(ProductId(id), "t$id", "", Money(price, Currency.USD), quantity = qty, stock = 10)

    @Test
    fun `subtotal sums line totals`() {
        val cart = Cart(listOf(item("a", 1000, 2), item("b", 250, 3)))
        assertEquals(Money(2750, Currency.USD), cart.subtotal)
        assertEquals(5, cart.itemCount)
    }

    @Test
    fun `empty cart`() {
        assertTrue(Cart.EMPTY.isEmpty)
        assertEquals(0, Cart.EMPTY.itemCount)
        assertEquals(Money.zero(Currency.USD), Cart.EMPTY.subtotal)
    }
}
