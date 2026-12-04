package io.github.devzahirul.commerce.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.devzahirul.commerce.core.designsystem.component.ErrorState
import io.github.devzahirul.commerce.core.designsystem.component.FormTextField
import io.github.devzahirul.commerce.core.designsystem.component.PrimaryButton
import io.github.devzahirul.commerce.core.designsystem.component.ProductCard
import io.github.devzahirul.commerce.core.designsystem.component.QuantityStepper
import io.github.devzahirul.commerce.core.designsystem.theme.CommerceTheme
import io.github.devzahirul.commerce.core.model.Category
import io.github.devzahirul.commerce.core.model.CategoryId
import io.github.devzahirul.commerce.core.model.Currency
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductId
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Compose UI tests run on the JVM desktop target: headless, ~1s each, no emulator.
 * They assert on semantics (what TalkBack/VoiceOver see), which doubles as an a11y check.
 */
@OptIn(ExperimentalTestApi::class)
class ComponentsTest {
    private fun product(stock: Int) =
        Product(
            ProductId("p1"),
            "Ceramic Mug",
            "",
            Money(1999, Currency.USD),
            "",
            Category(CategoryId("home"), "Home"),
            4.56,
            10,
            stock,
        )

    @Test
    fun quantityStepperAnnouncesActionsAndRespectsLimits() =
        runComposeUiTest {
            var increments = 0
            setContent {
                CommerceTheme {
                    QuantityStepper(quantity = 3, onDecrement = {}, onIncrement = { increments++ }, canIncrement = false, itemLabel = "Mug")
                }
            }
            onNodeWithContentDescription("Increase quantity of Mug").assertIsNotEnabled()
            onNodeWithContentDescription("Decrease quantity of Mug").assertIsEnabled()
            onNodeWithContentDescription("Quantity 3").assertExists()
            assertEquals(0, increments)
        }

    @Test
    fun productCardShowsPriceAndStockWarnings() =
        runComposeUiTest {
            setContent { CommerceTheme { ProductCard(product(stock = 2), onClick = {}) } }
            onNodeWithText("$19.99").assertExists()
            onNodeWithText("Only 2 left").assertExists()
            onNodeWithText("4.5 (10)").assertExists()
        }

    @Test
    fun outOfStockCard() =
        runComposeUiTest {
            setContent { CommerceTheme { ProductCard(product(stock = 0), onClick = {}) } }
            onNodeWithText("Out of stock").assertExists()
        }

    @Test
    fun errorStateRetries() =
        runComposeUiTest {
            var retried = false
            setContent { CommerceTheme { ErrorState("No connection", onRetry = { retried = true }) } }
            onNodeWithText("Try again").performClick()
            assertEquals(true, retried)
        }

    @Test
    fun loadingButtonIsDisabled() =
        runComposeUiTest {
            setContent { CommerceTheme { PrimaryButton("Pay", onClick = {}, loading = true) } }
            onNodeWithTag("loading", useUnmergedTree = true).assertDoesNotExist()
            onNodeWithText("Pay").assertDoesNotExist()
        }

    @Test
    fun formTextFieldPropagatesInputAndShowsError() =
        runComposeUiTest {
            var latest = ""
            setContent {
                CommerceTheme {
                    var value by mutableStateOf("")
                    FormTextField(value = value, onValueChange = {
                        value = it
                        latest = it
                    }, label = "Email", error = "Enter a valid email")
                }
            }
            onNodeWithText("Email").performTextInput("ada@example.com")
            waitForIdle()
            assertEquals("ada@example.com", latest)
            onNodeWithText("Enter a valid email").assertExists()
        }
}
