package io.github.devzahirul.commerce.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MoneyTest {
    @Test
    fun `adds amounts of the same currency`() {
        assertEquals(Money(350, Currency.USD), Money(100, Currency.USD) + Money(250, Currency.USD))
    }

    @Test
    fun `subtracts amounts of the same currency`() {
        assertEquals(Money(50, Currency.USD), Money(300, Currency.USD) - Money(250, Currency.USD))
    }

    @Test
    fun `refuses to mix currencies`() {
        assertFailsWith<IllegalArgumentException> { Money(1, Currency.USD) + Money(1, Currency.EUR) }
    }

    @Test
    fun `multiplies by an integer quantity`() {
        assertEquals(Money(5997, Currency.USD), Money(1999, Currency.USD) * 3)
    }

    @Test
    fun `avoids floating point error that Double would introduce`() {
        // 0.1 + 0.2 != 0.3 in IEEE-754; integer minor units make this exact.
        assertEquals(Money.of("0.30", Currency.USD), Money.of("0.10", Currency.USD) + Money.of("0.20", Currency.USD))
    }

    @Test
    fun `percentage uses basis points with half-up rounding`() {
        // 8.25% of $10.01 = 0.825825 -> 0.83
        assertEquals(Money(83, Currency.USD), Money(1001, Currency.USD).percentOf(basisPoints = 825))
        // exactly half rounds up: 50% of 1 cent = 0.5 -> 1 cent
        assertEquals(Money(1, Currency.USD), Money(1, Currency.USD).percentOf(basisPoints = 5000))
    }

    @Test
    fun `formats with currency symbol and grouping`() {
        assertEquals("$1,234.50", Money(123450, Currency.USD).format())
        assertEquals("$0.05", Money(5, Currency.USD).format())
        assertEquals("-$2.00", Money(-200, Currency.USD).format())
        assertEquals("¥1,500", Money(1500, Currency.JPY).format())
    }

    @Test
    fun `parses decimal strings exactly`() {
        assertEquals(Money(1999, Currency.USD), Money.of("19.99", Currency.USD))
        assertEquals(Money(1900, Currency.USD), Money.of("19", Currency.USD))
        assertEquals(Money(1950, Currency.USD), Money.of("19.5", Currency.USD))
        assertFailsWith<IllegalArgumentException> { Money.of("19.999", Currency.USD) }
    }

    @Test
    fun `compares amounts`() {
        assertTrue(Money(100, Currency.USD) > Money(99, Currency.USD))
        assertTrue(Money.zero(Currency.USD).isZero)
    }

    @Test
    fun `minOf caps an amount`() {
        assertEquals(Money(100, Currency.USD), Money(500, Currency.USD).coerceAtMost(Money(100, Currency.USD)))
    }
}
