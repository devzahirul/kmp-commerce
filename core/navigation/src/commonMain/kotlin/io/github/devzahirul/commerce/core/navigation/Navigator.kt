package io.github.devzahirul.commerce.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * App-owned back stack (Navigation 3 style): a plain observable list, so every navigation rule is
 * a unit-testable function instead of NavController internals.
 *
 * Rules:
 * - [Route.Catalog] is always the root, so Back from any tab returns to the shop.
 * - Selecting a tab resets the stack to `[Catalog, tab]` (no unbounded stack growth).
 * - Navigating to an auth-only route while signed out pushes [Route.Login] carrying the target.
 */
class Navigator(
    initial: List<Route> = listOf(Route.Catalog),
    private val isSignedIn: () -> Boolean,
) {
    init {
        require(initial.isNotEmpty()) { "Back stack cannot be empty" }
    }

    val backStack: SnapshotStateList<Route> = initial.toMutableStateList()

    val current: Route get() = backStack.last()

    val currentTopLevel: TopLevelDestination?
        get() = backStack.asReversed().firstNotNullOfOrNull { r -> TopLevelDestination.entries.firstOrNull { it.route == r } }

    fun navigate(route: Route) {
        val target = guard(route)
        if (target == current) return
        backStack.add(target)
    }

    fun selectTab(destination: TopLevelDestination) {
        val target = guard(destination.route)
        backStack.clear()
        backStack.add(Route.Catalog)
        if (target != Route.Catalog) backStack.add(target)
    }

    /** @return false when already at the root, so the platform can close the app. */
    fun goBack(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    /** Replaces the Login screen with the destination it was protecting. */
    fun onSignedIn() {
        val login = current as? Route.Login ?: return
        backStack.removeAt(backStack.lastIndex)
        navigate(login.next ?: return)
    }

    /** Order placed: checkout must not be reachable with Back (it would re-show a paid cart). */
    fun onOrderPlaced(orderId: String) {
        backStack.removeAll { it == Route.Checkout || it == Route.Cart }
        backStack.add(Route.OrderConfirmation(orderId))
    }

    /** Signed out: drop every auth-only screen. */
    fun onSignedOut() {
        backStack.removeAll { it.requiresAuth }
        if (backStack.isEmpty()) backStack.add(Route.Catalog)
    }

    private fun guard(route: Route): Route = if (route.requiresAuth && !isSignedIn()) Route.Login(next = route) else route

    companion object {
        private val json = Json { classDiscriminator = "type" }
        private val serializer = ListSerializer(Route.serializer())

        fun encode(stack: List<Route>): String = json.encodeToString(serializer, stack)

        fun decode(saved: String): List<Route> = json.decodeFromString(serializer, saved)

        /** Saves the stack as JSON so it survives configuration change and process death. */
        fun saver(isSignedIn: () -> Boolean): Saver<Navigator, String> =
            Saver(
                save = { encode(it.backStack.toList()) },
                restore = { Navigator(runCatching { decode(it) }.getOrDefault(listOf(Route.Catalog)), isSignedIn) },
            )
    }
}

@Composable
fun rememberNavigator(isSignedIn: () -> Boolean): Navigator =
    rememberSaveable(saver = Navigator.saver(isSignedIn)) { Navigator(isSignedIn = isSignedIn) }
