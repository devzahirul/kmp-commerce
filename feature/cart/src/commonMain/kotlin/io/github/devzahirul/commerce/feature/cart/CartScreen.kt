package io.github.devzahirul.commerce.feature.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.devzahirul.commerce.core.designsystem.component.EmptyState
import io.github.devzahirul.commerce.core.designsystem.component.LoadingState
import io.github.devzahirul.commerce.core.designsystem.component.PriceText
import io.github.devzahirul.commerce.core.designsystem.component.PrimaryButton
import io.github.devzahirul.commerce.core.designsystem.component.ProductImage
import io.github.devzahirul.commerce.core.designsystem.component.QuantityStepper
import io.github.devzahirul.commerce.core.designsystem.icon.CommerceIcons
import io.github.devzahirul.commerce.core.domain.usecase.CartSummary
import io.github.devzahirul.commerce.core.model.CartItem
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.PriceBreakdown
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CartRoute(
    onCheckout: () -> Unit,
    onBrowse: () -> Unit,
    onProductClick: (String) -> Unit,
    viewModel: CartViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CartScreen(state, viewModel::onAction, onCheckout, onBrowse, onProductClick)
}

@Composable
fun CartScreen(
    state: CartUiState,
    onAction: (CartAction) -> Unit,
    onCheckout: () -> Unit,
    onBrowse: () -> Unit,
    onProductClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = state.summary
    when {
        summary == null -> {
            LoadingState(modifier)
        }

        summary.cart.isEmpty -> {
            EmptyState("Your cart is empty", "Find something you love.", modifier, "Start shopping", onBrowse)
        }

        else -> {
            Column(modifier.fillMaxSize()) {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(summary.cart.items, key = { it.productId.value }) { item -> CartLine(item, onAction, onProductClick) }
                }
                CheckoutPanel(summary, onCheckout)
            }
        }
    }
}

@Composable
private fun CartLine(
    item: CartItem,
    onAction: (CartAction) -> Unit,
    onProductClick: (String) -> Unit,
) {
    Row(Modifier.fillMaxWidth().testTag("cart-line-${item.productId.value}"), verticalAlignment = Alignment.CenterVertically) {
        ProductImage(item.imageUrl, null, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            PriceText(item.lineTotal)
            QuantityStepper(
                quantity = item.quantity,
                onDecrement = { onAction(CartAction.Decrement(item.productId)) },
                onIncrement = { onAction(CartAction.Increment(item.productId)) },
                canIncrement = item.canIncrement,
                canDecrement = true,
                itemLabel = item.title,
            )
        }
        IconButton(onClick = { onAction(CartAction.Remove(item.productId)) }) {
            Icon(CommerceIcons.Delete, contentDescription = "Remove ${item.title}")
        }
    }
}

@Composable
private fun CheckoutPanel(
    summary: CartSummary,
    onCheckout: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.padding(20.dp)) {
            summary.amountToFreeShipping?.let {
                Text(
                    "Add ${it.format()} more for free shipping",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            PriceBreakdownTable(summary.breakdown)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Checkout", onClick = onCheckout)
        }
    }
}

/** Shared with checkout & order screens via copy is avoided: this is the canonical breakdown table. */
@Composable
fun PriceBreakdownTable(
    breakdown: PriceBreakdown,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        BreakdownRow("Subtotal", breakdown.subtotal)
        if (!breakdown.discount.isZero) BreakdownRow("Discount", Money(-breakdown.discount.amountMinor, breakdown.discount.currency))
        BreakdownRow("Shipping", breakdown.shipping, zeroLabel = "Free")
        BreakdownRow("Estimated tax", breakdown.tax)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        BreakdownRow("Total", breakdown.total, emphasize = true)
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    amount: Money,
    zeroLabel: String? = null,
    emphasize: Boolean = false,
) {
    val style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = style, modifier = Modifier.weight(1f))
        Text(
            if (amount.isZero && zeroLabel != null) zeroLabel else amount.format(),
            style = style,
            fontWeight = if (emphasize) FontWeight.Bold else null,
            modifier = Modifier.testTag("breakdown-$label"),
        )
    }
}
