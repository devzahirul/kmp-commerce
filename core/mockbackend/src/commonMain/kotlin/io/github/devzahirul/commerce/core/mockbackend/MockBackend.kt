package io.github.devzahirul.commerce.core.mockbackend

import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.model.Currency
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.ShippingMethod
import io.github.devzahirul.commerce.core.network.CommerceApi
import io.github.devzahirul.commerce.core.network.NetworkJson
import io.github.devzahirul.commerce.core.network.dto.AuthResponseDto
import io.github.devzahirul.commerce.core.network.dto.CreateOrderRequestDto
import io.github.devzahirul.commerce.core.network.dto.ErrorDto
import io.github.devzahirul.commerce.core.network.dto.LoginRequestDto
import io.github.devzahirul.commerce.core.network.dto.OrderDto
import io.github.devzahirul.commerce.core.network.dto.OrderLineDto
import io.github.devzahirul.commerce.core.network.dto.PageDto
import io.github.devzahirul.commerce.core.network.dto.ProductDto
import io.github.devzahirul.commerce.core.network.dto.PromotionDto
import io.github.devzahirul.commerce.core.network.dto.RegisterRequestDto
import io.github.devzahirul.commerce.core.network.dto.UserDto
import io.github.devzahirul.commerce.core.network.dto.enumOrDefault
import io.github.devzahirul.commerce.core.network.dto.toDomain
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

data class MockBackendConfig(
    /** Simulated network latency per request – makes loading states visible in demos. */
    val latency: Duration = 600.milliseconds,
    /** Probability (0..1) that any request fails with 503 – exercises retry and error UI. */
    val failureRate: Double = 0.0,
    val random: Random = Random.Default,
    val clock: Clock = Clock.System,
)

/**
 * A stateful fake of the commerce REST API running *inside* the app via Ktor's [MockEngine].
 *
 * Why in-process instead of a separate server: it runs on device, in CI and in unit tests with
 * zero infrastructure, while still exercising the real client pipeline (JSON, headers, status
 * codes). Switching to the real backend is a one-line DI change of the [HttpClientEngine].
 *
 * Server-side rules it enforces like a real backend would: auth, stock, authoritative pricing,
 * promo validity and idempotent order creation.
 */
class MockBackend(private val config: MockBackendConfig = MockBackendConfig()) {
    private val mutex = Mutex()
    private val products = SeedCatalog.products().associateBy { it.id }.toMutableMap()
    private val users = mutableMapOf(DEMO_EMAIL to StoredUser(UserDto("u-demo", DEMO_EMAIL, "Demo Shopper"), DEMO_PASSWORD))
    private val tokens = mutableMapOf<String, String>() // token -> email
    private val orders = mutableMapOf<String, MutableList<OrderDto>>() // email -> orders
    private val idempotentResults = mutableMapOf<String, OrderDto>() // "$email:$key" -> order
    private val pricing = PriceCalculator()
    private var nextId = 1

    private val promotions =
        mapOf(
            "SAVE10" to PromotionDto("SAVE10", PromotionDto.TYPE_PERCENT, 1_000),
            "WELCOME20" to PromotionDto("WELCOME20", PromotionDto.TYPE_PERCENT, 2_000),
            "FLAT5" to PromotionDto("FLAT5", PromotionDto.TYPE_AMOUNT, 500, "USD"),
        )

    /** Flip to `false` to simulate airplane mode: every request fails with an IOException. */
    var isOnline: Boolean = true

    val engine: HttpClientEngine = MockEngine { request -> handle(request) }

