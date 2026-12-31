package com.backcaps.delicaciasphere

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import com.backcaps.delicaciasphere.core.Api
import com.backcaps.delicaciasphere.core.ApiException
import com.backcaps.delicaciasphere.core.AppState
import com.backcaps.delicaciasphere.core.DeliveryPlace
import com.backcaps.delicaciasphere.core.Phase
import com.backcaps.delicaciasphere.ui.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** What the app asks the server for, and when. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w392dp-h851dp-xhdpi")
class KeptTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val asked = mutableListOf<String>()
    private lateinit var app: AppState

    private fun open(signedIn: Boolean = true, answer: (String, String) -> String = Demo::answer) {
        app = AppState(compose.activity.application, Api().apply { demo = { method, path -> asked += "$method $path"; answer(method, path) }; if (signedIn) token = "demo" })
        compose.setContent { CompositionLocalProvider(LocalInspectionMode provides true) { Root(app) } }
        repeat(40) { if (app.phase == Phase.Splash) settle(100) }
        settle(500)
    }
    private fun settle(millis: Long) {
        ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS)
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }
    private fun go(route: Any) { compose.runOnIdle { app.opening = route }; settle(600) }
    private fun times(call: String) = asked.count { it == call }

    @Test fun tabsAndShopsDoNotLoadAgain() {
        open()
        assertEquals(1, times("GET home"))
        go(ChatsRoute); go(BucketRoute); go(ProfileRoute); go(HomeRoute)
        go(ShopRoute("biryani-darbar-8")); go(HomeRoute); go(ShopRoute("biryani-darbar-8")); go(DishRoute("biryani-darbar-8", 17))
        compose.onAllNodesWithContentDescription("Loading").fetchSemanticsNodes().let { assertTrue("grey shapes on a page seen before", it.isEmpty()) }
        assertEquals(1, times("GET home"))
        assertEquals(1, times("GET shops/biryani-darbar-8"))
    }

    @Test fun aNewPlaceLoadsHomeAgain() {
        open()
        compose.runOnIdle { runBlocking { app.choose(DeliveryPlace(details = "Street 5", latitude = 33.6, longitude = 73.0)) } }
        settle(600)
        assertEquals(2, times("GET home"))
    }

    @Test fun aPlaceChosenBeforeSigningInIsSaved() {
        open(signedIn = false) { method, path -> if ("$method $path" == "GET addresses") """{"data":[]}""" else Demo.answer(method, path) }
        compose.runOnIdle { runBlocking { app.choose(DeliveryPlace(details = "Street 5", latitude = 33.6, longitude = 73.0)) } }
        assertEquals(0, times("POST addresses"))
        compose.runOnIdle { kotlinx.coroutines.MainScope().launch { app.login("a@b.c", "test") } }
        settle(800)
        assertEquals(1, times("POST addresses"))
        assertNotNull(app.place?.addressId)
    }

    /** Every page is opened, then the server stops answering, and every page is opened again. */
    @Test fun everyPageOpensWithWhatItHad() {
        var isOff = false
        open { method, path -> if (isOff) throw ApiException(0, "No connection") else Demo.answer(method, path) }
        val shop = "biryani-darbar-8"
        val pages = listOf(HomeRoute, ShopsRoute(), ShopsRoute(7, "Biryani & Rice"), ShopRoute(shop), DishRoute(shop, 17), ReviewsRoute(shop), SearchRoute, BucketRoute, CheckoutRoute, OrdersRoute,
            OrderRoute("DS-10482"), OrderRoute("DS-10391"), TrackRoute("DS-10482"), ChatsRoute, ChatRoute(31, "Hassaan Awan"), ProfileRoute, AddressesRoute, FavoritesRoute, NotificationsRoute, HelpRoute)
        pages.forEach { go(it) }
        isOff = true
        pages.forEach { page ->
            go(page)
            assertTrue("grey shapes on $page", compose.onAllNodesWithContentDescription("Loading").fetchSemanticsNodes().isEmpty())
            assertTrue("a problem on $page", compose.onAllNodesWithText("That did not load").fetchSemanticsNodes().isEmpty())
            assertTrue("a problem on $page", compose.onAllNodesWithText("No connection").fetchSemanticsNodes().isEmpty())
        }
    }

    @Test fun whatWasTypedAtCheckoutStays() {
        open()
        go(CheckoutRoute)
        compose.runOnIdle { app.draft.note = "Ring the bell" }
        go(BucketRoute); go(CheckoutRoute)
        compose.onAllNodesWithText("Ring the bell").fetchSemanticsNodes().let { assertEquals(1, it.size) }
    }

    @Test fun signingOutForgetsWhatWasKept() {
        open()
        go(FavoritesRoute); go(ChatsRoute); go(OrdersRoute)
        assertTrue(app.kept.keys.containsAll(listOf("favorites", "chats", "orders")))
        compose.runOnIdle { app.logout() }
        settle(600)
        assertTrue("${app.kept.keys}", app.kept.keys.none { it in listOf("favorites", "chats", "orders") })
    }
}
