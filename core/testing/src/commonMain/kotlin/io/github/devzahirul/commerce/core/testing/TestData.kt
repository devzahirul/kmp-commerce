package io.github.devzahirul.commerce.core.testing

import io.github.devzahirul.commerce.core.model.Address
import io.github.devzahirul.commerce.core.model.CartItem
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
import io.github.devzahirul.commerce.core.model.Session
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.model.User
import kotlin.time.Instant

/** Object-mother style builders: tests state only what matters to them. */
object TestData {
    fun usd(cents: Long) = Money(cents, Currency.USD)

    val electronics = Category(CategoryId("electronics"), "Electronics")
    val home = Category(CategoryId("home"), "Home")

    fun product(
        id: String = "p1",
        title: String = "Product $id",
        priceCents: Long = 1_000,
        stock: Int = 10,
        category: Category = electronics,
        rating: Double = 4.2,
    ) = Product(
        id = ProductId(id),
        title = title,
        description = "Description of $title",
        price = usd(priceCents),
        imageUrl = "https://example.com/$id.png",
        category = category,
        rating = rating,
        ratingCount = 12,
        stock = stock,
    )

    fun cartItem(
        id: String = "p1",
        priceCents: Long = 1_000,
        quantity: Int = 1,
        stock: Int = 10,
    ) = CartItem(ProductId(id), "Product $id", "https://example.com/$id.png", usd(priceCents), quantity, stock)

    val user = User(id = "u1", email = "ada@example.com", name = "Ada Lovelace")
    val session = Session(token = "token-1", user = user)

    val address =
        Address(
            fullName = "Ada Lovelace",
            line1 = "12 Analytical St",
            city = "London",
            postalCode = "NW1 6XE",
            country = "UK",
        )

    fun order(
        id: String = "o1",
        totalCents: Long = 2_000,
        createdAt: Instant = Instant.fromEpochSeconds(1_700_000_000),
    ) = Order(
        id = OrderId(id),
        createdAt = createdAt,
        status = OrderStatus.PLACED,
        lines = listOf(OrderLine(ProductId("p1"), "Product p1", usd(totalCents), 1)),
        breakdown = PriceBreakdown(subtotal = usd(totalCents), discount = usd(0), shipping = usd(0), tax = usd(0)),
        shippingAddress = address,
        shippingMethod = ShippingMethod.STANDARD,
        paymentMethod = PaymentMethod.CARD,
    )
}
