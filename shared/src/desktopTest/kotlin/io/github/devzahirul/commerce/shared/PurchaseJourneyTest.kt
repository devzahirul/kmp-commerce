package io.github.devzahirul.commerce.shared

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.devzahirul.commerce.core.database.JvmSqlDriverFactory
import io.github.devzahirul.commerce.core.database.SqlDriverFactory
import io.github.devzahirul.commerce.shared.di.AppConfig
import io.github.devzahirul.commerce.shared.di.appModules
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration

/**
 * End-to-end journey through the *real* app: production Koin graph, Ktor pipeline, in-process
 * mock backend, SQLite and Navigation 3. Only the platform driver is swapped for in-memory.
 */
@OptIn(ExperimentalTestApi::class)
class PurchaseJourneyTest {
    @BeforeTest
    fun startDi() {
        startKoin {
            modules(
                appModules(
                    AppConfig(mockLatency = Duration.ZERO),
                    platform =
                        module {
                            single<SqlDriverFactory> { JvmSqlDriverFactory(inMemory = true) }
                        },
                ),
            )
        }
    }

    @AfterTest
    fun stopDi() = stopKoin()

    /** Waits for content *and* for NavDisplay's transition animation to settle before interacting. */
    private fun ComposeUiTest.awaitText(
        text: String,
        substring: Boolean = false,
    ) {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    @Test
    fun browseAddToCartSignInAndPlaceOrder() =
        runComposeUiTest {
            setContent { App() }

            // Browse -> product detail
            awaitText("Wireless Earbuds")
            onNodeWithText("Wireless Earbuds").performClick()
            awaitText("Add to cart")
            onNodeWithContentDescription("Increase quantity of Wireless Earbuds").performScrollTo().performClick()
            onNode(hasText("Add to cart") and hasClickAction()).performScrollTo().performClick()
            // Durable outcome (badge) rather than the transient snackbar.
            waitUntil(timeoutMillis = 10_000) { onAllNodes(hasContentDescription("Cart, 2 items")).fetchSemanticsNodes().isNotEmpty() }

            // Cart badge + cart
            onNodeWithContentDescription("Cart, 2 items").performClick()
            awaitText("Checkout")
            onNode(hasText("Checkout") and hasClickAction()).performClick()

            // Checkout is auth-guarded -> login -> back to checkout
            awaitText("Welcome back")
            onNodeWithText("Use demo account").performClick()
            onNode(hasText("Sign in") and hasClickAction()).performClick()
            awaitText("Shipping address")

            // Fill address, apply promo, place order
            onNodeWithText("Full name").performTextInput("Ada Lovelace")
            onNodeWithText("Address line 1").performTextInput("12 Analytical St")
            onNodeWithText("City").performTextInput("London")
            onNodeWithText("Postal code").performTextInput("NW1 6XE")
            onNodeWithText("Country").performTextInput("UK")
            onNodeWithText("Code (try SAVE10)").performScrollTo().performTextInput("SAVE10")
            onNodeWithText("Apply").performClick()
            awaitText("Applied SAVE10")
            onNode(hasText("Place order", substring = true) and hasClickAction()).performScrollTo().performClick()

            // Confirmation; cart emptied; order visible in account
            awaitText("Thank you! Your order is placed.")
            onNodeWithContentDescription("Cart, 0 items").assertExists()
            onNodeWithText("Account").performClick()
            awaitText("ORD-", substring = true)
            onNodeWithTag("no-orders").assertDoesNotExist()
        }
}
