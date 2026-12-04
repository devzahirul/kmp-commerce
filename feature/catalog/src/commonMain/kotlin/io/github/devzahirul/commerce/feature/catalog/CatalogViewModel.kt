package io.github.devzahirul.commerce.feature.catalog

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.domain.repository.ProductRepository
import io.github.devzahirul.commerce.core.model.Category
import io.github.devzahirul.commerce.core.model.CategoryId
import io.github.devzahirul.commerce.core.model.Product
import io.github.devzahirul.commerce.core.model.ProductQuery
import io.github.devzahirul.commerce.core.model.SortOrder
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One immutable snapshot of everything the catalog screen renders. */
@Immutable
data class CatalogUiState(
    val query: String = "",
    val categories: List<Category> = emptyList(),
    val selectedCategory: CategoryId? = null,
    val sort: SortOrder = SortOrder.RELEVANCE,
    val products: List<Product> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreFailed: Boolean = false,
    val endReached: Boolean = false,
    val error: AppError? = null,
    internal val page: Int = 0,
) {
    val isEmpty: Boolean get() = !isLoading && error == null && products.isEmpty()

    internal val isBusy: Boolean get() = isLoading || isRefreshing || isLoadingMore
}

sealed interface CatalogAction {
    data class QueryChanged(val query: String) : CatalogAction

    data class CategorySelected(val categoryId: CategoryId?) : CatalogAction

    data class SortSelected(val sort: SortOrder) : CatalogAction

    data object LoadMore : CatalogAction

    data object Refresh : CatalogAction

    data object Retry : CatalogAction
}

/**
 * Unidirectional data flow: the screen sends [CatalogAction]s, the ViewModel owns the only
 * mutable state and exposes it as a read-only [StateFlow].
 *
 * Concurrency rules (each has a test):
 * - typing is debounced ([SEARCH_DEBOUNCE_MS]) so we don't fire a request per keystroke;
 * - any new query cancels the in-flight one (latest wins, no stale overwrite);
 * - load-more is ignored while any load is running or after the last page.
 */
@OptIn(FlowPreview::class)
class CatalogViewModel(private val repository: ProductRepository) : ViewModel() {
    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    private val searchInput = MutableStateFlow("")
    private var loadJob: Job? = null

    init {
        loadCategories()
        searchInput
            .drop(1)
            .debounce(SEARCH_DEBOUNCE_MS)
            .distinctUntilChanged()
            .onEach { reload() }
            .launchIn(viewModelScope)
        reload()
    }

    fun onAction(action: CatalogAction) {
        when (action) {
            is CatalogAction.QueryChanged -> {
                _state.update { it.copy(query = action.query) }
                searchInput.value = action.query.trim()
            }

            is CatalogAction.CategorySelected -> {
                _state.update { it.copy(selectedCategory = action.categoryId) }
                reload()
            }

            is CatalogAction.SortSelected -> {
                _state.update { it.copy(sort = action.sort) }
                reload()
            }

            CatalogAction.LoadMore -> {
                loadMore()
            }

            CatalogAction.Refresh -> {
                reload(refreshing = true)
            }

            CatalogAction.Retry -> {
                if (_state.value.categories.isEmpty()) loadCategories()
                if (_state.value.products.isEmpty()) reload() else loadMore()
            }
        }
    }

    private fun currentQuery() = with(_state.value) { ProductQuery(search = query.trim(), categoryId = selectedCategory, sort = sort) }

    private fun reload(refreshing: Boolean = false) {
        loadJob?.cancel()
        _state.update {
            it.copy(
                isLoading = !refreshing,
                isRefreshing = refreshing,
                isLoadingMore = false,
                loadMoreFailed = false,
                error = null,
                endReached = false,
                products = if (refreshing) it.products else emptyList(),
            )
        }
        val query = currentQuery()
        loadJob =
            viewModelScope.launch {
                when (val result = repository.getProducts(query, page = 0)) {
                    is AppResult.Success -> {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                products = result.value.items,
                                page = 0,
                                endReached = !result.value.hasNext,
                            )
                        }
                    }

                    is AppResult.Failure -> {
                        _state.update {
                            // Keep showing existing content on a failed refresh; only blank screens get the full error.
                            it.copy(isLoading = false, isRefreshing = false, error = result.error.takeIf { _ -> it.products.isEmpty() })
                        }
                    }
                }
            }
    }

    private fun loadMore() {
        val s = _state.value
        if (s.isBusy || s.endReached || loadJob?.isActive == true) return
        _state.update { it.copy(isLoadingMore = true, loadMoreFailed = false) }
        val query = currentQuery()
        val nextPage = s.page + 1
        loadJob =
            viewModelScope.launch {
                when (val result = repository.getProducts(query, nextPage)) {
                    is AppResult.Success -> {
                        _state.update {
                            it.copy(
                                isLoadingMore = false,
                                products = (it.products + result.value.items).distinctBy { p -> p.id },
                                page = nextPage,
                                endReached = !result.value.hasNext,
                            )
                        }
                    }

                    is AppResult.Failure -> {
                        _state.update { it.copy(isLoadingMore = false, loadMoreFailed = true) }
                    }
                }
            }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            (repository.getCategories() as? AppResult.Success)?.let { r -> _state.update { it.copy(categories = r.value) } }
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
