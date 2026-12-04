package io.github.devzahirul.commerce.feature.auth

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val authFeatureModule =
    module {
        viewModel { LoginViewModel(get()) }
    }
