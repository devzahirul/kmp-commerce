package io.github.devzahirul.commerce.feature.orders

import io.github.devzahirul.commerce.core.model.OrderId
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val ordersFeatureModule =
    module {
        viewModel { AccountViewModel(get(), get()) }
        viewModel { params -> OrderDetailViewModel(OrderId(params.get()), get()) }
    }
