package io.github.devzahirul.commerce.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.devzahirul.commerce.core.common.userMessage
import io.github.devzahirul.commerce.core.designsystem.component.EmptyState
import io.github.devzahirul.commerce.core.designsystem.component.ErrorState
import io.github.devzahirul.commerce.core.designsystem.component.LoadingState
import io.github.devzahirul.commerce.core.designsystem.component.ProductCard
import io.github.devzahirul.commerce.core.designsystem.icon.CommerceIcons
import io.github.devzahirul.commerce.core.model.SortOrder
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.koin.compose.viewmodel.koinViewModel

/** Stateful entry point: wires the ViewModel. Kept separate so [CatalogScreen] is a pure function of state. */
@Composable
fun CatalogRoute(
    onProductClick: (String) -> Unit,
    viewModel: CatalogViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CatalogScreen(state = state, onAction = viewModel::onAction, onProductClick = onProductClick)
}

@Composable
fun CatalogScreen(
    state: CatalogUiState,
    onAction: (CatalogAction) -> Unit,
    onProductClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { onAction(CatalogAction.QueryChanged(it)) },
            placeholder = { Text("Search products") },
            leadingIcon = { Icon(CommerceIcons.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("search"),
        )
        FilterBar(state, onAction)
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onAction(CatalogAction.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoading -> LoadingState()
                state.error != null -> ErrorState(state.error.userMessage, onRetry = { onAction(CatalogAction.Retry) })
                state.isEmpty -> EmptyState("No products found", "Try a different search or category.")
                else -> ProductGrid(state, onAction, onProductClick)
            }
        }
    }
}

@Composable
private fun FilterBar(
    state: CatalogUiState,
    onAction: (CatalogAction) -> Unit,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            FilterChip(
                selected = state.selectedCategory == null,
                onClick = { onAction(CatalogAction.CategorySelected(null)) },
                label = { Text("All") },
            )
        }
        items(state.categories, key = { it.id.value }) { category ->
            FilterChip(
                selected = state.selectedCategory == category.id,
                onClick = { onAction(CatalogAction.CategorySelected(category.id)) },
                label = { Text(category.name) },
            )
        }
        item {
            Box {
                TextButton(onClick = { sortMenuOpen = true }) { Text("Sort: ${state.sort.label}") }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    SortOrder.entries.forEach { sort ->
                        DropdownMenuItem(text = { Text(sort.label) }, onClick = {
                            sortMenuOpen = false
                            onAction(CatalogAction.SortSelected(sort))
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductGrid(
    state: CatalogUiState,
    onAction: (CatalogAction) -> Unit,
    onProductClick: (String) -> Unit,
) {
    val gridState = rememberLazyGridState()
    // Prefetch: request the next page when the user is within a few items of the end.
    val shouldLoadMore by remember {
        derivedStateOf {
            val last =
                gridState.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: 0
            last >= gridState.layoutInfo.totalItemsCount - PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(gridState) {
        snapshotFlow { shouldLoadMore }.distinctUntilChanged().filter { it }.collect { onAction(CatalogAction.LoadMore) }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        state = gridState,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("product-grid"),
    ) {
        items(state.products, key = { it.id.value }, contentType = { "product" }) { product ->
            ProductCard(product, onClick = { onProductClick(product.id.value) })
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                when {
                    state.isLoadingMore -> CircularProgressIndicator()
                    state.loadMoreFailed -> TextButton(onClick = { onAction(CatalogAction.Retry) }) { Text("Couldn't load more. Retry") }
                }
            }
        }
    }
}

internal val SortOrder.label: String
    get() =
        when (this) {
            SortOrder.RELEVANCE -> "Relevance"
            SortOrder.PRICE_LOW_TO_HIGH -> "Price: low to high"
            SortOrder.PRICE_HIGH_TO_LOW -> "Price: high to low"
            SortOrder.RATING -> "Top rated"
        }

private const val PREFETCH_DISTANCE = 6
