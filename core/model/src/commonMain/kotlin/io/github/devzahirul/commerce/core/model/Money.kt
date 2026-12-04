package io.github.devzahirul.commerce.core.model

import kotlin.math.absoluteValue

/** ISO-4217 subset. `fractionDigits` drives parsing/formatting (JPY has no minor unit). */
enum class Currency(val symbol: String, val fractionDigits: Int) {
    USD("$", 2),
    EUR("€", 2),
    GBP("£", 2),
    JPY("¥", 0),
}

/**
 * Monetary amount stored as an integer number of minor units (cents).
 *
 * Why not `Double`/`Float`: binary floating point cannot represent 0.1 exactly, so totals drift
 * (0.1 + 0.2 = 0.30000000000000004) and rounding becomes non-deterministic across platforms.
 * Why not BigDecimal: there is no multiplatform BigDecimal in the stdlib; `Long` cents are exact,
 * fast, and overflow only past ~92 quadrillion dollars.
 */
data class Money(val amountMinor: Long, val currency: Currency) : Comparable<Money> {
    val isZero: Boolean get() = amountMinor == 0L

    operator fun plus(other: Money): Money = sameCurrency(other) { Money(amountMinor + other.amountMinor, currency) }

    operator fun minus(other: Money): Money = sameCurrency(other) { Money(amountMinor - other.amountMinor, currency) }

    operator fun times(quantity: Int): Money {
        val result = amountMinor * quantity
        // Overflow check without JVM-only Math.multiplyExact (must compile for Kotlin/Native too).
        check(quantity == 0 || result / quantity == amountMinor) { "Money overflow: $amountMinor * $quantity" }
        return Money(result, currency)
    }

    override fun compareTo(other: Money): Int = sameCurrency(other) { amountMinor.compareTo(other.amountMinor) }

    fun coerceAtMost(max: Money): Money = if (this > max) max else this

    /** Percentage in basis points (1% = 100 bps), rounded half-up — the convention used for tax/discounts. */
    fun percentOf(basisPoints: Int): Money {
        require(basisPoints >= 0) { "basisPoints must be >= 0" }
        val scaled = amountMinor * basisPoints
        val rounded = (scaled + if (scaled >= 0) HALF_BPS else -HALF_BPS) / BPS
        return Money(rounded, currency)
    }

    /** Locale-independent display format, e.g. `$1,234.50`. Locale-aware formatting is tracked in #23. */
    fun format(): String {
        val sign = if (amountMinor < 0) "-" else ""
        val abs = amountMinor.absoluteValue
        val divisor = pow10(currency.fractionDigits)
        val major =
            (abs / divisor)
                .toString()
                .reversed()
                .chunked(3)
                .joinToString(",")
                .reversed()
        val minor = if (currency.fractionDigits == 0) "" else "." + (abs % divisor).toString().padStart(currency.fractionDigits, '0')
        return "$sign${currency.symbol}$major$minor"
    }

    private inline fun <T> sameCurrency(
        other: Money,
        block: () -> T,
    ): T {
        require(currency == other.currency) { "Currency mismatch: $currency vs ${other.currency}" }
        return block()
    }

    companion object {
        private const val BPS = 10_000L
        private const val HALF_BPS = BPS / 2

        fun zero(currency: Currency): Money = Money(0, currency)

        /** Parses a plain decimal string ("19.99") without going through floating point. */
        fun of(
            decimal: String,
            currency: Currency,
        ): Money {
            val parts = decimal.trim().split('.')
            require(parts.size in 1..2 && parts[0].isNotEmpty()) { "Invalid amount '$decimal'" }
            val fraction = parts.getOrElse(1) { "" }
            require(fraction.length <= currency.fractionDigits) { "Too many decimals for $currency: '$decimal'" }
            val major = parts[0].toLong()
            val minor = fraction.padEnd(currency.fractionDigits, '0').ifEmpty { "0" }.toLong()
            return Money(major * pow10(currency.fractionDigits) + minor, currency)
        }

        private fun pow10(n: Int): Long = (1..n).fold(1L) { acc, _ -> acc * 10 }
    }
}
