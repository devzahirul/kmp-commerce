package io.github.devzahirul.commerce.feature.checkout

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val checkoutFeatureModule =
    module {
        viewModel { CheckoutViewModel(get(), get(), get(), get(), get()) }
    }
