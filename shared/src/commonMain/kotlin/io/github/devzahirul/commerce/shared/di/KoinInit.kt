package io.github.devzahirul.commerce.shared.di

import org.koin.core.KoinApplication
import org.koin.core.context.startKoin

/** Single entry used by Android, iOS and desktop launchers. */
fun initKoin(
    config: AppConfig = AppConfig(),
    appDeclaration: KoinApplication.() -> Unit = {},
): KoinApplication =
    startKoin {
        appDeclaration()
        modules(appModules(config))
    }