    private suspend fun MockRequestHandleScope.handle(request: HttpRequestData): HttpResponseData {
        if (config.latency > Duration.ZERO) delay(config.latency)
        if (!isOnline) throw IOException("Mock backend is offline")
        if (config.failureRate > 0 && config.random.nextDouble() < config.failureRate) {
            return error(HttpStatusCode.ServiceUnavailable, "UNAVAILABLE", "Service temporarily unavailable")
        }
        val segments =
            request.url.encodedPath
                .split('/')
                .filter { it.isNotEmpty() }
                .dropWhile { it != ROOT_SEGMENT }
                .drop(1)
        return mutex.withLock { route(request, segments) }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun MockRequestHandleScope.route(
        request: HttpRequestData,
        path: List<String>,
    ): HttpResponseData {
        val method = request.method
        return when {
            method == HttpMethod.Post && path == listOf("auth", "login") -> {
                login(request.decode(LoginRequestDto.serializer()))
            }

            method == HttpMethod.Post && path == listOf("auth", "register") -> {
                register(request.decode(RegisterRequestDto.serializer()))
            }

            method == HttpMethod.Get && path == listOf("categories") -> {
                ok(
                    SeedCatalog.categories,
                    ListSerializer(
                        io.github.devzahirul.commerce.core.network.dto.CategoryDto
                            .serializer(),
                    ),
                )
            }

            method == HttpMethod.Get && path == listOf("products") -> {
                listProducts(request)
            }

            method == HttpMethod.Get && path.size == 2 && path[0] == "products" -> {
                products[path[1]]?.let { ok(it, ProductDto.serializer()) } ?: notFound()
            }

            method == HttpMethod.Get && path.size == 2 && path[0] == "promotions" -> {
                promotions[path[1].uppercase()]?.let { ok(it, PromotionDto.serializer()) }
                    ?: error(HttpStatusCode.UnprocessableEntity, "INVALID_PROMO", "Promo code '${path[1]}' is not valid")
            }

            path.firstOrNull() == "orders" -> {
                withUser(request) { email -> orders(request, path, email) }
            }

            else -> {
                notFound()
            }
        }
    }

    private fun MockRequestHandleScope.login(body: LoginRequestDto): HttpResponseData {
        val user = users[body.email.trim().lowercase()]
        if (user == null || user.password != body.password) {
            return error(HttpStatusCode.Unauthorized, "INVALID_CREDENTIALS", "Email or password is incorrect")
        }
        return ok(issueToken(user.user), AuthResponseDto.serializer())
    }

    private fun MockRequestHandleScope.register(body: RegisterRequestDto): HttpResponseData {
        val email = body.email.trim().lowercase()
        if (email in users) {
            return error(
                HttpStatusCode.UnprocessableEntity,
                "EMAIL_TAKEN",
                "Account already exists",
                mapOf("email" to "Email already registered"),
            )
        }
        val user = UserDto("u-${nextId++}", email, body.name.trim())
        users[email] = StoredUser(user, body.password)
        return ok(issueToken(user), AuthResponseDto.serializer(), HttpStatusCode.Created)
    }

    private fun issueToken(user: UserDto): AuthResponseDto {
        val token = "mock-${config.random.nextLong().toULong().toString(16)}"
        tokens[token] = user.email
        return AuthResponseDto(token, user)
    }

    private fun MockRequestHandleScope.listProducts(request: HttpRequestData): HttpResponseData {
        val params = request.url.parameters
        val page = params["page"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val pageSize = (params["pageSize"]?.toIntOrNull() ?: DEFAULT_PAGE_SIZE).coerceIn(1, MAX_PAGE_SIZE)
        val q = params["q"]?.trim().orEmpty()
        val category = params["category"]
        val filtered =
            products.values
                .filter { category == null || it.category.id == category }
                .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true) }
                .let { list ->
                    when (params["sort"]) {
                        "PRICE_LOW_TO_HIGH" -> list.sortedBy { it.priceMinor }
                        "PRICE_HIGH_TO_LOW" -> list.sortedByDescending { it.priceMinor }
                        "RATING" -> list.sortedByDescending { it.rating }
                        else -> list.sortedBy { it.id }
                    }
                }
        val items = filtered.drop(page * pageSize).take(pageSize)
        return ok(PageDto(items, page, pageSize, filtered.size), PageDto.serializer(ProductDto.serializer()))
    }

    private fun MockRequestHandleScope.orders(
        request: HttpRequestData,
        path: List<String>,
        email: String,
    ): HttpResponseData {
        val userOrders = orders.getOrPut(email) { mutableListOf() }
        return when {
            request.method == HttpMethod.Get && path.size == 1 -> {
                ok(userOrders.sortedByDescending { it.createdAt }, ListSerializer(OrderDto.serializer()))
            }

            request.method == HttpMethod.Get && path.size == 2 -> {
                userOrders.firstOrNull { it.id == path[1] }?.let { ok(it, OrderDto.serializer()) } ?: notFound()
            }

            request.method == HttpMethod.Post && path.size == 1 -> {
                createOrder(request, email, userOrders)
            }

            else -> {
                notFound()
            }
        }
    }

