package io.github.devzahirul.commerce.core.common

/** User-facing copy for each error kind. Localisation is tracked in #23. */
val AppError.userMessage: String
    get() =
        when (this) {
            AppError.Network -> "You appear to be offline. Check your connection and try again."
            AppError.Unauthorized -> "Your session has expired. Please sign in again."
            AppError.NotFound -> "We couldn't find what you were looking for."
            is AppError.Validation -> message
            is AppError.Conflict -> message
            is AppError.Server -> "Our servers are having a moment. Please try again shortly."
            is AppError.Unknown -> "Something unexpected happened. Please try again."
        }
