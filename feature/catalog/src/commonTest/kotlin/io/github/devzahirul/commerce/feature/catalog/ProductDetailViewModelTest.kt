package io.github.devzahirul.commerce.feature.catalog

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.domain.usecase.AddToCartUseCase
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.testing.FakeCartRepository
import io.github.devzahirul.commerce.core.testing.FakeProductRepository
import io.github.devzahirul.commerce.core.testing.TestData
import io.github.devzahirul.commerce.core.testing.runViewModelTest
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProductDetailViewModelTest {
    private val repo = FakeProductRepository(listOf(TestData.product(id = "p1", stock = 3), TestData.product(id = "sold-out", stock = 0)))
    private val cart = FakeCartRepository()

    private fun vm(id: String = "p1") = ProductDetailViewModel(ProductId(id), repo, AddToCartUseCase(cart))

    @Test
    fun `loads product`() =
        runViewModelTest {
            val vm = vm()
            advanceUntilIdle()
            assertEquals(
                "p1",
                vm.state.value.product
                    ?.id
                    ?.value,
            )
            assertEquals(1, vm.state.value.quantity)
        }

    @Test
    fun `quantity is bounded by 1 and stock`() =
        runViewModelTest {
            val vm = vm()
            advanceUntilIdle()
            vm.onAction(ProductDetailAction.Decrement)
            assertEquals(1, vm.state.value.quantity)
            repeat(10) { vm.onAction(ProductDetailAction.Increment) }
            assertEquals(3, vm.state.value.quantity)
            assertFalse(vm.state.value.canIncrement)
        }

    @Test
    fun `add to cart adds selected quantity and confirms`() =
        runViewModelTest {
            val vm = vm()
            advanceUntilIdle()
            vm.onAction(ProductDetailAction.Increment)
            vm.onAction(ProductDetailAction.AddToCart)
            advanceUntilIdle()

            assertEquals(
                2,
                cart
                    .current()
                    .items
                    .single()
                    .quantity,
            )
            assertEquals("Added 2 to cart", vm.state.value.message)
            vm.onAction(ProductDetailAction.MessageShown)
            assertNull(vm.state.value.message)
        }

    @Test
    fun `exceeding stock across adds shows the domain error`() =
        runViewModelTest {
            val vm = vm()
            advanceUntilIdle()
            repeat(2) { vm.onAction(ProductDetailAction.Increment) }
            vm.onAction(ProductDetailAction.AddToCart)
            advanceUntilIdle()
            vm.onAction(ProductDetailAction.AddToCart)
            advanceUntilIdle()
            assertTrue(
                vm.state.value.message!!
                    .startsWith("Only 3"),
            )
        }

    @Test
    fun `out of stock disables add`() =
        runViewModelTest {
            val vm = vm("sold-out")
            advanceUntilIdle()
            assertFalse(vm.state.value.canAddToCart)
        }

    @Test
    fun `not found and retry`() =
        runViewModelTest {
            repo.failure = AppError.Network
            val vm = vm()
            advanceUntilIdle()
            assertNotNull(vm.state.value.error)
            repo.failure = null
            vm.onAction(ProductDetailAction.Retry)
            advanceUntilIdle()
            assertNull(vm.state.value.error)
            assertNotNull(vm.state.value.product)
        }
}
