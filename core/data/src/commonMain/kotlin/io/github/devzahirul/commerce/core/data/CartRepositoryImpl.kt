package io.github.devzahirul.commerce.core.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import io.github.devzahirul.commerce.core.common.DispatcherProvider
import io.github.devzahirul.commerce.core.database.CartItemEntity
import io.github.devzahirul.commerce.core.database.CommerceDatabase
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import io.github.devzahirul.commerce.core.model.Cart
import io.github.devzahirul.commerce.core.model.CartItem
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.network.dto.currencyOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/** SQLite is the single source of truth; the UI observes it, writes go straight to it. */
class CartRepositoryImpl(
    private val database: CommerceDatabase,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock = Clock.System,
) : CartRepository {
    private val queries get() = database.cartItemEntityQueries

    override val cart: Flow<Cart> =
        queries
            .selectAll()
            .asFlow()
            .mapToList(dispatchers.io)
            .map { rows -> Cart(rows.map { it.toDomain() }) }
            .distinctUntilChanged()

    override suspend fun current(): Cart =
        withContext(dispatchers.io) {
            Cart(queries.selectAll().executeAsList().map { it.toDomain() })
        }

    override suspend fun upsert(item: CartItem) {
        withContext(dispatchers.io) {
            queries.upsert(
                productId = item.productId.value,
                title = item.title,
                imageUrl = item.imageUrl,
                unitPriceMinor = item.unitPrice.amountMinor,
                currency = item.unitPrice.currency.name,
                quantity = item.quantity.toLong(),
                stock = item.stock.toLong(),
                addedAt = clock.now().toEpochMilliseconds(),
            )
        }
    }

    override suspend fun remove(productId: ProductId) {
        withContext(dispatchers.io) { queries.deleteById(productId.value) }
    }

    override suspend fun clear() {
        withContext(dispatchers.io) { queries.deleteAll() }
    }
}

private fun CartItemEntity.toDomain() =
    CartItem(
        productId = ProductId(productId),
        title = title,
        imageUrl = imageUrl,
        unitPrice = Money(unitPriceMinor, currencyOf(currency)),
        quantity = quantity.toInt(),
        stock = stock.toInt(),
    )
