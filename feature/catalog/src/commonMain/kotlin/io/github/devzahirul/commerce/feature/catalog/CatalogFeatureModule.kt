package io.github.devzahirul.commerce.feature.catalog

import io.github.devzahirul.commerce.core.model.ProductId
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val catalogFeatureModule =
    module {
        viewModel { CatalogViewModel(get()) }
        viewModel { params -> ProductDetailViewModel(ProductId(params.get()), get(), get()) }
    }
