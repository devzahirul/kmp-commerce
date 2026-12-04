package io.github.devzahirul.commerce.feature.checkout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.devzahirul.commerce.core.designsystem.component.FormTextField
import io.github.devzahirul.commerce.core.designsystem.component.MinTouchTarget
import io.github.devzahirul.commerce.core.designsystem.component.PrimaryButton
import io.github.devzahirul.commerce.core.domain.validation.AddressValidator
import io.github.devzahirul.commerce.core.model.PaymentMethod
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.feature.cart.PriceBreakdownTable
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CheckoutRoute(
    onOrderPlaced: (String) -> Unit,
    onSignInRequired: () -> Unit,
    viewModel: CheckoutViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.placedOrderId) { state.placedOrderId?.let(onOrderPlaced) }
    LaunchedEffect(state.requiresSignIn) { if (state.requiresSignIn) onSignInRequired() }
    CheckoutScreen(state, viewModel::onAction)
}

@Composable
fun CheckoutScreen(
    state: CheckoutUiState,
    onAction: (CheckoutAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Section("Shipping address")
        AddressField(state, AddressValidator.FIELD_FULL_NAME, "Full name", state.address.fullName, onAction)
        AddressField(state, AddressValidator.FIELD_LINE1, "Address line 1", state.address.line1, onAction)
        AddressField(state, FIELD_LINE2, "Address line 2 (optional)", state.address.line2, onAction)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AddressField(state, AddressValidator.FIELD_CITY, "City", state.address.city, onAction, Modifier.weight(1f))
            AddressField(state, AddressValidator.FIELD_POSTAL_CODE, "Postal code", state.address.postalCode, onAction, Modifier.weight(1f))
        }
        AddressField(state, AddressValidator.FIELD_COUNTRY, "Country", state.address.country, onAction)

        Section("Delivery")
        Column(Modifier.selectableGroup()) {
            ChoiceRow("Standard (3–5 days)", state.shippingMethod == ShippingMethod.STANDARD) {
                onAction(CheckoutAction.ShippingSelected(ShippingMethod.STANDARD))
            }
            ChoiceRow("Express (1–2 days)", state.shippingMethod == ShippingMethod.EXPRESS) {
                onAction(CheckoutAction.ShippingSelected(ShippingMethod.EXPRESS))
            }
        }

        Section("Payment")
        Column(Modifier.selectableGroup()) {
            PaymentMethod.entries.forEach { method ->
                ChoiceRow(method.label, state.paymentMethod == method) { onAction(CheckoutAction.PaymentSelected(method)) }
            }
        }

        Section("Promo code")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormTextField(
                value = state.promoInput,
                onValueChange = { onAction(CheckoutAction.PromoChanged(it)) },
                label = "Code (try SAVE10)",
                error = state.promoError,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { onAction(CheckoutAction.ApplyPromo) }, enabled = !state.isApplyingPromo) { Text("Apply") }
        }
        state.appliedPromotion?.let {
            Text("Applied ${it.code}", color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("promo-applied"))
        }

        Section("Order summary")
        PriceBreakdownTable(state.breakdown)
        state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("checkout-error")) }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            text = "Place order · ${state.breakdown.total.format()}",
            onClick = { onAction(CheckoutAction.PlaceOrder) },
            enabled = !state.cart.isEmpty,
            loading = state.isPlacingOrder,
        )
    }
}

@Composable
private fun Section(title: String) = Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))

@Composable
private fun AddressField(
    state: CheckoutUiState,
    field: String,
    label: String,
    value: String,
    onAction: (CheckoutAction) -> Unit,
    modifier: Modifier = Modifier,
) = FormTextField(
    value = value,
    onValueChange = { onAction(CheckoutAction.AddressChanged(field, it)) },
    label = label,
    error = state.fieldErrors[field],
    keyboardType = if (field == AddressValidator.FIELD_POSTAL_CODE) KeyboardType.Ascii else KeyboardType.Text,
    modifier = modifier,
)

/** Whole row is the touch target, announced as a radio button (Role.RadioButton). */
@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect, role = Role.RadioButton).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(end = 8.dp).height(MinTouchTarget))
        Text(label)
    }
}

private val PaymentMethod.label: String
    get() =
        when (this) {
            PaymentMethod.CARD -> "Card (mock)"
            PaymentMethod.PAYPAL -> "PayPal (mock)"
            PaymentMethod.CASH_ON_DELIVERY -> "Cash on delivery"
        }
