package io.github.devzahirul.commerce.feature.orders

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.devzahirul.commerce.core.designsystem.theme.CommerceTheme
import io.github.devzahirul.commerce.core.testing.TestData
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OrdersScreensTest {
    @Test
    fun accountListsOrders() =
        runComposeUiTest {
            var clicked: String? = null
            val state = AccountUiState(user = TestData.user, orders = listOf(TestData.order(id = "ORD-1")), isLoading = false)
            setContent { CommerceTheme { AccountScreen(state, {}, { clicked = it }) } }
            onNodeWithText("ORD-1").performClick()
            assertEquals("ORD-1", clicked)
        }

    @Test
    fun emptyOrders() =
        runComposeUiTest {
            setContent { CommerceTheme { AccountScreen(AccountUiState(user = TestData.user, isLoading = false), {}, {}) } }
            onNodeWithTag("no-orders").assertExists()
        }

    @Test
    fun confirmationShowsThankYou() =
        runComposeUiTest {
            val state = OrderDetailUiState(order = TestData.order(id = "ORD-9"), isLoading = false)
            setContent { CommerceTheme { OrderDetailScreen(state, isConfirmation = true, onRetry = {}, onContinueShopping = {}) } }
            onNodeWithText("Thank you! Your order is placed.").assertExists()
            onNodeWithText("Order ORD-9").assertExists()
        }
}
