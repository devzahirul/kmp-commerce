package io.github.devzahirul.commerce.core.data

import co.touchlab.kermit.Logger
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.DispatcherProvider
import io.github.devzahirul.commerce.core.common.map
import io.github.devzahirul.commerce.core.database.CachedProductEntity
import io.github.devzahirul.commerce.core.database.CommerceDatabase
import io.github.devzahirul.commerce.core.domain.repository.ProductRepository
import io.github.devzahirul.commerce.core.model.Category
import io.github.devzahirul.commerce.core.model.CategoryId
import io.github.devzahirul.commerce.core.model.Money
import io.github.devzahirul.commerce.core.model.Page
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductId
import io.github.devzahirul.commerce.core.model.ProductQuery
import io.github.devzahirul.commerce.core.network.CommerceApi
import io.github.devzahirul.commerce.core.network.dto.currencyOf
import io.github.devzahirul.commerce.core.network.dto.toDomain
import kotlinx.coroutines.withContext

/**
 * Network-first with an offline fallback for the default catalog page.
 *
 * Why not cache-first (stale-while-revalidate) everywhere: prices and stock change, and showing a
 * stale price at checkout is worse than a spinner. Only the *browse* entry point falls back to
 * cache, and the server re-prices every order anyway.
 */
class ProductRepositoryImpl(
    private val api: CommerceApi,
    private val database: CommerceDatabase,
    private val dispatchers: DispatcherProvider,
    private val pageSize: Int = DEFAULT_PAGE_SIZE,
) : ProductRepository {
    private val queries get() = database.cachedProductEntityQueries

    override suspend fun getProducts(
        query: ProductQuery,
        page: Int,
    ): AppResult<Page<Product>> {
        val isDefaultFirstPage = page == 0 && query == ProductQuery()
        val result =
            api
                .products(
                    page = page,
                    pageSize = pageSize,
                    search = query.search,
                    categoryId = query.categoryId?.value,
                    sort = query.sort.name,
                ).map { dto -> Page(dto.items.map { it.toDomain() }, dto.page, hasNext = (dto.page + 1) * dto.pageSize < dto.total) }

        return when {
            result is AppResult.Success && isDefaultFirstPage -> {
                result.also { cache(it.value.items) }
            }

            result is AppResult.Failure && result.error == AppError.Network && isDefaultFirstPage -> {
                val cached = withContext(dispatchers.io) { queries.selectAll().executeAsList() }
                if (cached.isEmpty()) result else AppResult.Success(Page(cached.map { it.toDomain() }, page = 0, hasNext = false))
            }

            else -> {
                result
            }
        }
    }

    override suspend fun getProduct(id: ProductId): AppResult<Product> {
        val result = api.product(id.value).map { it.toDomain() }
        if (result is AppResult.Failure && result.error == AppError.Network) {
            val cached = withContext(dispatchers.io) { queries.selectById(id.value).executeAsOneOrNull() }
            if (cached != null) return AppResult.Success(cached.toDomain())
        }
        return result
    }

    override suspend fun getCategories(): AppResult<List<Category>> = api.categories().map { list -> list.map { it.toDomain() } }

    private suspend fun cache(products: List<Product>) =
        withContext(dispatchers.io) {
            runCatching {
                queries.transaction {
                    queries.deleteAll()
                    products.forEachIndexed { index, p -> queries.insert(p.toEntity(index.toLong())) }
                }
            }.onFailure { Logger.withTag("ProductRepository").w(it) { "Failed to cache products" } }
        }

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
    }
}

private fun Product.toEntity(position: Long) =
    CachedProductEntity(
        id = id.value,
        title = title,
        description = description,
        priceMinor = price.amountMinor,
        currency = price.currency.name,
        imageUrl = imageUrl,
        categoryId = category.id.value,
        categoryName = category.name,
        rating = rating,
        ratingCount = ratingCount.toLong(),
        stock = stock.toLong(),
        position = position,
    )

private fun CachedProductEntity.toDomain() =
    Product(
        id = ProductId(id),
        title = title,
        description = description,
        price = Money(priceMinor, currencyOf(currency)),
        imageUrl = imageUrl,
        category = Category(CategoryId(categoryId), categoryName),
        rating = rating,
        ratingCount = ratingCount.toInt(),
        stock = stock.toInt(),
    )
