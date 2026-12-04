package io.github.devzahirul.commerce.feature.catalog

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.model.ProductQuery
import io.github.devzahirul.commerce.core.model.SortOrder
import io.github.devzahirul.commerce.core.testing.FakeProductRepository
import io.github.devzahirul.commerce.core.testing.TestData
import io.github.devzahirul.commerce.core.testing.runViewModelTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogViewModelTest {
    private val products = (1..45).map { TestData.product(id = "p$it", title = if (it == 7) "Ceramic Mug" else "Item $it") }
    private val repo = FakeProductRepository(products, listOf(TestData.electronics, TestData.home), pageSize = 20)

    @Test
    fun `initial load shows loading then first page and categories`() =
        runViewModelTest {
            repo.gate = CompletableDeferred()
            val vm = CatalogViewModel(repo)
            runCurrent()
            assertTrue(vm.state.value.isLoading)

            repo.gate!!.complete(Unit)
            advanceUntilIdle()
            with(vm.state.value) {
                assertFalse(isLoading)
                assertEquals(20, products.size)
                assertEquals(2, categories.size)
                assertFalse(endReached)
            }
        }

    @Test
    fun `load more appends next page until the end`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            vm.onAction(CatalogAction.LoadMore)
            advanceUntilIdle()
            vm.onAction(CatalogAction.LoadMore)
            advanceUntilIdle()

            assertEquals(45, vm.state.value.products.size)
            assertTrue(vm.state.value.endReached)

            vm.onAction(CatalogAction.LoadMore)
            advanceUntilIdle()
            assertEquals(3, repo.requestedQueries.count { it.first == ProductQuery() }, "no request after end reached")
        }

    @Test
    fun `concurrent load more calls are coalesced`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            repeat(5) { vm.onAction(CatalogAction.LoadMore) }
            advanceUntilIdle()
            assertEquals(listOf(0, 1), repo.requestedQueries.map { it.second })
        }

    @Test
    fun `search is debounced and only the latest query is requested`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            repo.requestedQueries.clear()

            vm.onAction(CatalogAction.QueryChanged("m"))
            advanceTimeBy(100)
            vm.onAction(CatalogAction.QueryChanged("mu"))
            advanceTimeBy(100)
            vm.onAction(CatalogAction.QueryChanged("mug"))
            assertEquals("mug", vm.state.value.query, "text field updates immediately")
            advanceUntilIdle()

            assertEquals(listOf("mug"), repo.requestedQueries.map { it.first.search })
            assertEquals(
                listOf("Ceramic Mug"),
                vm.state.value.products
                    .map { it.title },
            )
        }

    @Test
    fun `a slow stale response never overwrites a newer one`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()

            repo.gate = CompletableDeferred() // first search hangs
            vm.onAction(CatalogAction.CategorySelected(TestData.home.id))
            runCurrent()
            repo.gate = null
            vm.onAction(CatalogAction.CategorySelected(null)) // user changes mind
            advanceUntilIdle()

            assertNull(vm.state.value.selectedCategory)
            assertEquals(20, vm.state.value.products.size)
        }

    @Test
    fun `category and sort reload from page zero`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            vm.onAction(CatalogAction.LoadMore)
            advanceUntilIdle()

            vm.onAction(CatalogAction.SortSelected(SortOrder.PRICE_LOW_TO_HIGH))
            advanceUntilIdle()

            val (query, page) = repo.requestedQueries.last()
            assertEquals(SortOrder.PRICE_LOW_TO_HIGH, query.sort)
            assertEquals(0, page)
            assertEquals(20, vm.state.value.products.size)
        }

    @Test
    fun `initial failure shows error and retry recovers`() =
        runViewModelTest {
            repo.failure = AppError.Network
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            assertEquals(AppError.Network, vm.state.value.error)
            assertTrue(
                vm.state.value.products
                    .isEmpty(),
            )

            repo.failure = null
            vm.onAction(CatalogAction.Retry)
            advanceUntilIdle()
            assertNull(vm.state.value.error)
            assertEquals(20, vm.state.value.products.size)
        }

    @Test
    fun `load more failure keeps loaded items and flags inline error`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            repo.failure = AppError.Network
            vm.onAction(CatalogAction.LoadMore)
            advanceUntilIdle()

            assertEquals(20, vm.state.value.products.size)
            assertTrue(vm.state.value.loadMoreFailed)
            assertNull(vm.state.value.error, "no full-screen error when content is visible")
        }

    @Test
    fun `refresh keeps content visible while reloading`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            repo.gate = CompletableDeferred()
            vm.onAction(CatalogAction.Refresh)
            runCurrent()
            assertTrue(vm.state.value.isRefreshing)
            assertEquals(20, vm.state.value.products.size)
            repo.gate!!.complete(Unit)
            advanceUntilIdle()
            assertFalse(vm.state.value.isRefreshing)
        }

    @Test
    fun `empty result is distinguishable from error`() =
        runViewModelTest {
            val vm = CatalogViewModel(repo)
            advanceUntilIdle()
            vm.onAction(CatalogAction.QueryChanged("zzz-no-match"))
            advanceUntilIdle()
            assertTrue(vm.state.value.isEmpty)
            assertNull(vm.state.value.error)
        }
}
