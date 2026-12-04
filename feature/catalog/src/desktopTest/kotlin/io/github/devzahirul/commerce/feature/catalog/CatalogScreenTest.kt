package io.github.devzahirul.commerce.feature.catalog

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.designsystem.theme.CommerceTheme
import io.github.devzahirul.commerce.core.testing.TestData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Screen tests drive the *stateless* composable with hand-built state: fast and exhaustive. */
@OptIn(ExperimentalTestApi::class)
class CatalogScreenTest {
    private val actions = mutableListOf<CatalogAction>()

    @Test
    fun rendersProductsAndCategories() =
        runComposeUiTest {
            val state =
                CatalogUiState(
                    categories = listOf(TestData.electronics, TestData.home),
                    products = listOf(TestData.product(id = "p1", title = "Ceramic Mug")),
                )
            var clicked: String? = null
            setContent { CommerceTheme { CatalogScreen(state, actions::add, onProductClick = { clicked = it }) } }

            onNodeWithText("Ceramic Mug").performClick()
            assertEquals("p1", clicked)
            onNodeWithText("Home").performClick()
            assertTrue(CatalogAction.CategorySelected(TestData.home.id) in actions)
        }

    @Test
    fun typingSendsQueryChanged() =
        runComposeUiTest {
            setContent { CommerceTheme { CatalogScreen(CatalogUiState(), actions::add, onProductClick = {}) } }
            onNodeWithTag("search").performTextInput("mug")
            assertTrue(actions.any { it is CatalogAction.QueryChanged })
        }

    @Test
    fun errorStateRetries() =
        runComposeUiTest {
            setContent { CommerceTheme { CatalogScreen(CatalogUiState(error = AppError.Network), actions::add, onProductClick = {}) } }
            onNodeWithText("You appear to be offline", substring = true).assertExists()
            onNodeWithText("Try again").performClick()
            assertEquals(listOf<CatalogAction>(CatalogAction.Retry), actions)
        }

    @Test
    fun emptyState() =
        runComposeUiTest {
            setContent { CommerceTheme { CatalogScreen(CatalogUiState(), actions::add, onProductClick = {}) } }
            onNodeWithText("No products found").assertExists()
        }

    @Test
    fun outOfStockDetailDisablesAddToCart() =
        runComposeUiTest {
            val state = ProductDetailUiState(product = TestData.product(stock = 0), isLoading = false)
            setContent { CommerceTheme { ProductDetailScreen(state, onAction = {}) } }
            onAllNodesWithText("Out of stock").assertCountEquals(2) // stock label + disabled button
            onNode(hasText("Out of stock") and hasClickAction()).assertIsNotEnabled()
        }
}
