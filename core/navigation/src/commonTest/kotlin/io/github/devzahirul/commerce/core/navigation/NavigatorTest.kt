package io.github.devzahirul.commerce.core.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigatorTest {
    private var signedIn = false
    private val navigator = Navigator(isSignedIn = { signedIn })

    @Test
    fun `starts at catalog and cannot go back from root`() {
        assertEquals(Route.Catalog, navigator.current)
        assertFalse(navigator.goBack())
    }

    @Test
    fun `navigate pushes and back pops`() {
        navigator.navigate(Route.ProductDetail("p1"))
        assertEquals(Route.ProductDetail("p1"), navigator.current)
        assertTrue(navigator.goBack())
        assertEquals(Route.Catalog, navigator.current)
    }

    @Test
    fun `navigating to the current route is a no-op (double tap protection)`() {
        navigator.navigate(Route.ProductDetail("p1"))
        navigator.navigate(Route.ProductDetail("p1"))
        assertEquals(2, navigator.backStack.size)
    }

    @Test
    fun `auth-only route redirects to login carrying the target`() {
        navigator.navigate(Route.Checkout)
        assertEquals(Route.Login(next = Route.Checkout), navigator.current)
    }

    @Test
    fun `after sign in, login is replaced by the protected destination`() {
        navigator.navigate(Route.Cart)
        navigator.navigate(Route.Checkout)
        signedIn = true
        navigator.onSignedIn()
        assertEquals(listOf(Route.Catalog, Route.Cart, Route.Checkout), navigator.backStack.toList())
    }

    @Test
    fun `sign in without a target just closes login`() {
        navigator.navigate(Route.Login())
        signedIn = true
        navigator.onSignedIn()
        assertEquals(listOf<Route>(Route.Catalog), navigator.backStack.toList())
    }

    @Test
    fun `selecting a tab resets the stack under catalog`() {
        navigator.navigate(Route.ProductDetail("p1"))
        navigator.navigate(Route.ProductDetail("p2"))
        navigator.selectTab(TopLevelDestination.CART)
        assertEquals(listOf(Route.Catalog, Route.Cart), navigator.backStack.toList())
        assertEquals(TopLevelDestination.CART, navigator.currentTopLevel)
    }

    @Test
    fun `account tab requires auth`() {
        navigator.selectTab(TopLevelDestination.ACCOUNT)
        assertEquals(Route.Login(next = Route.Account), navigator.current)
    }

    @Test
    fun `order placed removes cart and checkout from history`() {
        signedIn = true
        navigator.selectTab(TopLevelDestination.CART)
        navigator.navigate(Route.Checkout)
        navigator.onOrderPlaced("o1")
        assertEquals(listOf(Route.Catalog, Route.OrderConfirmation("o1")), navigator.backStack.toList())
    }

    @Test
    fun `sign out drops auth-only screens`() {
        signedIn = true
        navigator.selectTab(TopLevelDestination.ACCOUNT)
        navigator.navigate(Route.OrderDetail("o1"))
        signedIn = false
        navigator.onSignedOut()
        assertEquals(listOf<Route>(Route.Catalog), navigator.backStack.toList())
    }

    @Test
    fun `back stack round-trips through serialization (process death)`() {
        val stack = listOf(Route.Catalog, Route.ProductDetail("p1"), Route.Login(next = Route.Checkout))
        assertEquals(stack, Navigator.decode(Navigator.encode(stack)))
    }
}
