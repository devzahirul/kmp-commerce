package io.github.devzahirul.commerce.core.domain

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.errorOrNull
import io.github.devzahirul.commerce.core.domain.repository.OrderRequestLine
import io.github.devzahirul.commerce.core.domain.usecase.CheckoutDetails
import io.github.devzahirul.commerce.core.domain.usecase.PlaceOrderUseCase
import io.github.devzahirul.commerce.core.domain.validation.AddressValidator
import io.github.devzahirul.commerce.core.model.PaymentMethod
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.testing.FakeAuthRepository
import io.github.devzahirul.commerce.core.testing.FakeCartRepository
import io.github.devzahirul.commerce.core.testing.FakeOrderRepository
import io.github.devzahirul.commerce.core.testing.TestData
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlaceOrderUseCaseTest {
    private val auth = FakeAuthRepository(TestData.session)
    private val cart = FakeCartRepository(listOf(TestData.cartItem(id = "p1", quantity = 2)))
    private val orders = FakeOrderRepository()
    private val placeOrder = PlaceOrderUseCase(auth, cart, orders)

    private val details = CheckoutDetails(TestData.address, ShippingMethod.EXPRESS, PaymentMethod.CARD, promoCode = "  save10 ")

    @Test
    fun `places order with cart lines and clears cart on success`() =
        runTest {
            val result = placeOrder(details, idempotencyKey = "key-1")

            assertIs<AppResult.Success<*>>(result)
            val (request, key) = orders.placedRequests.single()
            assertEquals("key-1", key)
            assertEquals(listOf(OrderRequestLine(ProductId("p1"), 2)), request.lines)
            assertEquals(ShippingMethod.EXPRESS, request.shippingMethod)
            assertEquals("save10", request.promoCode, "promo code is trimmed")
            assertTrue(cart.current().isEmpty)
        }

    @Test
    fun `keeps the cart when the server rejects the order`() =
        runTest {
            orders.placeOrderFailure = AppError.Network

            val result = placeOrder(details, "key-1")

            assertEquals(AppError.Network, result.errorOrNull())
            assertFalse(cart.current().isEmpty, "a failed order must never lose the shopper's cart")
        }

    @Test
    fun `retry reuses the same idempotency key`() =
        runTest {
            orders.placeOrderFailure = AppError.Network
            placeOrder(details, "key-1")
            orders.placeOrderFailure = null
            placeOrder(details, "key-1")
            assertEquals(listOf("key-1", "key-1"), orders.placedRequests.map { it.second })
        }

    @Test
    fun `requires authentication`() =
        runTest {
            auth.logout()
            assertEquals(AppError.Unauthorized, placeOrder(details, "k").errorOrNull())
            assertTrue(orders.placedRequests.isEmpty())
        }

    @Test
    fun `rejects empty cart without calling the server`() =
        runTest {
            cart.clear()
            assertIs<AppError.Validation>(placeOrder(details, "k").errorOrNull())
            assertTrue(orders.placedRequests.isEmpty())
        }

    @Test
    fun `rejects invalid address with field errors`() =
        runTest {
            val error = placeOrder(details.copy(address = TestData.address.copy(city = "")), "k").errorOrNull()
            assertIs<AppError.Validation>(error)
            assertTrue(AddressValidator.FIELD_CITY in error.fieldErrors)
            assertTrue(orders.placedRequests.isEmpty())
        }

    @Test
    fun `blank promo code is sent as null`() =
        runTest {
            placeOrder(details.copy(promoCode = "   "), "k")
            assertEquals(
                null,
                orders.placedRequests
                    .single()
                    .first.promoCode,
            )
        }
}
