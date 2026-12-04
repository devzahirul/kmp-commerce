package io.github.devzahirul.commerce.core.network

import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.io.IOException
import kotlinx.serialization.json.Json

data class NetworkConfig(
    val baseUrl: String,
    val enableLogging: Boolean = false,
    /** Retries for *idempotent* requests only (GET). Non-idempotent POSTs rely on idempotency keys. */
    val maxRetries: Int = 2,
    val requestTimeoutMillis: Long = 15_000,
)

/** Supplies the current bearer token; read per request so login/logout take effect immediately. */
fun interface TokenProvider {
    fun token(): String?
}

val NetworkJson: Json =
    Json {
        // Forward compatibility: new server fields must not crash shipped app versions.
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

private const val CONNECT_TIMEOUT_MS = 10_000L

/**
 * One configured [HttpClient] for the whole app. The [engine] is injected so the same pipeline
 * runs against OkHttp (Android), Darwin (iOS), Java (desktop) or the in-process mock backend.
 */
fun createHttpClient(
    engine: HttpClientEngine,
    config: NetworkConfig,
    tokenProvider: TokenProvider,
): HttpClient =
    HttpClient(engine) {
        // Non-2xx responses throw ResponseException, which apiCall() maps to AppError.
        expectSuccess = true

        install(ContentNegotiation) { json(NetworkJson) }
        install(HttpTimeout) {
            requestTimeoutMillis = config.requestTimeoutMillis
            connectTimeoutMillis = CONNECT_TIMEOUT_MS
        }
        if (config.maxRetries > 0) {
            install(HttpRequestRetry) {
                maxRetries = config.maxRetries
                retryIf { request, response ->
                    request.method == HttpMethod.Get && response.status.value >= HttpStatusCode.InternalServerError.value
                }
                retryOnExceptionIf { request, cause -> request.method == HttpMethod.Get && cause is IOException }
                exponentialDelay()
            }
        }
        install(
            createClientPlugin("BearerToken") {
                onRequest { request, _ ->
                    tokenProvider.token()?.let { request.headers[HttpHeaders.Authorization] = "Bearer $it" }
                }
            },
        )
        if (config.enableLogging) {
            install(Logging) {
                level = LogLevel.INFO
                logger =
                    object : io.ktor.client.plugins.logging.Logger {
                        override fun log(message: String) = Logger.withTag("HTTP").d { message }
                    }
                // Never write credentials to logs (they end up in crash reports and logcat).
                sanitizeHeader { it == HttpHeaders.Authorization }
            }
        }
        defaultRequest {
            url(config.baseUrl)
            contentType(ContentType.Application.Json)
        }
    }
