package io.github.devzahirul.commerce.shared

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import io.github.devzahirul.commerce.core.designsystem.icon.CommerceIcons
import io.github.devzahirul.commerce.core.designsystem.theme.CommerceTheme
import io.github.devzahirul.commerce.core.navigation.Navigator
import io.github.devzahirul.commerce.core.navigation.Route
import io.github.devzahirul.commerce.core.navigation.TopLevelDestination
import io.github.devzahirul.commerce.core.navigation.rememberNavigator
import io.github.devzahirul.commerce.feature.auth.LoginRoute
import io.github.devzahirul.commerce.feature.cart.CartRoute
import io.github.devzahirul.commerce.feature.catalog.CatalogRoute
import io.github.devzahirul.commerce.feature.catalog.ProductDetailRoute
import io.github.devzahirul.commerce.feature.checkout.CheckoutRoute
import io.github.devzahirul.commerce.feature.orders.AccountRoute
import io.github.devzahirul.commerce.feature.orders.OrderDetailRoute
import org.koin.compose.viewmodel.koinViewModel

/** Root composable shared by Android, iOS and desktop. */
@Composable
fun App() {
    setSingletonImageLoaderFactory { context ->
        ImageLoader
            .Builder(context)
            .components { add(KtorNetworkFetcherFactory()) }
            .crossfade(true)
            .build()
    }
    CommerceTheme {
        val shell: ShellViewModel = koinViewModel()
        val shellState by shell.state.collectAsStateWithLifecycle()
        val navigator = rememberNavigator(isSignedIn = shell::isSignedIn)

        // A 401 anywhere (or sign-out) clears the session: drop every auth-only screen.
        LaunchedEffect(shellState.isSignedIn) { if (!shellState.isSignedIn) navigator.onSignedOut() }

        Scaffold(
            topBar = { TopBar(navigator) },
            bottomBar = { BottomBar(navigator, shellState.cartCount) },
        ) { padding ->
            NavDisplay(
                backStack = navigator.backStack,
                onBack = { navigator.goBack() },
                modifier = Modifier.padding(padding),
                entryDecorators =
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        // Scopes each ViewModel to its back-stack entry: cleared when the entry is popped.
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                entryProvider =
                    entryProvider {
                        entry<Route.Catalog> { CatalogRoute(onProductClick = { navigator.navigate(Route.ProductDetail(it)) }) }
                        entry<Route.ProductDetail> { ProductDetailRoute(it.productId) }
                        entry<Route.Cart> {
                            CartRoute(
                                onCheckout = { navigator.navigate(Route.Checkout) },
                                onBrowse = { navigator.selectTab(TopLevelDestination.SHOP) },
                                onProductClick = { id -> navigator.navigate(Route.ProductDetail(id)) },
                            )
                        }
                        entry<Route.Checkout> {
                            CheckoutRoute(
                                onOrderPlaced = navigator::onOrderPlaced,
                                onSignInRequired = { navigator.navigate(Route.Login(next = Route.Checkout)) },
                            )
                        }
                        entry<Route.OrderConfirmation> {
                            OrderDetailRoute(
                                it.orderId,
                                isConfirmation = true,
                                onContinueShopping = { navigator.selectTab(TopLevelDestination.SHOP) },
                            )
                        }
                        entry<Route.Account> {
                            AccountRoute(onOrderClick = { id ->
                                navigator.navigate(Route.OrderDetail(id))
                            }, onSignedOut = navigator::onSignedOut)
                        }
                        entry<Route.OrderDetail> { OrderDetailRoute(it.orderId, isConfirmation = false, onContinueShopping = {}) }
                        entry<Route.Login> { LoginRoute(onSignedIn = navigator::onSignedIn) }
                    },
            )
        }
    }
}

@Composable
private fun TopBar(navigator: Navigator) {
    val current = navigator.current
    CenterAlignedTopAppBar(
        title = { Text(current.title) },
        navigationIcon = {
            if (navigator.backStack.size > 1) {
                IconButton(onClick = { navigator.goBack() }) { Icon(CommerceIcons.Back, contentDescription = "Back") }
            }
        },
    )
}

@Composable
private fun BottomBar(
    navigator: Navigator,
    cartCount: Int,
) {
    NavigationBar {
        TopLevelDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = navigator.currentTopLevel == destination,
                onClick = { navigator.selectTab(destination) },
                label = { Text(destination.label) },
                icon = {
                    if (destination == TopLevelDestination.CART && cartCount > 0) {
                        BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) { Icon(destination.icon, contentDescription = null) }
                    } else {
                        Icon(destination.icon, contentDescription = null)
                    }
                },
                modifier =
                    Modifier.semantics {
                        if (destination == TopLevelDestination.CART) contentDescription = "Cart, $cartCount items"
                    },
            )
        }
    }
}

private val TopLevelDestination.icon
    get() =
        when (this) {
            TopLevelDestination.SHOP -> CommerceIcons.Store
            TopLevelDestination.CART -> CommerceIcons.Cart
            TopLevelDestination.ACCOUNT -> CommerceIcons.Person
        }

private val Route.title: String
    get() =
        when (this) {
            Route.Catalog -> "KMP Commerce"
            is Route.ProductDetail -> "Product"
            Route.Cart -> "Cart"
            Route.Checkout -> "Checkout"
            is Route.OrderConfirmation -> "Order placed"
            Route.Account -> "Account"
            is Route.OrderDetail -> "Order"
            is Route.Login -> "Sign in"
        }
