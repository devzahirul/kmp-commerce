package io.github.devzahirul.commerce.core.data

import app.cash.turbine.test
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.testing.TestData
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class CartRepositoryImplTest {
    private var now = 1_000L
    private val clock =
        object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(now++)
        }

    private fun repo() = DataTestHarness(UnconfinedTestDispatcher()).let { CartRepositoryImpl(it.database, it.dispatchers, clock) }

    @Test
    fun `upsert inserts then updates without reordering lines`() =
        runTest {
            val repo = repo()
            repo.upsert(TestData.cartItem(id = "a", quantity = 1))
            repo.upsert(TestData.cartItem(id = "b", quantity = 1))
            repo.upsert(TestData.cartItem(id = "a", quantity = 5))

            val items = repo.current().items
            assertEquals(listOf("a", "b"), items.map { it.productId.value }, "updating 'a' must keep its position")
            assertEquals(5, items.first().quantity)
        }

    @Test
    fun `cart flow emits on every change`() =
        runTest {
            val repo = repo()
            repo.cart.test {
                assertTrue(awaitItem().isEmpty)
                repo.upsert(TestData.cartItem(id = "a", priceCents = 250, quantity = 2))
                assertEquals(TestData.usd(500), awaitItem().subtotal)
                repo.remove(ProductId("a"))
                assertTrue(awaitItem().isEmpty)
            }
        }

    @Test
    fun `clear empties the cart`() =
        runTest {
            val repo = repo()
            repo.upsert(TestData.cartItem(id = "a"))
            repo.upsert(TestData.cartItem(id = "b"))
            repo.clear()
            assertTrue(repo.current().isEmpty)
        }

    @Test
    fun `money round-trips through SQLite exactly`() =
        runTest {
            val repo = repo()
            val item = TestData.cartItem(id = "a", priceCents = 1_999, quantity = 3)
            repo.upsert(item)
            assertEquals(item, repo.current().items.single())
        }
}
