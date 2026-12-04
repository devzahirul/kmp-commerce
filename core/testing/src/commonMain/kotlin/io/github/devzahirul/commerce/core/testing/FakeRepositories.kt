package io.github.devzahirul.commerce.core.testing

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRequest
import io.github.devzahirul.commerce.core.domain.repository.ProductRepository
import io.github.devzahirul.commerce.core.model.Cart
import io.github.devzahirul.commerce.core.model.CartItem
import io.github.devzahirul.commerce.core.model.Category
import io.github.devzahirul.commerce.core.model.Order
import io.github.devzahirul.commerce.core.model.OrderId
import io.github.devzahirul.commerce.core.model.Page
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.model.ProductQuery
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.model.Session
import io.github.devzahirul.commerce.core.model.User
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/*
 * Hand-written fakes instead of a mocking library:
 * - they work on every KMP target (no reflection / bytecode tricks, which Kotlin/Native lacks),
 * - tests assert on *state* ("the cart is empty") rather than on interactions
 *   ("clear() was called once"), so refactors don't break tests that still pass behaviourally,
 * - one fake is reused by hundreds of tests and is itself kept honest by contract tests.
 */

class FakeProductRepository(
    var products: List<Product> = emptyList(),
    var categories: List<Category> = emptyList(),
    var pageSize: Int = 20,
) : ProductRepository {
    /** When set, every call fails with this error. */
    var failure: AppError? = null

    /** When set, getProducts suspends until completed – lets tests observe loading states. */
    var gate: CompletableDeferred<Unit>? = null

    val requestedQueries = mutableListOf<Pair<ProductQuery, Int>>()

    override suspend fun getProducts(
        query: ProductQuery,
        page: Int,
    ): AppResult<Page<Product>> {
        requestedQueries += query to page
        gate?.await()
        failure?.let { return AppResult.Failure(it) }
        val filtered =
            products
                .filter { query.categoryId == null || it.category.id == query.categoryId }
                .filter { query.search.isBlank() || it.title.contains(query.search, ignoreCase = true) }
        val chunk = filtered.drop(page * pageSize).take(pageSize)
        return AppResult.Success(Page(chunk, page, hasNext = (page + 1) * pageSize < filtered.size))
    }

    override suspend fun getProduct(id: ProductId): AppResult<Product> {
        failure?.let { return AppResult.Failure(it) }
        return products.firstOrNull { it.id == id }?.let { AppResult.Success(it) } ?: AppResult.Failure(AppError.NotFound)
    }

    override suspend fun getCategories(): AppResult<List<Category>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(categories)
}

class FakeCartRepository(initial: List<CartItem> = emptyList()) : CartRepository {
    private val items = MutableStateFlow(initial)

    override val cart: Flow<Cart> = items.map(::Cart)

    override suspend fun current(): Cart = Cart(items.value)

    override suspend fun upsert(item: CartItem) {
        items.value = items.value.filterNot { it.productId == item.productId } + item
    }

    override suspend fun remove(productId: ProductId) {
        items.value = items.value.filterNot { it.productId == productId }
    }

    override suspend fun clear() {
        items.value = emptyList()
    }
}

class FakeAuthRepository(initial: Session? = null) : AuthRepository {
    private val state = MutableStateFlow(initial)
    override val session: StateFlow<Session?> = state.asStateFlow()

    var failure: AppError? = null
    var gate: CompletableDeferred<Unit>? = null
    val loginAttempts = mutableListOf<Pair<String, String>>()

    fun signIn(session: Session = TestData.session) {
        state.value = session
    }

    override suspend fun login(
        email: String,
        password: String,
    ): AppResult<Session> {
        loginAttempts += email to password
        gate?.await()
        failure?.let { return AppResult.Failure(it) }
        val session = Session("token-$email", User("u-$email", email, email.substringBefore('@')))
        state.value = session
        return AppResult.Success(session)
    }

    override suspend fun register(
        name: String,
        email: String,
        password: String,
    ): AppResult<Session> {
        gate?.await()
        failure?.let { return AppResult.Failure(it) }
        val session = Session("token-$email", User("u-$email", email, name))
        state.value = session
        return AppResult.Success(session)
    }

    override suspend fun logout() {
        state.value = null
    }
}

class FakeOrderRepository : OrderRepository {
    val orders = mutableListOf<Order>()
    val placedRequests = mutableListOf<Pair<OrderRequest, String>>()
    var promotions: Map<String, Promotion> = emptyMap()

    /** Failure for placeOrder only (other calls use [failure]). */
    var placeOrderFailure: AppError? = null
    var failure: AppError? = null
    var gate: CompletableDeferred<Unit>? = null
    var nextOrder: (OrderRequest, String) -> Order = { _, key -> TestData.order(id = "order-$key") }

    override suspend fun placeOrder(
        request: OrderRequest,
        idempotencyKey: String,
    ): AppResult<Order> {
        placedRequests += request to idempotencyKey
        gate?.await()
        placeOrderFailure?.let { return AppResult.Failure(it) }
        val order = nextOrder(request, idempotencyKey)
        orders += order
        return AppResult.Success(order)
    }

    override suspend fun getOrders(): AppResult<List<Order>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(orders.sortedByDescending { it.createdAt })

    override suspend fun getOrder(id: OrderId): AppResult<Order> {
        failure?.let { return AppResult.Failure(it) }
        return orders.firstOrNull { it.id == id }?.let { AppResult.Success(it) } ?: AppResult.Failure(AppError.NotFound)
    }

    override suspend fun validatePromo(code: String): AppResult<Promotion> {
        failure?.let { return AppResult.Failure(it) }
        return promotions[code.uppercase()]?.let { AppResult.Success(it) }
            ?: AppResult.Failure(AppError.Validation("Promo code '$code' is not valid"))
    }
}
