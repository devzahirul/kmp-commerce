package io.github.devzahirul.commerce.shared.di

import io.github.devzahirul.commerce.core.database.AndroidSqlDriverFactory
import io.github.devzahirul.commerce.core.database.SqlDriverFactory
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

actual fun platformModule() =
    module {
        single<SqlDriverFactory> { AndroidSqlDriverFactory(androidContext()) }
        single<HttpClientEngine> { OkHttp.create() }
    }