    // Mirrors a real endpoint: each validation failure maps to its own HTTP error response.
    @Suppress("ReturnCount")
    private fun MockRequestHandleScope.createOrder(
        request: HttpRequestData,
        email: String,
        userOrders: MutableList<OrderDto>,
    ): HttpResponseData {
        val key =
            request.headers[CommerceApi.IDEMPOTENCY_KEY_HEADER]
                ?: return error(HttpStatusCode.BadRequest, "MISSING_IDEMPOTENCY_KEY", "Idempotency-Key header is required")
        // Same key => same response, no second order, no second stock decrement.
        idempotentResults["$email:$key"]?.let { return ok(it, OrderDto.serializer(), HttpStatusCode.Created) }

        val body = request.decode(CreateOrderRequestDto.serializer())
        if (body.lines.isEmpty() || body.lines.any { it.quantity <= 0 }) {
            return error(HttpStatusCode.UnprocessableEntity, "INVALID_LINES", "Order must contain items")
        }
        val lines =
            body.lines.map { line ->
                val product =
                    products[line.productId]
                        ?: return error(HttpStatusCode.UnprocessableEntity, "UNKNOWN_PRODUCT", "Unknown product ${line.productId}")
                if (line.quantity > product.stock) {
                    return error(HttpStatusCode.Conflict, "OUT_OF_STOCK", "Only ${product.stock} × ${product.title} left in stock")
                }
                product to line.quantity
            }
        val promotion =
            body.promoCode?.let { code ->
                promotions[code.uppercase()]?.toDomain()
                    ?: return error(
                        HttpStatusCode.UnprocessableEntity,
                        "INVALID_PROMO",
                        "Promo code '$code' is not valid",
                        mapOf("promoCode" to "Invalid code"),
                    )
            }
        // Authoritative re-pricing from *server* prices – client-sent prices are never trusted.
        val subtotal = lines.fold(Money.zero(Currency.USD)) { acc, (p, q) -> acc + Money(p.priceMinor, Currency.USD) * q }
        val breakdown = pricing.calculate(subtotal, enumOrDefault(body.shippingMethod, ShippingMethod.STANDARD), promotion)

        lines.forEach { (p, q) -> products[p.id] = p.copy(stock = p.stock - q) }
        val order =
            OrderDto(
                id = "ORD-${(10_000 + nextId++)}",
                createdAt = config.clock.now().toString(),
                status = "PLACED",
                currency = "USD",
                lines = lines.map { (p, q) -> OrderLineDto(p.id, p.title, p.priceMinor, q) },
                subtotalMinor = breakdown.subtotal.amountMinor,
                discountMinor = breakdown.discount.amountMinor,
                shippingMinor = breakdown.shipping.amountMinor,
                taxMinor = breakdown.tax.amountMinor,
                totalMinor = breakdown.total.amountMinor,
                shippingAddress = body.shippingAddress,
                shippingMethod = body.shippingMethod,
                paymentMethod = body.paymentMethod,
            )
        userOrders += order
        idempotentResults["$email:$key"] = order
        return ok(order, OrderDto.serializer(), HttpStatusCode.Created)
    }

    private inline fun MockRequestHandleScope.withUser(
        request: HttpRequestData,
        block: (String) -> HttpResponseData,
    ): HttpResponseData {
        val token = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")
        val email = token?.let(tokens::get) ?: return error(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Sign in required")
        return block(email)
    }

    private fun <T> HttpRequestData.decode(serializer: KSerializer<T>): T {
        val text =
            when (val content = body) {
                is TextContent -> content.text
                is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
                else -> error("Unsupported body type ${content::class.simpleName}")
            }
        return NetworkJson.decodeFromString(serializer, text)
    }

    private fun <T> MockRequestHandleScope.ok(
        body: T,
        serializer: KSerializer<T>,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = respond(NetworkJson.encodeToString(serializer, body), status, JSON_HEADERS)

    private fun MockRequestHandleScope.notFound() = error(HttpStatusCode.NotFound, "NOT_FOUND", "Not found")

    private fun MockRequestHandleScope.error(
        status: HttpStatusCode,
        code: String,
        message: String,
        fields: Map<String, String> = emptyMap(),
    ) = respond(NetworkJson.encodeToString(ErrorDto.serializer(), ErrorDto(code, message, fields)), status, JSON_HEADERS)

    private data class StoredUser(val user: UserDto, val password: String)

    companion object {
        const val BASE_URL = "https://mock.kmp-commerce.dev/v1/"
        const val DEMO_EMAIL = "demo@kmp.shop"
        const val DEMO_PASSWORD = "Password123"
        private const val ROOT_SEGMENT = "v1"
        private const val DEFAULT_PAGE_SIZE = 20
        private const val MAX_PAGE_SIZE = 50
        private val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
    }
}
