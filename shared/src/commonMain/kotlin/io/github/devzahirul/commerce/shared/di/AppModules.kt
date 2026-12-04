package io.github.devzahirul.commerce.shared.di

import io.github.devzahirul.commerce.core.common.DefaultDispatcherProvider
import io.github.devzahirul.commerce.core.common.DispatcherProvider
import io.github.devzahirul.commerce.core.common.IdGenerator
import io.github.devzahirul.commerce.core.data.AuthRepositoryImpl
import io.github.devzahirul.commerce.core.data.CartRepositoryImpl
import io.github.devzahirul.commerce.core.data.InMemorySessionStore
import io.github.devzahirul.commerce.core.data.OrderRepositoryImpl
import io.github.devzahirul.commerce.core.data.ProductRepositoryImpl
import io.github.devzahirul.commerce.core.data.SessionStore
import io.github.devzahirul.commerce.core.database.createDatabase
import io.github.devzahirul.commerce.core.domain.pricing.PriceCalculator
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRepository
import io.github.devzahirul.commerce.core.domain.repository.ProductRepository
import io.github.devzahirul.commerce.core.domain.usecase.AddToCartUseCase
import io.github.devzahirul.commerce.core.domain.usecase.ObserveCartSummaryUseCase
import io.github.devzahirul.commerce.core.domain.usecase.PlaceOrderUseCase
import io.github.devzahirul.commerce.core.domain.usecase.UpdateCartQuantityUseCase
import io.github.devzahirul.commerce.core.mockbackend.MockBackend
import io.github.devzahirul.commerce.core.mockbackend.MockBackendConfig
import io.github.devzahirul.commerce.core.network.CommerceApi
import io.github.devzahirul.commerce.core.network.NetworkConfig
import io.github.devzahirul.commerce.core.network.TokenProvider
import io.github.devzahirul.commerce.core.network.createHttpClient
import io.github.devzahirul.commerce.feature.auth.authFeatureModule
import io.github.devzahirul.commerce.feature.cart.cartFeatureModule
import io.github.devzahirul.commerce.feature.catalog.catalogFeatureModule
import io.github.devzahirul.commerce.feature.checkout.checkoutFeatureModule
import io.github.devzahirul.commerce.feature.orders.ordersFeatureModule
import io.github.devzahirul.commerce.shared.ShellViewModel
import io.ktor.client.engine.HttpClientEngine
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Environment switch. The *only* difference between the demo app and a production build pointed
 * at a real API is which [HttpClientEngine] + base URL are bound below (#21).
 */
data class AppConfig(
    val useMockBackend: Boolean = true,
    val baseUrl: String = MockBackend.BASE_URL,
    val enableNetworkLogging: Boolean = false,
    val mockLatency: Duration = 600.milliseconds,
    val mockFailureRate: Double = 0.0,
)

/** Supplied per platform: HTTP engine and SQLite driver factory. */
expect fun platformModule(): Module

fun appModules(
    config: AppConfig,
    platform: Module = platformModule(),
): List<Module> =
    listOf(
        platform,
        coreModule(config),
        dataModule,
        domainModule,
        shellModule,
        authFeatureModule,
        catalogFeatureModule,
        cartFeatureModule,
        checkoutFeatureModule,
        ordersFeatureModule,
    )

internal fun coreModule(config: AppConfig) =
    module {
        single<DispatcherProvider> { DefaultDispatcherProvider }
        single<IdGenerator> { IdGenerator.Random }
        single<Clock> { Clock.System }
        single<SessionStore> { InMemorySessionStore() }

        if (config.useMockBackend) {
            single { MockBackend(MockBackendConfig(latency = config.mockLatency, failureRate = config.mockFailureRate)) }
            single<HttpClientEngine>(createdAtStart = false) { get<MockBackend>().engine }
        }
        single {
            val sessionStore = get<SessionStore>()
            createHttpClient(
                engine = if (config.useMockBackend) get<MockBackend>().engine else get<HttpClientEngine>(),
                config = NetworkConfig(baseUrl = config.baseUrl, enableLogging = config.enableNetworkLogging),
                tokenProvider = TokenProvider { sessionStore.session.value?.token },
            )
        }
        single { CommerceApi(get()) }
        single { createDatabase(get()) }
    }

internal val dataModule =
    module {
        single<ProductRepository> { ProductRepositoryImpl(get(), get(), get()) }
        single<CartRepository> { CartRepositoryImpl(get(), get(), get()) }
        single<AuthRepository> { AuthRepositoryImpl(get(), get()) }
        single<OrderRepository> { OrderRepositoryImpl(get(), get()) }
    }

internal val domainModule =
    module {
        single { PriceCalculator() }
        factory { AddToCartUseCase(get()) }
        factory { UpdateCartQuantityUseCase(get()) }
        factory { ObserveCartSummaryUseCase(get(), get()) }
        factory { PlaceOrderUseCase(get(), get(), get()) }
    }

internal val shellModule =
    module {
        viewModel { ShellViewModel(get(), get()) }
    }
