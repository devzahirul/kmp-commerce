package io.github.devzahirul.commerce.shared.di

import io.github.devzahirul.commerce.core.database.NativeSqlDriverFactory
import io.github.devzahirul.commerce.core.database.SqlDriverFactory
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.dsl.module

actual fun platformModule() =
    module {
        single<SqlDriverFactory> { NativeSqlDriverFactory() }
        single<HttpClientEngine> { Darwin.create() }
    }
