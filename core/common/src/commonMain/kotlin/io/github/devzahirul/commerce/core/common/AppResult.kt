package io.github.devzahirul.commerce.core.common

import kotlinx.coroutines.CancellationException

/**
 * Outcome of any operation that can fail for *expected* reasons (network, validation, auth).
 *
 * Why not `kotlin.Result`: its failure side is an untyped `Throwable`, so callers cannot `when`
 * exhaustively over failure kinds and the compiler cannot force the UI to handle each one.
 * Why not exceptions: they are invisible in signatures, and across the Swift boundary an
 * uncaught Kotlin exception crashes the app.
 */
sealed interface AppResult<out T> {
    data class Success<out T>(val value: T) : AppResult<T>

    data class Failure(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> =
    when (this) {
        is AppResult.Success -> AppResult.Success(transform(value))
        is AppResult.Failure -> this
    }

inline fun <T, R> AppResult<T>.flatMap(transform: (T) -> AppResult<R>): AppResult<R> =
    when (this) {
        is AppResult.Success -> transform(value)
        is AppResult.Failure -> this
    }

inline fun <T, R> AppResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (AppError) -> R,
): R =
    when (this) {
        is AppResult.Success -> onSuccess(value)
        is AppResult.Failure -> onFailure(error)
    }

inline fun <T> AppResult<T>.onSuccess(action: (T) -> Unit): AppResult<T> = also { if (it is AppResult.Success) action(it.value) }

inline fun <T> AppResult<T>.onFailure(action: (AppError) -> Unit): AppResult<T> = also { if (it is AppResult.Failure) action(it.error) }

fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.value

fun AppResult<*>.errorOrNull(): AppError? = (this as? AppResult.Failure)?.error

/** Wraps unexpected throwables as [AppError.Unknown] while always re-throwing cancellation. */
@Suppress("TooGenericExceptionCaught")
inline fun <T> runCatchingApp(block: () -> T): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        AppResult.Failure(AppError.Unknown(e.message ?: e::class.simpleName.orEmpty()))
    }
