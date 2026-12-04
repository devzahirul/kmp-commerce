package io.github.devzahirul.commerce.feature.checkout

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.devzahirul.commerce.core.designsystem.theme.CommerceTheme
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.validation.AddressValidator
import io.github.devzahirul.commerce.core.model.Cart
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.testing.TestData
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CheckoutScreenTest {
    private val cart = Cart(listOf(TestData.cartItem(priceCents = 2_000)))
    private val state = CheckoutUiState(cart = cart, breakdown = PriceCalculator().calculate(cart.subtotal))

    @Test
    fun placeOrderButtonShowsTotal() =
        runComposeUiTest {
            setContent { CommerceTheme { CheckoutScreen(state, onAction = {}) } }
            onNodeWithText("Place order · $26.59").performScrollTo().assertExists()
        }

    @Test
    fun fieldErrorsAndServerErrorAreVisible() =
        runComposeUiTest {
            val withErrors =
                state.copy(
                    fieldErrors = mapOf(AddressValidator.FIELD_CITY to "City is required"),
                    errorMessage = "Only 1 left",
                )
            setContent { CommerceTheme { CheckoutScreen(withErrors, onAction = {}) } }
            onNodeWithText("City is required").assertExists()
            onNodeWithTag("checkout-error").performScrollTo().assertExists()
        }

    @Test
    fun selectingExpressSendsAction() =
        runComposeUiTest {
            val actions = mutableListOf<CheckoutAction>()
            setContent { CommerceTheme { CheckoutScreen(state, actions::add) } }
            onNodeWithText("Standard (3–5 days)").assertIsSelected()
            onNodeWithText("Express (1–2 days)").performScrollTo().performClick()
            assertTrue(CheckoutAction.ShippingSelected(ShippingMethod.EXPRESS) in actions)
        }
}
