package io.github.devzahirul.commerce.core.data

import io.github.devzahirul.commerce.core.common.DispatcherProvider
import io.github.devzahirul.commerce.core.database.CommerceDatabase
import io.github.devzahirul.commerce.core.mockbackend.MockBackend
import io.github.devzahirul.commerce.core.mockbackend.MockBackendConfig
import io.github.devzahirul.commerce.core.network.CommerceApi
import io.github.devzahirul.commerce.core.network.NetworkConfig
import io.github.devzahirul.commerce.core.network.createHttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.random.Random
import kotlin.time.Duration

/** Wires the *real* data stack (Ktor pipeline + SQLite) against the in-process mock backend. */
class DataTestHarness(dispatcher: CoroutineDispatcher) {
    val backend = MockBackend(MockBackendConfig(latency = Duration.ZERO, random = Random(7)))
    val sessionStore = InMemorySessionStore()
    val api =
        CommerceApi(
            createHttpClient(backend.engine, NetworkConfig(MockBackend.BASE_URL, maxRetries = 0)) { sessionStore.session.value?.token },
        )
    val database = CommerceDatabase(inMemorySqlDriver())
    val dispatchers =
        object : DispatcherProvider {
            override val io = dispatcher
            override val default = dispatcher
        }
}
