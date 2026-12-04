package io.github.devzahirul.commerce.core.network.dto

import io.github.devzahirul.commerce.core.model.Address
import io.github.devzahirul.commerce.core.model.Category
import io.github.devzahirul.commerce.core.model.CategoryId
import io.github.devzahirul.commerce.core.model.Currency
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.Order
import io.github.devzahirul.commerce.core.model.OrderId
import io.github.devzahirul.commerce.core.model.OrderLine
import io.github.devzahirul.commerce.core.model.OrderStatus
import io.github.devzahirul.commerce.core.model.PaymentMethod
import io.github.devzahirul.commerce.core.model.PriceBreakdown
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.Session
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.model.User
import kotlin.time.Instant

/*
 * Mappers are total and tolerant: an unknown enum value from a newer backend degrades to a safe
 * default instead of crashing old app versions still installed on users' phones.
 */

fun currencyOf(code: String): Currency = Currency.entries.firstOrNull { it.name == code } ?: Currency.USD

fun CategoryDto.toDomain() = Category(CategoryId(id), name)

fun ProductDto.toDomain(): Product =
    Product(
        id = ProductId(id),
        title = title,
        description = description,
        price = Money(priceMinor, currencyOf(currency)),
        imageUrl = imageUrl,
        category = category.toDomain(),
        rating = rating,
        ratingCount = ratingCount,
        stock = stock.coerceAtLeast(0),
    )

fun AuthResponseDto.toDomain() = Session(token = token, user = User(user.id, user.email, user.name))

fun Address.toDto() = AddressDto(fullName, line1, line2, city, postalCode, country)

fun AddressDto.toDomain() = Address(fullName, line1, line2, city, postalCode, country)

fun OrderDto.toDomain(): Order {
    val cur = currencyOf(currency)
    return Order(
        id = OrderId(id),
        createdAt = Instant.parse(createdAt),
        status = enumOrDefault(status, OrderStatus.PLACED),
        lines = lines.map { OrderLine(ProductId(it.productId), it.title, Money(it.unitPriceMinor, cur), it.quantity) },
        breakdown =
            PriceBreakdown(
                subtotal = Money(subtotalMinor, cur),
                discount = Money(discountMinor, cur),
                shipping = Money(shippingMinor, cur),
                tax = Money(taxMinor, cur),
            ),
        shippingAddress = shippingAddress.toDomain(),
        shippingMethod = enumOrDefault(shippingMethod, ShippingMethod.STANDARD),
        paymentMethod = enumOrDefault(paymentMethod, PaymentMethod.CARD),
    )
}

fun PromotionDto.toDomain(): Promotion =
    when (type) {
        PromotionDto.TYPE_AMOUNT -> Promotion.AmountOff(code, Money(value, currencyOf(currency ?: "USD")))
        else -> Promotion.PercentOff(code, value.toInt())
    }

inline fun <reified E : Enum<E>> enumOrDefault(
    name: String,
    default: E,
): E = enumValues<E>().firstOrNull { it.name == name } ?: default
