package io.github.devzahirul.commerce.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.devzahirul.commerce.core.model.Product

@Composable
fun ProductCard(
    product: Product,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(onClick = onClick, modifier = modifier.testTag("product-${product.id.value}")) {
        Column {
            ProductImage(product.imageUrl, contentDescription = null, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            Column(Modifier.padding(12.dp)) {
                Text(product.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                RatingRow(product.rating, product.ratingCount, Modifier.padding(vertical = 4.dp))
                PriceText(product.price)
                when {
                    !product.isInStock -> StockLabel("Out of stock", isWarning = true)
                    product.isLowStock -> StockLabel("Only ${product.stock} left", isWarning = true)
                }
            }
        }
    }
}

@Composable
fun StockLabel(
    text: String,
    isWarning: Boolean,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 2.dp),
    )
}
