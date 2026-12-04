package io.github.devzahirul.commerce.core.domain.pricing

import io.github.devzahirul.commerce.core.model.Currency
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.PriceBreakdown
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.ShippingMethod

/** Business-configurable pricing rules (would come from remote config in production). */
@Suppress("MagicNumber") // These defaults *are* the named configuration.
data class PricingPolicy(
    val currency: Currency = Currency.USD,
    val freeShippingThreshold: Money = Money(5_000, Currency.USD),
    val standardShipping: Money = Money(499, Currency.USD),
    val expressShipping: Money = Money(1_499, Currency.USD),
    val taxBasisPoints: Int = 800,
)

/**
 * Pure function from (subtotal, shipping, promotion) to a [PriceBreakdown].
 *
 * Rules:
 * 1. Discount is applied to the subtotal and can never exceed it (no negative totals).
 * 2. Standard shipping is free when the *discounted* subtotal reaches the threshold;
 *    express is always charged; an empty cart ships for free.
 * 3. Tax is charged on the discounted goods value, rounded half-up.
 *
 * The client total is an *estimate* for display. The server re-prices authoritatively.
 */
class PriceCalculator(private val policy: PricingPolicy = PricingPolicy()) {
    fun calculate(
        subtotal: Money,
        shippingMethod: ShippingMethod = ShippingMethod.STANDARD,
        promotion: Promotion? = null,
    ): PriceBreakdown {
        val zero = Money.zero(subtotal.currency)
        val discount =
            when (promotion) {
                null -> zero
                is Promotion.PercentOff -> subtotal.percentOf(promotion.basisPoints)
                is Promotion.AmountOff -> promotion.amount
            }.coerceAtMost(subtotal)
        val goods = subtotal - discount
        val shipping =
            when {
                subtotal.isZero -> zero
                shippingMethod == ShippingMethod.EXPRESS -> policy.expressShipping
                goods >= policy.freeShippingThreshold -> zero
                else -> policy.standardShipping
            }
        val tax = goods.percentOf(policy.taxBasisPoints)
        return PriceBreakdown(subtotal = subtotal, discount = discount, shipping = shipping, tax = tax)
    }

    /** How much more the shopper must add for free standard shipping (null when already free). */
    fun amountToFreeShipping(goods: Money): Money? =
        if (goods.isZero || goods >= policy.freeShippingThreshold) null else policy.freeShippingThreshold - goods
}
