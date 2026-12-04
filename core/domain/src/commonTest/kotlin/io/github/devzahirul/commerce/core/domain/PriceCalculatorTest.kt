package io.github.devzahirul.commerce.core.domain

import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.pricing.PricingPolicy
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.testing.TestData.usd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PriceCalculatorTest {
    // Policy: free standard shipping from $50, standard $4.99, express $14.99, tax 8%.
    private val calculator = PriceCalculator(PricingPolicy())

    @Test
    fun `empty cart costs nothing`() {
        val b = calculator.calculate(usd(0))
        assertEquals(usd(0), b.total)
        assertEquals(usd(0), b.shipping)
    }

    @Test
    fun `standard shipping charged below threshold`() {
        val b = calculator.calculate(usd(2_000))
        assertEquals(usd(499), b.shipping)
        assertEquals(usd(160), b.tax) // 8% of $20.00
        assertEquals(usd(2_659), b.total)
    }

    @Test
    fun `standard shipping is free exactly at the threshold`() {
        assertEquals(usd(0), calculator.calculate(usd(5_000)).shipping)
        assertEquals(usd(499), calculator.calculate(usd(4_999)).shipping)
    }

    @Test
    fun `express shipping is always charged`() {
        assertEquals(usd(1_499), calculator.calculate(usd(10_000), ShippingMethod.EXPRESS).shipping)
    }

    @Test
    fun `percent promotion reduces goods value and tax`() {
        val b = calculator.calculate(usd(10_000), promotion = Promotion.PercentOff("SAVE10", 1_000))
        assertEquals(usd(1_000), b.discount)
        assertEquals(usd(720), b.tax) // 8% of $90
        assertEquals(usd(0), b.shipping)
        assertEquals(usd(9_720), b.total)
    }

    @Test
    fun `discount can push the order below free shipping threshold`() {
        // $52 - 10% = $46.80 -> no longer free shipping. Threshold is on *discounted* value.
        val b = calculator.calculate(usd(5_200), promotion = Promotion.PercentOff("SAVE10", 1_000))
        assertEquals(usd(499), b.shipping)
    }

    @Test
    fun `fixed amount promotion never makes the total negative`() {
        val b = calculator.calculate(usd(300), promotion = Promotion.AmountOff("FLAT5", usd(500)))
        assertEquals(usd(300), b.discount)
        assertEquals(usd(0), b.tax)
        assertEquals(usd(499), b.total) // only shipping remains
    }

    @Test
    fun `tax rounds half up`() {
        // 8% of $0.07 = 0.56 cents -> 1 cent
        assertEquals(usd(1), calculator.calculate(usd(7)).tax)
    }

    @Test
    fun `amount to free shipping`() {
        assertEquals(usd(1_000), calculator.amountToFreeShipping(usd(4_000)))
        assertNull(calculator.amountToFreeShipping(usd(5_000)))
        assertNull(calculator.amountToFreeShipping(usd(0)))
    }
}
