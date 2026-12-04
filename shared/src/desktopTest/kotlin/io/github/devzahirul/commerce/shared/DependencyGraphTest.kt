package io.github.devzahirul.commerce.shared

import io.github.devzahirul.commerce.core.database.JvmSqlDriverFactory
import io.github.devzahirul.commerce.core.database.SqlDriverFactory
import io.github.devzahirul.commerce.core.domain.repository.AuthRepository
import io.github.devzahirul.commerce.core.domain.repository.CartRepository
import io.github.devzahirul.commerce.core.domain.repository.OrderRepository
import io.github.devzahirul.commerce.core.domain.repository.ProductRepository
import io.github.devzahirul.commerce.feature.auth.LoginViewModel
import io.github.devzahirul.commerce.feature.cart.CartViewModel
import io.github.devzahirul.commerce.feature.catalog.CatalogViewModel
import io.github.devzahirul.commerce.feature.catalog.ProductDetailViewModel
import io.github.devzahirul.commerce.feature.checkout.CheckoutViewModel
import io.github.devzahirul.commerce.feature.orders.AccountViewModel
import io.github.devzahirul.commerce.feature.orders.OrderDetailViewModel
import io.github.devzahirul.commerce.shared.di.AppConfig
import io.github.devzahirul.commerce.shared.di.appModules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration

/**
 * Koin resolves at runtime, so a missing binding would otherwise crash on first use in
 * production. This test resolves every entry point of the real production graph on CI.
 */
class DependencyGraphTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun everyRepositoryAndViewModelResolves() {
        val testPlatform =
            module {
                single<SqlDriverFactory> { JvmSqlDriverFactory(inMemory = true) }
            }
        val koin = startKoin { modules(appModules(AppConfig(mockLatency = Duration.ZERO), platform = testPlatform)) }.koin

        koin.get<ProductRepository>()
        koin.get<CartRepository>()
        koin.get<AuthRepository>()
        koin.get<OrderRepository>()
        koin.get<ShellViewModel>()
        koin.get<CatalogViewModel>()
        koin.get<ProductDetailViewModel> { parametersOf("p001") }
        koin.get<CartViewModel>()
        koin.get<LoginViewModel>()
        koin.get<CheckoutViewModel>()
        koin.get<AccountViewModel>()
        koin.get<OrderDetailViewModel> { parametersOf("ORD-1") }
    }
}
