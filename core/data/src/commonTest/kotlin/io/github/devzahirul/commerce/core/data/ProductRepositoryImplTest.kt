package io.github.devzahirul.commerce.core.data

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.errorOrNull
import io.github.devzahirul.commerce.core.common.getOrNull
import io.github.devzahirul.commerce.core.model.CategoryId
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.model.ProductQuery
import io.github.devzahirul.commerce.core.model.SortOrder
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProductRepositoryImplTest {
    private fun harness() = DataTestHarness(UnconfinedTestDispatcher())

    private fun repo(h: DataTestHarness) = ProductRepositoryImpl(h.api, h.database, h.dispatchers)

    @Test
    fun `pages through the catalog until hasNext is false`() =
        runTest {
            val repo = repo(harness())
            val pages =
                buildList {
                    var page = 0
                    do {
                        val next = repo.getProducts(ProductQuery(), page++).getOrNull()!!
                        add(next)
                    } while (next.hasNext)
                }
            assertEquals(46, pages.sumOf { it.items.size })
            assertTrue(pages.dropLast(1).all { it.hasNext })
            assertFalse(pages.last().hasNext)
        }

    @Test
    fun `query maps to filtered, sorted results`() =
        runTest {
            val items =
                repo(harness())
                    .getProducts(ProductQuery(categoryId = CategoryId("sports"), sort = SortOrder.PRICE_HIGH_TO_LOW), 0)
                    .getOrNull()!!
                    .items
            assertTrue(items.isNotEmpty())
            assertTrue(items.all { it.category.id == CategoryId("sports") })
            assertEquals(items.sortedByDescending { it.price.amountMinor }, items)
        }

    @Test
    fun `offline falls back to the cached first page`() =
        runTest {
            val h = harness()
            val repo = repo(h)
            val online = repo.getProducts(ProductQuery(), 0).getOrNull()!!

            h.backend.isOnline = false
            val offline = repo.getProducts(ProductQuery(), 0).getOrNull()!!

            assertEquals(online.items, offline.items)
            assertFalse(offline.hasNext, "no pagination while offline")
        }

    @Test
    fun `offline with empty cache surfaces the network error`() =
        runTest {
            val h = harness()
            h.backend.isOnline = false
            assertEquals(AppError.Network, repo(h).getProducts(ProductQuery(), 0).errorOrNull())
        }

    @Test
    fun `filtered queries are never served from cache`() =
        runTest {
            val h = harness()
            val repo = repo(h)
            repo.getProducts(ProductQuery(), 0)
            h.backend.isOnline = false
            assertEquals(AppError.Network, repo.getProducts(ProductQuery(search = "mug"), 0).errorOrNull())
        }

    @Test
    fun `product detail falls back to cache when offline`() =
        runTest {
            val h = harness()
            val repo = repo(h)
            repo.getProducts(ProductQuery(), 0)
            h.backend.isOnline = false
            assertEquals("Wireless Earbuds", repo.getProduct(ProductId("p001")).getOrNull()?.title)
        }

    @Test
    fun `categories load`() =
        runTest {
            assertEquals(5, repo(harness()).getCategories().getOrNull()?.size)
        }
}
