package io.github.devzahirul.commerce.core.network

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.network.dto.ErrorDto
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException

/**
 * The single exception boundary of the networking layer: everything that can go wrong on the wire
 * becomes an [AppError]. Cancellation is always rethrown to keep structured concurrency intact.
 * Transport exceptions are deliberately translated (not propagated), hence the suppressions:
 * callers never see Ktor types.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
suspend fun <T> apiCall(block: suspend () -> T): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: ResponseException) {
        AppResult.Failure(e.response.toAppError())
    } catch (e: HttpRequestTimeoutException) {
        AppResult.Failure(AppError.Network)
    } catch (e: IOException) {
        AppResult.Failure(AppError.Network)
    } catch (e: SerializationException) {
        AppResult.Failure(AppError.Unknown("Malformed server response: ${e.message}"))
    } catch (e: Throwable) {
        AppResult.Failure(AppError.Unknown(e.message ?: "Unexpected error"))
    }

internal suspend fun HttpResponse.toAppError(): AppError {
    val body = runCatching { NetworkJson.decodeFromString(ErrorDto.serializer(), bodyAsText()) }.getOrNull()
    val message = body?.message ?: status.description
    return when (status) {
        HttpStatusCode.Unauthorized -> {
            AppError.Unauthorized
        }

        HttpStatusCode.NotFound -> {
            AppError.NotFound
        }

        HttpStatusCode.Conflict -> {
            AppError.Conflict(message)
        }

        HttpStatusCode.BadRequest, HttpStatusCode.UnprocessableEntity -> {
            AppError.Validation(message, body?.fieldErrors.orEmpty())
        }

        else -> {
            if (status.value >= HttpStatusCode.InternalServerError.value) AppError.Server(status.value) else AppError.Unknown(message)
        }
    }
}
