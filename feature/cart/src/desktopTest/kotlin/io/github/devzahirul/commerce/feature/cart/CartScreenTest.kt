package io.github.devzahirul.commerce.feature.cart

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.devzahirul.commerce.core.designsystem.theme.CommerceTheme
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.usecase.CartSummary
import io.github.devzahirul.commerce.core.model.Cart
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.testing.TestData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CartScreenTest {
    private val calculator = PriceCalculator()

    private fun state(vararg items: io.github.devzahirul.commerce.core.model.CartItem): CartUiState {
        val cart = Cart(items.toList())
        return CartUiState(CartSummary(cart, calculator.calculate(cart.subtotal), calculator.amountToFreeShipping(cart.subtotal)))
    }

    @Test
    fun showsBreakdownAndFreeShippingNudge() =
        runComposeUiTest {
            setContent { CommerceTheme { CartScreen(state(TestData.cartItem(priceCents = 2_000, quantity = 1)), {}, {}, {}, {}) } }
            onNodeWithTag("breakdown-Subtotal").assertTextEquals("$20.00")
            onNodeWithTag("breakdown-Shipping").assertTextEquals("$4.99")
            onNodeWithTag("breakdown-Total").assertTextEquals("$26.59")
            onNodeWithText("Add $30.00 more for free shipping").assertExists()
        }

    @Test
    fun freeShippingShownAsFree() =
        runComposeUiTest {
            setContent { CommerceTheme { CartScreen(state(TestData.cartItem(priceCents = 6_000)), {}, {}, {}, {}) } }
            onNodeWithTag("breakdown-Shipping").assertTextEquals("Free")
        }

    @Test
    fun lineActionsAndCheckout() =
        runComposeUiTest {
            val actions = mutableListOf<CartAction>()
            var checkedOut = false
            setContent { CommerceTheme { CartScreen(state(TestData.cartItem(id = "a")), actions::add, { checkedOut = true }, {}, {}) } }
            onNodeWithContentDescription("Remove Product a").performClick()
            onNodeWithContentDescription("Increase quantity of Product a").performClick()
            onNodeWithText("Checkout").performClick()
            assertEquals(listOf(CartAction.Remove(ProductId("a")), CartAction.Increment(ProductId("a"))), actions)
            assertTrue(checkedOut)
        }

    @Test
    fun emptyCartOffersBrowsing() =
        runComposeUiTest {
            var browsed = false
            setContent { CommerceTheme { CartScreen(state(), {}, {}, { browsed = true }, {}) } }
            onNodeWithText("Start shopping").performClick()
            assertTrue(browsed)
        }
}
