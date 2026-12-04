package io.github.devzahirul.commerce.core.data

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.errorOrNull
import io.github.devzahirul.commerce.core.common.getOrNull
import io.github.devzahirul.commerce.core.domain.repository.OrderRequest
import io.github.devzahirul.commerce.core.domain.repository.OrderRequestLine
import io.github.devzahirul.commerce.core.mockbackend.MockBackend
import io.github.devzahirul.commerce.core.model.PaymentMethod
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.Session
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.model.User
import io.github.devzahirul.commerce.core.testing.TestData
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AuthAndOrderRepositoryImplTest {
    private val h = DataTestHarness(UnconfinedTestDispatcher())
    private val auth = AuthRepositoryImpl(h.api, h.sessionStore)
    private val orders = OrderRepositoryImpl(h.api, h.sessionStore)

    private val request =
        OrderRequest(
            lines = listOf(OrderRequestLine(ProductId("p002"), 1)),
            shippingAddress = TestData.address,
            shippingMethod = ShippingMethod.STANDARD,
            paymentMethod = PaymentMethod.CARD,
            promoCode = null,
        )

    @Test
    fun `login stores the session and logout clears it`() =
        runTest {
            auth.login(" ${MockBackend.DEMO_EMAIL} ", MockBackend.DEMO_PASSWORD)
            assertEquals(
                MockBackend.DEMO_EMAIL,
                auth.session.value
                    ?.user
                    ?.email,
            )
            auth.logout()
            assertNull(auth.session.value)
        }

    @Test
    fun `failed login leaves no session`() =
        runTest {
            assertEquals(AppError.Unauthorized, auth.login(MockBackend.DEMO_EMAIL, "nope").errorOrNull())
            assertNull(auth.session.value)
        }

    @Test
    fun `register signs the user in`() =
        runTest {
            auth.register("Grace", "grace@kmp.shop", "hopper123")
            assertEquals(
                "Grace",
                auth.session.value
                    ?.user
                    ?.name,
            )
        }

    @Test
    fun `placed order appears in history and detail`() =
        runTest {
            auth.login(MockBackend.DEMO_EMAIL, MockBackend.DEMO_PASSWORD)
            val order = orders.placeOrder(request, "k1").getOrNull()!!

            assertEquals(listOf(order.id), orders.getOrders().getOrNull()!!.map { it.id })
            assertEquals(order, orders.getOrder(order.id).getOrNull())
        }

    @Test
    fun `401 from the server clears a stale session`() =
        runTest {
            h.sessionStore.save(Session("revoked-token", User("u", "x@y.z", "X")))
            assertEquals(AppError.Unauthorized, orders.getOrders().errorOrNull())
            assertNull(h.sessionStore.session.value)
        }

    @Test
    fun `promo validation maps to domain promotion`() =
        runTest {
            assertIs<Promotion.PercentOff>(orders.validatePromo("welcome20").getOrNull())
            assertNotNull(orders.validatePromo("bogus").errorOrNull())
        }
}
