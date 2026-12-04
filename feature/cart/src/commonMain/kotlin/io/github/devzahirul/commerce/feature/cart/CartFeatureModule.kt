package io.github.devzahirul.commerce.feature.cart

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val cartFeatureModule =
    module {
        viewModel { CartViewModel(get(), get()) }
    }
