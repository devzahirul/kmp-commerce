package io.github.devzahirul.commerce.core.common

/** Closed set of failure kinds the UI knows how to present. */
sealed interface AppError {
    /** No connectivity / timeout: safe to retry. */
    data object Network : AppError

    /** Session missing or expired: route to login. */
    data object Unauthorized : AppError

    data object NotFound : AppError

    /** Business rule rejected by server or client validation. */
    data class Validation(val message: String, val fieldErrors: Map<String, String> = emptyMap()) : AppError

    /** Request conflicts with current state (e.g. out of stock). */
    data class Conflict(val message: String) : AppError

    data class Server(val code: Int) : AppError

    data class Unknown(val message: String) : AppError
}

val AppError.isRetryable: Boolean
    get() = this is AppError.Network || this is AppError.Server
