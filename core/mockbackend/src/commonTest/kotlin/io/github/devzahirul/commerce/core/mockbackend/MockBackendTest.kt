package io.github.devzahirul.commerce.core.mockbackend

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.errorOrNull
import io.github.devzahirul.commerce.core.common.getOrNull
import io.github.devzahirul.commerce.core.network.CommerceApi
import io.github.devzahirul.commerce.core.network.NetworkConfig
import io.github.devzahirul.commerce.core.network.createHttpClient
import io.github.devzahirul.commerce.core.network.dto.AddressDto
import io.github.devzahirul.commerce.core.network.dto.CreateOrderRequestDto
import io.github.devzahirul.commerce.core.network.dto.OrderLineRequestDto
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration

/** Contract tests: exercise the fake server exactly as the app does, through [CommerceApi]. */
class MockBackendTest {
    private var token: String? = null

    private fun api(config: MockBackendConfig = MockBackendConfig(latency = Duration.ZERO, random = Random(1))): CommerceApi {
        val backend = MockBackend(config)
        return CommerceApi(createHttpClient(backend.engine, NetworkConfig(MockBackend.BASE_URL, maxRetries = 0)) { token })
    }

    private val address = AddressDto("Ada", "1 Main St", "", "Springfield", "12345", "US")

    private suspend fun CommerceApi.signIn() {
        token = login(MockBackend.DEMO_EMAIL, MockBackend.DEMO_PASSWORD).getOrNull()!!.token
    }

    private fun order(
        vararg lines: Pair<String, Int>,
        promo: String? = null,
        shipping: String = "STANDARD",
    ) = CreateOrderRequestDto(
        lines = lines.map { OrderLineRequestDto(it.first, it.second) },
        shippingAddress = address,
        shippingMethod = shipping,
        paymentMethod = "CARD",
        promoCode = promo,
    )

    @Test
    fun `demo user can log in and bad password is rejected`() =
        runTest {
            val api = api()
            assertNotNull(api.login(MockBackend.DEMO_EMAIL, MockBackend.DEMO_PASSWORD).getOrNull())
            assertEquals(AppError.Unauthorized, api.login(MockBackend.DEMO_EMAIL, "wrong").errorOrNull())
        }

    @Test
    fun `register creates an account and rejects duplicates with a field error`() =
        runTest {
            val api = api()
            assertEquals(
                "New User",
                api
                    .register("New User", "new@kmp.shop", "secret123")
                    .getOrNull()
                    ?.user
                    ?.name,
            )
            val dup = api.register("X", "NEW@kmp.shop", "secret123").errorOrNull()
            assertIs<AppError.Validation>(dup)
            assertTrue("email" in dup.fieldErrors)
        }

    @Test
    fun `products are paged deterministically`() =
        runTest {
            val api = api()
            val first = api.products(page = 0, pageSize = 20, search = null, categoryId = null, sort = null).getOrNull()!!
            val last = api.products(page = 2, pageSize = 20, search = null, categoryId = null, sort = null).getOrNull()!!
            assertEquals(46, first.total)
            assertEquals(20, first.items.size)
            assertEquals(6, last.items.size)
            assertEquals("p001", first.items.first().id)
        }

    @Test
    fun `search, category filter and sorting`() =
        runTest {
            val api = api()
            val books = api.products(0, 50, null, "books", "PRICE_LOW_TO_HIGH").getOrNull()!!.items
            assertTrue(books.all { it.category.id == "books" })
            assertEquals(books.sortedBy { it.priceMinor }, books)

            val kotlin = api.products(0, 50, "kotlin", null, null).getOrNull()!!.items
            assertEquals(listOf("Kotlin in Depth"), kotlin.map { it.title })
        }

    @Test
    fun `seed contains out-of-stock and low-stock products for UI states`() =
        runTest {
            val all = api().products(0, 50, null, null, null).getOrNull()!!.items
            assertTrue(all.any { it.stock == 0 })
            assertTrue(all.any { it.stock in 1..5 })
        }

    @Test
    fun `orders require authentication`() =
        runTest {
            assertEquals(AppError.Unauthorized, api().orders().errorOrNull())
        }

    @Test
    fun `order is priced by the server and decrements stock`() =
        runTest {
            val api = api()
            api.signIn()
            val product = api.product("p002").getOrNull()!!

            val placed = api.createOrder(order("p002" to 2, promo = "save10"), "key-1").getOrNull()!!

            assertEquals(product.priceMinor * 2, placed.subtotalMinor)
            // 10% rounded half-up, the same rule the client-side PriceCalculator uses.
            assertEquals((placed.subtotalMinor * 1_000 + 5_000) / 10_000, placed.discountMinor)
            assertEquals(placed.subtotalMinor - placed.discountMinor + placed.shippingMinor + placed.taxMinor, placed.totalMinor)
            assertEquals(product.stock - 2, api.product("p002").getOrNull()!!.stock)
            assertEquals(listOf(placed.id), api.orders().getOrNull()!!.map { it.id })
        }

    @Test
    fun `same idempotency key never creates a second order`() =
        runTest {
            val api = api()
            api.signIn()
            val stockBefore = api.product("p002").getOrNull()!!.stock

            val first = api.createOrder(order("p002" to 1), "same-key").getOrNull()!!
            val retry = api.createOrder(order("p002" to 1), "same-key").getOrNull()!!

            assertEquals(first.id, retry.id)
            assertEquals(1, api.orders().getOrNull()!!.size)
            assertEquals(stockBefore - 1, api.product("p002").getOrNull()!!.stock)
        }

    @Test
    fun `ordering more than stock is a conflict`() =
        runTest {
            val api = api()
            api.signIn()
            val stock = api.product("p002").getOrNull()!!.stock
            assertIs<AppError.Conflict>(api.createOrder(order("p002" to stock + 1), "k").errorOrNull())
        }

    @Test
    fun `invalid promo is a validation error on both endpoints`() =
        runTest {
            val api = api()
            api.signIn()
            assertIs<AppError.Validation>(api.promotion("NOPE").errorOrNull())
            assertIs<AppError.Validation>(api.createOrder(order("p002" to 1, promo = "NOPE"), "k").errorOrNull())
            assertEquals("SAVE10", api.promotion(" save10 ").getOrNull()?.code)
        }

    @Test
    fun `failure injection returns 503`() =
        runTest {
            val api = api(MockBackendConfig(latency = Duration.ZERO, failureRate = 1.0))
            assertEquals(AppError.Server(503), api.categories().errorOrNull())
        }

    @Test
    fun `offline mode surfaces as a network error`() =
        runTest {
            val backend = MockBackend(MockBackendConfig(latency = Duration.ZERO))
            val api = CommerceApi(createHttpClient(backend.engine, NetworkConfig(MockBackend.BASE_URL, maxRetries = 0)) { null })
            backend.isOnline = false
            assertEquals(AppError.Network, api.categories().errorOrNull())
            backend.isOnline = true
            assertNotNull(api.categories().getOrNull())
        }

    @Test
    fun `unknown product is 404`() =
        runTest {
            assertEquals(AppError.NotFound, api().product("nope").errorOrNull())
        }
}
