package io.github.devzahirul.commerce.core.data

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.map
import io.github.devzahirul.commerce.core.common.onFailure
import io.github.devzahirul.commerce.core.domain.repository.OrderRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRequest
import io.github.devzahirul.commerce.core.model.Order
import io.github.devzahirul.commerce.core.model.OrderId
import io.github.devzahirul.commerce.core.model.Promotion
import io.github.devzahirul.commerce.core.network.CommerceApi
import io.github.devzahirul.commerce.core.network.dto.CreateOrderRequestDto
import io.github.devzahirul.commerce.core.network.dto.OrderLineRequestDto
import io.github.devzahirul.commerce.core.network.dto.toDomain
import io.github.devzahirul.commerce.core.network.dto.toDto

class OrderRepositoryImpl(
    private val api: CommerceApi,
    private val sessionStore: SessionStore,
) : OrderRepository {
    override suspend fun placeOrder(
        request: OrderRequest,
        idempotencyKey: String,
    ): AppResult<Order> = api.createOrder(request.toDto(), idempotencyKey).map { it.toDomain() }.invalidateSessionOn401()

    override suspend fun getOrders(): AppResult<List<Order>> =
        api.orders().map { list -> list.map { it.toDomain() } }.invalidateSessionOn401()

    override suspend fun getOrder(id: OrderId): AppResult<Order> = api.order(id.value).map { it.toDomain() }.invalidateSessionOn401()

    override suspend fun validatePromo(code: String): AppResult<Promotion> = api.promotion(code).map { it.toDomain() }

    /** An expired/revoked token must sign the user out everywhere, so the UI can route to login. */
    private fun <T> AppResult<T>.invalidateSessionOn401(): AppResult<T> =
        onFailure {
            if (it ==
                AppError.Unauthorized
            ) {
                sessionStore.clear()
            }
        }
}

private fun OrderRequest.toDto() =
    CreateOrderRequestDto(
        lines = lines.map { OrderLineRequestDto(it.productId.value, it.quantity) },
        shippingAddress = shippingAddress.toDto(),
        shippingMethod = shippingMethod.name,
        paymentMethod = paymentMethod.name,
        promoCode = promoCode,
    )
