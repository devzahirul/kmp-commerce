package io.github.devzahirul.commerce.core.network

import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.network.dto.AuthResponseDto
import io.github.devzahirul.commerce.core.network.dto.CategoryDto
import io.github.devzahirul.commerce.core.network.dto.CreateOrderRequestDto
import io.github.devzahirul.commerce.core.network.dto.LoginRequestDto
import io.github.devzahirul.commerce.core.network.dto.OrderDto
import io.github.devzahirul.commerce.core.network.dto.PageDto
import io.github.devzahirul.commerce.core.network.dto.ProductDto
import io.github.devzahirul.commerce.core.network.dto.PromotionDto
import io.github.devzahirul.commerce.core.network.dto.RegisterRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart

/** Thin, typed façade over the REST API. No business logic lives here. */
class CommerceApi(private val client: HttpClient) {
    suspend fun login(
        email: String,
        password: String,
    ): AppResult<AuthResponseDto> =
        apiCall {
            client.post("auth/login") { setBody(LoginRequestDto(email, password)) }.body()
        }

    suspend fun register(
        name: String,
        email: String,
        password: String,
    ): AppResult<AuthResponseDto> =
        apiCall {
            client.post("auth/register") { setBody(RegisterRequestDto(name, email, password)) }.body()
        }

    suspend fun products(
        page: Int,
        pageSize: Int,
        search: String?,
        categoryId: String?,
        sort: String?,
    ): AppResult<PageDto<ProductDto>> =
        apiCall {
            client
                .get("products") {
                    parameter("page", page)
                    parameter("pageSize", pageSize)
                    parameter("q", search?.takeIf { it.isNotBlank() })
                    parameter("category", categoryId)
                    parameter("sort", sort)
                }.body()
        }

    suspend fun product(id: String): AppResult<ProductDto> = apiCall { client.get("products/${id.encodeURLPathPart()}").body() }

    suspend fun categories(): AppResult<List<CategoryDto>> = apiCall { client.get("categories").body() }

    suspend fun createOrder(
        request: CreateOrderRequestDto,
        idempotencyKey: String,
    ): AppResult<OrderDto> =
        apiCall {
            client
                .post("orders") {
                    header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
                    setBody(request)
                }.body()
        }

    suspend fun orders(): AppResult<List<OrderDto>> = apiCall { client.get("orders").body() }

    suspend fun order(id: String): AppResult<OrderDto> = apiCall { client.get("orders/${id.encodeURLPathPart()}").body() }

    suspend fun promotion(code: String): AppResult<PromotionDto> =
        apiCall { client.get("promotions/${code.trim().uppercase().encodeURLPathPart()}").body() }

    companion object {
        const val IDEMPOTENCY_KEY_HEADER = "Idempotency-Key"
    }
}
