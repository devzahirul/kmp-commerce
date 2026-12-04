package io.github.devzahirul.commerce.feature.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.userMessage
import io.github.devzahirul.commerce.core.designsystem.component.ErrorState
import io.github.devzahirul.commerce.core.designsystem.component.LoadingState
import io.github.devzahirul.commerce.core.designsystem.component.PriceText
import io.github.devzahirul.commerce.core.designsystem.component.PrimaryButton
import io.github.devzahirul.commerce.core.designsystem.component.ProductImage
import io.github.devzahirul.commerce.core.designsystem.component.QuantityStepper
import io.github.devzahirul.commerce.core.designsystem.component.RatingRow
import io.github.devzahirul.commerce.core.designsystem.component.StockLabel
import io.github.devzahirul.commerce.core.model.Product
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ProductDetailRoute(
    productId: String,
    viewModel: ProductDetailViewModel = koinViewModel(key = productId) { parametersOf(productId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProductDetailScreen(state, viewModel::onAction)
}

@Composable
fun ProductDetailScreen(
    state: ProductDetailUiState,
    onAction: (ProductDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onAction(ProductDetailAction.MessageShown)
        }
    }
    Scaffold(modifier = modifier, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val product = state.product
        when {
            state.isLoading -> {
                LoadingState(Modifier.padding(padding))
            }

            product == null -> {
                ErrorState((state.error ?: AppError.NotFound).userMessage, onRetry = {
                    onAction(ProductDetailAction.Retry)
                }, Modifier.padding(padding))
            }

            else -> {
                ProductContent(product, state, onAction, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun ProductContent(
    product: Product,
    state: ProductDetailUiState,
    onAction: (ProductDetailAction) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Square on phones, capped on tablets/desktop so the purchase controls stay above the fold.
        ProductImage(
            product.imageUrl,
            contentDescription = product.title,
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).aspectRatio(1f, matchHeightConstraintsFirst = true),
        )
        Column(Modifier.padding(20.dp)) {
            Text(product.category.name.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(product.title, style = MaterialTheme.typography.headlineSmall)
            RatingRow(product.rating, product.ratingCount, Modifier.padding(vertical = 6.dp))
            PriceText(product.price)
            when {
                !product.isInStock -> StockLabel("Out of stock", isWarning = true)
                product.isLowStock -> StockLabel("Only ${product.stock} left — order soon", isWarning = true)
                else -> StockLabel("In stock", isWarning = false)
            }
            Spacer(Modifier.height(16.dp))
            Text(product.description, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(24.dp))
            if (product.isInStock) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Quantity", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    QuantityStepper(
                        quantity = state.quantity,
                        onDecrement = { onAction(ProductDetailAction.Decrement) },
                        onIncrement = { onAction(ProductDetailAction.Increment) },
                        canIncrement = state.canIncrement,
                        canDecrement = state.canDecrement,
                        itemLabel = product.title,
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            PrimaryButton(
                text = if (product.isInStock) "Add to cart" else "Out of stock",
                onClick = { onAction(ProductDetailAction.AddToCart) },
                enabled = state.canAddToCart,
                loading = state.isAddingToCart,
            )
        }
    }
}
