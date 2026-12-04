package io.github.devzahirul.commerce.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProductTest {
    private fun product(stock: Int) =
        Product(
            id = ProductId("p1"),
            title = "Mug",
            description = "",
            price = Money(1000, Currency.USD),
            imageUrl = "",
            category = Category(CategoryId("c1"), "Home"),
            rating = 4.5,
            ratingCount = 10,
            stock = stock,
        )

    @Test
    fun `in stock when stock is positive`() {
        assertTrue(product(stock = 1).isInStock)
        assertFalse(product(stock = 0).isInStock)
    }

    @Test
    fun `low stock threshold`() {
        assertTrue(product(stock = 3).isLowStock)
        assertFalse(product(stock = 10).isLowStock)
        assertFalse(product(stock = 0).isLowStock)
    }
}
