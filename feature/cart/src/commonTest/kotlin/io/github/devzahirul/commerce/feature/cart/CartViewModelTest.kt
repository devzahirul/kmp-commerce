package io.github.devzahirul.commerce.feature.cart

import app.cash.turbine.test
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.usecase.ObserveCartSummaryUseCase
import io.github.devzahirul.commerce.core.domain.usecase.UpdateCartQuantityUseCase
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.testing.FakeCartRepository
import io.github.devzahirul.commerce.core.testing.TestData
import io.github.devzahirul.commerce.core.testing.TestData.usd
import io.github.devzahirul.commerce.core.testing.runViewModelTest
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CartViewModelTest {
    private val cart = FakeCartRepository(listOf(TestData.cartItem(id = "a", priceCents = 1_000, quantity = 2, stock = 3)))

    private fun vm() = CartViewModel(ObserveCartSummaryUseCase(cart, PriceCalculator()), UpdateCartQuantityUseCase(cart))

    @Test
    fun `starts loading then shows summary`() =
        runViewModelTest {
            val vm = vm()
            vm.state.test {
                assertTrue(awaitItem().isLoading)
                val loaded = awaitItem()
                assertEquals(usd(2_000), loaded.summary!!.breakdown.subtotal)
                assertEquals(usd(499), loaded.summary.breakdown.shipping)
            }
        }

    @Test
    fun `increment respects stock and decrement to zero removes`() =
        runViewModelTest {
            val vm = vm()
            val collector = backgroundCollect(vm)
            advanceUntilIdle()

            vm.onAction(CartAction.Increment(ProductId("a")))
            vm.onAction(CartAction.Increment(ProductId("a")))
            advanceUntilIdle()
            assertEquals(
                3,
                cart
                    .current()
                    .items
                    .single()
                    .quantity,
            )

            repeat(3) { vm.onAction(CartAction.Decrement(ProductId("a"))) }
            advanceUntilIdle()
            assertTrue(cart.current().isEmpty)
            assertTrue(vm.state.value.isEmpty)
            collector.cancel()
        }

    @Test
    fun `remove deletes the line`() =
        runViewModelTest {
            val vm = vm()
            val collector = backgroundCollect(vm)
            advanceUntilIdle()
            vm.onAction(CartAction.Remove(ProductId("a")))
            advanceUntilIdle()
            assertTrue(cart.current().isEmpty)
            collector.cancel()
        }
}
