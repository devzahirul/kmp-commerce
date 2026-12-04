package io.github.devzahirul.commerce.core.model

import kotlin.jvm.JvmInline

/** Value classes give type safety (can't pass an OrderId where a ProductId is expected) at zero runtime cost. */
@JvmInline value class ProductId(val value: String)

@JvmInline value class CategoryId(val value: String)

data class Category(val id: CategoryId, val name: String)

data class Product(
    val id: ProductId,
    val title: String,
    val description: String,
    val price: Money,
    val imageUrl: String,
    val category: Category,
    val rating: Double,
    val ratingCount: Int,
    val stock: Int,
) {
    val isInStock: Boolean get() = stock > 0
    val isLowStock: Boolean get() = stock in 1..LOW_STOCK_THRESHOLD

    companion object {
        const val LOW_STOCK_THRESHOLD = 5
    }
}

enum class SortOrder { RELEVANCE, PRICE_LOW_TO_HIGH, PRICE_HIGH_TO_LOW, RATING }

data class ProductQuery(
    val search: String = "",
    val categoryId: CategoryId? = null,
    val sort: SortOrder = SortOrder.RELEVANCE,
)

data class Page<out T>(val items: List<T>, val page: Int, val hasNext: Boolean)
