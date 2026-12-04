package io.github.devzahirul.commerce.feature.checkout

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.IdGenerator
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.usecase.PlaceOrderUseCase
import io.github.devzahirul.commerce.core.domain.validation.AddressValidator
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.testing.FakeAuthRepository
import io.github.devzahirul.commerce.core.testing.FakeCartRepository
import io.github.devzahirul.commerce.core.testing.FakeOrderRepository
import io.github.devzahirul.commerce.core.testing.TestData
import io.github.devzahirul.commerce.core.testing.TestData.usd
import io.github.devzahirul.commerce.core.testing.runViewModelTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CheckoutViewModelTest {
    private val auth = FakeAuthRepository(TestData.session)
    private val cart = FakeCartRepository(listOf(TestData.cartItem(id = "p1", priceCents = 3_000, quantity = 1)))
    private val orders = FakeOrderRepository().apply { promotions = mapOf("SAVE10" to Promotion.PercentOff("SAVE10", 1_000)) }
    private var counter = 0
    private val ids = IdGenerator { "key-${++counter}" }

    private fun TestScope.vm(): CheckoutViewModel =
        CheckoutViewModel(cart, orders, PlaceOrderUseCase(auth, cart, orders), PriceCalculator(), ids).also {
            it.fillAddress()
            advanceUntilIdle()
        }

    private fun CheckoutViewModel.fillAddress() {
        val a = TestData.address
        onAction(CheckoutAction.AddressChanged(AddressValidator.FIELD_FULL_NAME, a.fullName))
        onAction(CheckoutAction.AddressChanged(AddressValidator.FIELD_LINE1, a.line1))
        onAction(CheckoutAction.AddressChanged(AddressValidator.FIELD_CITY, a.city))
        onAction(CheckoutAction.AddressChanged(AddressValidator.FIELD_POSTAL_CODE, a.postalCode))
        onAction(CheckoutAction.AddressChanged(AddressValidator.FIELD_COUNTRY, a.country))
    }

    @Test
    fun `totals reflect cart and shipping method`() =
        runViewModelTest {
            val vm = vm()
            assertEquals(usd(499), vm.state.value.breakdown.shipping)
            vm.onAction(CheckoutAction.ShippingSelected(ShippingMethod.EXPRESS))
            assertEquals(usd(1_499), vm.state.value.breakdown.shipping)
        }

    @Test
    fun `valid promo updates totals, invalid shows error`() =
        runViewModelTest {
            val vm = vm()
            vm.onAction(CheckoutAction.PromoChanged("save10"))
            vm.onAction(CheckoutAction.ApplyPromo)
            advanceUntilIdle()
            assertEquals(usd(300), vm.state.value.breakdown.discount)

            vm.onAction(CheckoutAction.PromoChanged("BOGUS"))
            vm.onAction(CheckoutAction.ApplyPromo)
            advanceUntilIdle()
            assertTrue(vm.state.value.promoError != null)
            assertNull(vm.state.value.appliedPromotion, "an invalid code removes the previous discount")
        }

    @Test
    fun `place order succeeds and exposes the order id`() =
        runViewModelTest {
            val vm = vm()
            vm.onAction(CheckoutAction.PlaceOrder)
            advanceUntilIdle()
            assertEquals("order-key-1", vm.state.value.placedOrderId)
            assertTrue(cart.current().isEmpty)
        }

    @Test
    fun `address errors are shown per field and nothing is sent`() =
        runViewModelTest {
            val vm = vm()
            vm.onAction(CheckoutAction.AddressChanged(AddressValidator.FIELD_CITY, ""))
            vm.onAction(CheckoutAction.PlaceOrder)
            advanceUntilIdle()
            assertTrue(AddressValidator.FIELD_CITY in vm.state.value.fieldErrors)
            assertTrue(orders.placedRequests.isEmpty())
        }

    @Test
    fun `ambiguous failure keeps the idempotency key for the retry`() =
        runViewModelTest {
            val vm = vm()
            orders.placeOrderFailure = AppError.Network
            vm.onAction(CheckoutAction.PlaceOrder)
            advanceUntilIdle()
            orders.placeOrderFailure = null
            vm.onAction(CheckoutAction.PlaceOrder)
            advanceUntilIdle()

            val keys = orders.placedRequests.map { it.second }
            assertEquals(listOf("key-1", "key-1"), keys)
        }

    @Test
    fun `definitive rejection rotates the idempotency key`() =
        runViewModelTest {
            val vm = vm()
            orders.placeOrderFailure = AppError.Conflict("Only 1 left")
            vm.onAction(CheckoutAction.PlaceOrder)
            advanceUntilIdle()
            assertEquals("Only 1 left", vm.state.value.errorMessage)
            orders.placeOrderFailure = null
            vm.onAction(CheckoutAction.PlaceOrder)
            advanceUntilIdle()

            val (first, second) = orders.placedRequests.map { it.second }
            assertNotEquals(first, second)
        }

    @Test
    fun `double tap places a single order`() =
        runViewModelTest {
            val vm = vm()
            orders.gate = CompletableDeferred()
            vm.onAction(CheckoutAction.PlaceOrder)
            runCurrent()
            vm.onAction(CheckoutAction.PlaceOrder)
            orders.gate!!.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, orders.placedRequests.size)
        }

    @Test
    fun `expired session is surfaced as needs sign-in`() =
        runViewModelTest {
            val vm = vm()
            auth.logout()
            vm.onAction(CheckoutAction.PlaceOrder)
            advanceUntilIdle()
            assertTrue(vm.state.value.requiresSignIn)
        }
}
