package io.github.devzahirul.commerce.feature.orders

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.userMessage
import io.github.devzahirul.commerce.core.designsystem.component.ErrorState
import io.github.devzahirul.commerce.core.designsystem.component.LoadingState
import io.github.devzahirul.commerce.core.designsystem.component.PrimaryButton
import io.github.devzahirul.commerce.core.designsystem.icon.CommerceIcons
import io.github.devzahirul.commerce.core.model.Order
import io.github.devzahirul.commerce.core.model.OrderStatus
import io.github.devzahirul.commerce.feature.cart.PriceBreakdownTable
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun AccountRoute(
    onOrderClick: (String) -> Unit,
    onSignedOut: () -> Unit,
    viewModel: AccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSignedOut) { if (state.isSignedOut) onSignedOut() }
    AccountScreen(state, viewModel::onAction, onOrderClick)
}

@Composable
fun AccountScreen(
    state: AccountUiState,
    onAction: (AccountAction) -> Unit,
    onOrderClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                Text(state.user?.name ?: "Account", style = MaterialTheme.typography.headlineSmall)
                state.user?.email?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedButton(onClick = { onAction(AccountAction.SignOut) }, modifier = Modifier.padding(top = 8.dp)) { Text("Sign out") }
                Text("Your orders", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            }
        }
        when {
            state.isLoading -> item { LoadingState(Modifier.height(200.dp)) }
            state.error != null -> item { ErrorState(state.error.userMessage, { onAction(AccountAction.Retry) }, Modifier.height(260.dp)) }
            state.orders.isEmpty() -> item { Text("No orders yet.", modifier = Modifier.testTag("no-orders")) }
            else -> items(state.orders, key = { it.id.value }) { order -> OrderRow(order, onClick = { onOrderClick(order.id.value) }) }
        }
    }
}

@Composable
private fun OrderRow(
    order: Order,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(order.id.value, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${order.createdAt.formatDate()} · ${order.lines.sumOf { it.quantity }} items",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(order.breakdown.total.format(), style = MaterialTheme.typography.titleSmall)
                Text(order.status.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun OrderDetailRoute(
    orderId: String,
    isConfirmation: Boolean,
    onContinueShopping: () -> Unit,
) {
    val viewModel: OrderDetailViewModel = koinViewModel(key = orderId) { parametersOf(orderId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    OrderDetailScreen(state, isConfirmation, viewModel::retry, onContinueShopping)
}

@Composable
fun OrderDetailScreen(
    state: OrderDetailUiState,
    isConfirmation: Boolean,
    onRetry: () -> Unit,
    onContinueShopping: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val order = state.order
    when {
        state.isLoading -> {
            LoadingState(modifier)
        }

        order == null -> {
            ErrorState((state.error ?: AppError.NotFound).userMessage, onRetry, modifier)
        }

        else -> {
            Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                if (isConfirmation) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            CommerceIcons.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            "Thank you! Your order is placed.",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
                Text("Order ${order.id.value}", style = MaterialTheme.typography.headlineSmall)
                Text("${order.status.label} · ${order.createdAt.formatDate()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                order.lines.forEach { line ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text("${line.quantity} × ${line.title}", modifier = Modifier.weight(1f))
                        Text(line.lineTotal.format())
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                PriceBreakdownTable(order.breakdown)
                Spacer(Modifier.height(16.dp))
                Text("Ship to", style = MaterialTheme.typography.titleSmall)
                with(order.shippingAddress) {
                    Text(listOf(fullName, line1, line2, "$postalCode $city", country).filter { it.isNotBlank() }.joinToString("\n"))
                }
                if (isConfirmation) {
                    Spacer(Modifier.height(24.dp))
                    PrimaryButton("Continue shopping", onClick = onContinueShopping)
                }
            }
        }
    }
}

private val OrderStatus.label: String get() = name.lowercase().replaceFirstChar { it.uppercase() }

internal fun kotlin.time.Instant.formatDate(): String {
    val d = toLocalDateTime(TimeZone.currentSystemDefault()).date
    return "${d.year}-${d.month.ordinal.plus(1).toString().padStart(2, '0')}-${d.day.toString().padStart(2, '0')}"
}
