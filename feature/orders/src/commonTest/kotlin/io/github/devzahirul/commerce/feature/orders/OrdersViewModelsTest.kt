package io.github.devzahirul.commerce.feature.orders

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.model.OrderId
import io.github.devzahirul.commerce.core.testing.FakeAuthRepository
import io.github.devzahirul.commerce.core.testing.FakeOrderRepository
import io.github.devzahirul.commerce.core.testing.TestData
import io.github.devzahirul.commerce.core.testing.runViewModelTest
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class OrdersViewModelsTest {
    private val auth = FakeAuthRepository(TestData.session)
    private val orders =
        FakeOrderRepository().apply {
            this.orders += TestData.order(id = "old", createdAt = Instant.fromEpochSeconds(1_000))
            this.orders += TestData.order(id = "new", createdAt = Instant.fromEpochSeconds(2_000))
        }

    @Test
    fun `account shows user and orders newest first`() =
        runViewModelTest {
            val vm = AccountViewModel(auth, orders)
            advanceUntilIdle()
            assertEquals(
                "Ada Lovelace",
                vm.state.value.user
                    ?.name,
            )
            assertEquals(
                listOf("new", "old"),
                vm.state.value.orders
                    .map { it.id.value },
            )
        }

    @Test
    fun `account error and retry`() =
        runViewModelTest {
            orders.failure = AppError.Network
            val vm = AccountViewModel(auth, orders)
            advanceUntilIdle()
            assertNotNull(vm.state.value.error)
            orders.failure = null
            vm.onAction(AccountAction.Retry)
            advanceUntilIdle()
            assertNull(vm.state.value.error)
            assertEquals(2, vm.state.value.orders.size)
        }

    @Test
    fun `sign out clears the session`() =
        runViewModelTest {
            val vm = AccountViewModel(auth, orders)
            advanceUntilIdle()
            vm.onAction(AccountAction.SignOut)
            advanceUntilIdle()
            assertNull(auth.session.value)
            assertTrue(vm.state.value.isSignedOut)
        }

    @Test
    fun `order detail loads by id`() =
        runViewModelTest {
            val vm = OrderDetailViewModel(OrderId("new"), orders)
            advanceUntilIdle()
            assertEquals(
                "new",
                vm.state.value.order
                    ?.id
                    ?.value,
            )
        }

    @Test
    fun `missing order shows not found`() =
        runViewModelTest {
            val vm = OrderDetailViewModel(OrderId("nope"), orders)
            advanceUntilIdle()
            assertEquals(AppError.NotFound, vm.state.value.error)
        }
}
