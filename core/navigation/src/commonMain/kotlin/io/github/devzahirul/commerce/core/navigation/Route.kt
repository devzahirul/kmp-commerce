package io.github.devzahirul.commerce.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Every destination in the app. Typed, serializable keys mean:
 * - arguments are compile-time checked (no stringly-typed "product/{id}" parsing),
 * - the back stack can be saved/restored across process death,
 * - features depend only on this module, never on each other.
 */
@Serializable
sealed interface Route : NavKey {
    /** Destinations that need a signed-in user; the [Navigator] routes to [Login] first. */
    val requiresAuth: Boolean get() = false

    @Serializable
    data object Catalog : Route

    @Serializable
    data class ProductDetail(val productId: String) : Route

    @Serializable
    data object Cart : Route

    @Serializable
    data object Checkout : Route {
        override val requiresAuth: Boolean get() = true
    }

    @Serializable
    data class OrderConfirmation(val orderId: String) : Route {
        override val requiresAuth: Boolean get() = true
    }

    @Serializable
    data object Account : Route {
        override val requiresAuth: Boolean get() = true
    }

    @Serializable
    data class OrderDetail(val orderId: String) : Route {
        override val requiresAuth: Boolean get() = true
    }

    /** [next] is where to continue after a successful sign-in. */
    @Serializable
    data class Login(val next: Route? = null) : Route
}

/** Bottom-navigation roots. */
enum class TopLevelDestination(val route: Route, val label: String) {
    SHOP(Route.Catalog, "Shop"),
    CART(Route.Cart, "Cart"),
    ACCOUNT(Route.Account, "Account"),
}
