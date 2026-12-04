package io.github.devzahirul.commerce.core.domain.repository

import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.model.Address
import io.github.devzahirul.commerce.core.model.Cart
import io.github.devzahirul.commerce.core.model.CartItem
import io.github.devzahirul.commerce.core.model.Category
import io.github.devzahirul.commerce.core.model.Order
import io.github.devzahirul.commerce.core.model.OrderId
import io.github.devzahirul.commerce.core.model.Page
import io.github.devzahirul.commerce.core.model.PaymentMethod
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.model.ProductQuery
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.Session
import io.github.devzahirul.commerce.core.model.ShippingMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/*
 * Repository *interfaces* live in the domain layer; implementations live in :core:data.
 * Dependency inversion: domain + features compile without Ktor/SQLDelight, and tests use
 * fast in-memory fakes from :core:testing instead of mocks.
 */

interface ProductRepository {
    suspend fun getProducts(
        query: ProductQuery,
        page: Int,
    ): AppResult<Page<Product>>

    suspend fun getProduct(id: ProductId): AppResult<Product>

    suspend fun getCategories(): AppResult<List<Category>>
}

interface CartRepository {
    /** Hot, always-current cart. Emits on every change (single source of truth = local DB). */
    val cart: Flow<Cart>

    suspend fun current(): Cart

    suspend fun upsert(item: CartItem)

    suspend fun remove(productId: ProductId)

    suspend fun clear()
}

interface AuthRepository {
    val session: StateFlow<Session?>

    suspend fun login(
        email: String,
        password: String,
    ): AppResult<Session>

    suspend fun register(
        name: String,
        email: String,
        password: String,
    ): AppResult<Session>

    suspend fun logout()
}

data class OrderRequestLine(val productId: ProductId, val quantity: Int)

data class OrderRequest(
    val lines: List<OrderRequestLine>,
    val shippingAddress: Address,
    val shippingMethod: ShippingMethod,
    val paymentMethod: PaymentMethod,
    val promoCode: String?,
)

interface OrderRepository {
    /**
     * Places an order. The server de-duplicates on [idempotencyKey], so retrying after a timeout
     * (when we cannot know whether the first request landed) never creates a second order.
     */
    suspend fun placeOrder(
        request: OrderRequest,
        idempotencyKey: String,
    ): AppResult<Order>

    suspend fun getOrders(): AppResult<List<Order>>

    suspend fun getOrder(id: OrderId): AppResult<Order>

    suspend fun validatePromo(code: String): AppResult<Promotion>
}
