package io.github.devzahirul.commerce.core.network.dto

import kotlinx.serialization.Serializable

/*
 * Wire format, versioned with the API. Kept separate from domain models so a backend rename
 * touches only this file + the mappers, never the UI. Money travels as integer minor units.
 */

@Serializable
data class CategoryDto(val id: String, val name: String)

@Serializable
data class ProductDto(
    val id: String,
    val title: String,
    val description: String,
    val priceMinor: Long,
    val currency: String,
    val imageUrl: String,
    val category: CategoryDto,
    val rating: Double,
    val ratingCount: Int,
    val stock: Int,
)

@Serializable
data class PageDto<T>(val items: List<T>, val page: Int, val pageSize: Int, val total: Int)

@Serializable
data class UserDto(val id: String, val email: String, val name: String)

@Serializable
data class LoginRequestDto(val email: String, val password: String)

@Serializable
data class RegisterRequestDto(val name: String, val email: String, val password: String)

@Serializable
data class AuthResponseDto(val token: String, val user: UserDto)

@Serializable
data class AddressDto(
    val fullName: String,
    val line1: String,
    val line2: String = "",
    val city: String,
    val postalCode: String,
    val country: String,
)

@Serializable
data class OrderLineRequestDto(val productId: String, val quantity: Int)

@Serializable
data class CreateOrderRequestDto(
    val lines: List<OrderLineRequestDto>,
    val shippingAddress: AddressDto,
    val shippingMethod: String,
    val paymentMethod: String,
    val promoCode: String? = null,
)

@Serializable
data class OrderLineDto(val productId: String, val title: String, val unitPriceMinor: Long, val quantity: Int)

@Serializable
data class OrderDto(
    val id: String,
    /** ISO-8601 UTC timestamp. */
    val createdAt: String,
    val status: String,
    val currency: String,
    val lines: List<OrderLineDto>,
    val subtotalMinor: Long,
    val discountMinor: Long,
    val shippingMinor: Long,
    val taxMinor: Long,
    val totalMinor: Long,
    val shippingAddress: AddressDto,
    val shippingMethod: String,
    val paymentMethod: String,
)

@Serializable
data class PromotionDto(val code: String, val type: String, val value: Long, val currency: String? = null) {
    companion object {
        const val TYPE_PERCENT = "PERCENT"
        const val TYPE_AMOUNT = "AMOUNT"
    }
}

@Serializable
data class ErrorDto(val code: String, val message: String, val fieldErrors: Map<String, String> = emptyMap())
