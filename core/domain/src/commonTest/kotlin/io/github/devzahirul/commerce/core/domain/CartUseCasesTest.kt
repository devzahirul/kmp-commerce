package io.github.devzahirul.commerce.core.domain

import app.cash.turbine.test
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.usecase.AddToCartUseCase
import io.github.devzahirul.commerce.core.domain.usecase.ObserveCartSummaryUseCase
import io.github.devzahirul.commerce.core.domain.usecase.UpdateCartQuantityUseCase
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.testing.FakeCartRepository
import io.github.devzahirul.commerce.core.testing.TestData
import io.github.devzahirul.commerce.core.testing.TestData.usd
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CartUseCasesTest {
    private val cart = FakeCartRepository()
    private val addToCart = AddToCartUseCase(cart)
    private val updateQuantity = UpdateCartQuantityUseCase(cart)

    @Test
    fun `adding a new product creates a line with a price snapshot`() =
        runTest {
            val result = addToCart(TestData.product(id = "p1", priceCents = 1_299), quantity = 2)

            assertEquals(AppResult.Success(2), result)
            val line = cart.current().items.single()
            assertEquals(ProductId("p1"), line.productId)
            assertEquals(usd(1_299), line.unitPrice)
            assertEquals(2, line.quantity)
        }

    @Test
    fun `adding an existing product merges quantities`() =
        runTest {
            addToCart(TestData.product(id = "p1"))
            addToCart(TestData.product(id = "p1"), quantity = 2)
            assertEquals(
                3,
                cart
                    .current()
                    .items
                    .single()
                    .quantity,
            )
        }

    @Test
    fun `cannot exceed stock`() =
        runTest {
            addToCart(TestData.product(stock = 2), quantity = 2)
            val result = addToCart(TestData.product(stock = 2), quantity = 1)

            assertIs<AppError.Conflict>((result as AppResult.Failure).error)
            assertEquals(
                2,
                cart
                    .current()
                    .items
                    .single()
                    .quantity,
                "cart must be unchanged on failure",
            )
        }

    @Test
    fun `out of stock product is rejected`() =
        runTest {
            val result = addToCart(TestData.product(stock = 0))
            assertIs<AppResult.Failure>(result)
            assertTrue(cart.current().isEmpty)
        }

    @Test
    fun `setting quantity to zero removes the line`() =
        runTest {
            cart.upsert(TestData.cartItem(id = "p1", quantity = 3))
            updateQuantity(ProductId("p1"), 0)
            assertTrue(cart.current().isEmpty)
        }

    @Test
    fun `quantity is clamped to stock`() =
        runTest {
            cart.upsert(TestData.cartItem(id = "p1", quantity = 1, stock = 4))
            updateQuantity(ProductId("p1"), 99)
            assertEquals(
                4,
                cart
                    .current()
                    .items
                    .single()
                    .quantity,
            )
        }

    @Test
    fun `adjust applies deltas to the persisted quantity`() =
        runTest {
            cart.upsert(TestData.cartItem(id = "p1", quantity = 3, stock = 5))
            repeat(3) { updateQuantity.adjust(ProductId("p1"), -1) }
            assertTrue(cart.current().isEmpty, "three decrements from 3 must remove the line")
        }

    @Test
    fun `updating an unknown product is a no-op`() =
        runTest {
            updateQuantity(ProductId("missing"), 3)
            assertTrue(cart.current().isEmpty)
        }

    @Test
    fun `cart summary recalculates on every change`() =
        runTest {
            val observe = ObserveCartSummaryUseCase(cart, PriceCalculator())
            observe().test {
                assertEquals(usd(0), awaitItem().breakdown.total)

                cart.upsert(TestData.cartItem(id = "p1", priceCents = 2_000, quantity = 1))
                val summary = awaitItem()
                assertEquals(usd(2_000), summary.breakdown.subtotal)
                assertEquals(usd(3_000), summary.amountToFreeShipping)

                cart.upsert(TestData.cartItem(id = "p1", priceCents = 2_000, quantity = 3))
                assertEquals(null, awaitItem().amountToFreeShipping)
            }
        }
}
