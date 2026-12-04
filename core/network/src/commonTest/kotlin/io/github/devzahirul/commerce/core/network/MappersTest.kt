package io.github.devzahirul.commerce.core.network

import io.github.devzahirul.commerce.core.model.Currency
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.OrderStatus
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.network.dto.AddressDto
import io.github.devzahirul.commerce.core.network.dto.OrderDto
import io.github.devzahirul.commerce.core.network.dto.OrderLineDto
import io.github.devzahirul.commerce.core.network.dto.PromotionDto
import io.github.devzahirul.commerce.core.network.dto.toDomain
import kotlin.test.Test
import kotlin.test.assertEquals

class MappersTest {
    private val order =
        OrderDto(
            id = "o1",
            createdAt = "2026-12-01T10:15:30Z",
            status = "SHIPPED",
            currency = "EUR",
            lines = listOf(OrderLineDto("p1", "Mug", 1_000, 2)),
            subtotalMinor = 2_000,
            discountMinor = 200,
            shippingMinor = 0,
            taxMinor = 144,
            totalMinor = 1_944,
            shippingAddress = AddressDto("A", "L", "", "C", "123", "DE"),
            shippingMethod = "EXPRESS",
            paymentMethod = "PAYPAL",
        )

    @Test
    fun `order maps money in its currency and totals`() {
        val o = order.toDomain()
        assertEquals(OrderStatus.SHIPPED, o.status)
        assertEquals(ShippingMethod.EXPRESS, o.shippingMethod)
        assertEquals(Money(1_944, Currency.EUR), o.breakdown.total)
        assertEquals(Money(2_000, Currency.EUR), o.lines.single().lineTotal)
    }

    @Test
    fun `unknown enum values degrade gracefully`() {
        val o = order.copy(status = "RETURN_REQUESTED", shippingMethod = "DRONE").toDomain()
        assertEquals(OrderStatus.PLACED, o.status)
        assertEquals(ShippingMethod.STANDARD, o.shippingMethod)
    }

    @Test
    fun `promotion types`() {
        assertEquals(Promotion.PercentOff("SAVE10", 1_000), PromotionDto("SAVE10", "PERCENT", 1_000).toDomain())
        assertEquals(
            Promotion.AmountOff("FLAT5", Money(500, Currency.USD)),
            PromotionDto("FLAT5", "AMOUNT", 500, "USD").toDomain(),
        )
    }
}
