package io.github.devzahirul.commerce.core.model

import kotlin.jvm.JvmInline
import kotlin.time.Instant

data class Address(
    val fullName: String,
    val line1: String,
    val line2: String = "",
    val city: String,
    val postalCode: String,
    val country: String,
)

enum class ShippingMethod { STANDARD, EXPRESS }

enum class PaymentMethod { CARD, PAYPAL, CASH_ON_DELIVERY }

sealed interface Promotion {
    val code: String

    data class PercentOff(override val code: String, val basisPoints: Int) : Promotion

    data class AmountOff(override val code: String, val amount: Money) : Promotion
}

@JvmInline value class OrderId(val value: String)

enum class OrderStatus { PLACED, PAID, SHIPPED, DELIVERED, CANCELLED }

data class OrderLine(val productId: ProductId, val title: String, val unitPrice: Money, val quantity: Int) {
    val lineTotal: Money get() = unitPrice * quantity
}

data class Order(
    val id: OrderId,
    val createdAt: Instant,
    val status: OrderStatus,
    val lines: List<OrderLine>,
    val breakdown: PriceBreakdown,
    val shippingAddress: Address,
    val shippingMethod: ShippingMethod,
    val paymentMethod: PaymentMethod,
)
