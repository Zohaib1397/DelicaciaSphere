package com.backcaps.delicaciasphere

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import coil.Coil
import coil.EventListener
import coil.ImageLoader
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.backcaps.delicaciasphere.core.Api
import com.backcaps.delicaciasphere.core.AppState
import com.backcaps.delicaciasphere.core.Phase
import com.backcaps.delicaciasphere.ui.*
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** The offline demo answers, the same ones the iPhone app shows with `--demo`. Written by demo/build.py. */
object Demo {
    private fun read(file: String) = Json.parseToJsonElement(Demo::class.java.getResource(file)!!.readText()).jsonObject
    private val answers = read("/demo.json")
    private val partner by lazy { read("/partner.json") }
    /** The Partner app's answers, for "shop" or "driver". Written by demo/partner.py. */
    fun partner(side: String): (String, String) -> String = { method, path -> answer(method, path, partner[side]!!.jsonObject) }
    fun answer(method: String, path: String) = answer(method, path, answers)
    private fun answer(method: String, path: String, answers: kotlinx.serialization.json.JsonObject): String {
        val parts = path.split('/')
        return (answers["$method $path"] ?: answers.entries.firstOrNull { (key, _) ->
            val pattern = key.substringAfter(' ').split('/')
            key.startsWith("$method ") && (pattern.size == parts.size || (pattern.last() == "*" && method != "GET" && parts.size > pattern.size)) && pattern.zip(parts).all { (a, b) -> a == "*" || a == b }
        }?.value)?.toString() ?: "{}"
    }
}

/** Draws every screen and saves it in build/screens, so that each can be looked at without a phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w392dp-h851dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val loading = AtomicInteger()
    private lateinit var app: AppState

    @Before fun pictures() {
        val listener = object : EventListener {
            override fun onStart(request: ImageRequest) { loading.incrementAndGet() }
            override fun onCancel(request: ImageRequest) { loading.decrementAndGet() }
            override fun onError(request: ImageRequest, result: ErrorResult) { loading.decrementAndGet() }
            override fun onSuccess(request: ImageRequest, result: SuccessResult) { loading.decrementAndGet() }
        }
        Coil.setImageLoader(ImageLoader.Builder(compose.activity).eventListener(listener).allowHardware(false).build())
    }

    private fun open(signedIn: Boolean) {
        app = AppState(compose.activity.application, Api().apply { demo = Demo::answer; if (signedIn) token = "demo" })
        compose.setContent { CompositionLocalProvider(LocalInspectionMode provides true) { Root(app) } }
        // Robolectric's clock only moves when told to.
        repeat(40) { if (app.phase == Phase.Splash) settle(100) }
        check(app.phase != Phase.Splash) { "still on the splash screen: ${app.startProblem}" }
        check(app.isSignedIn == signedIn && app.phase == if (signedIn) Phase.Main else Phase.Welcome) { "wrong start: ${app.phase}" }
    }

    private fun settle(millis: Long) {
        ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS)
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun save(name: String) {
        repeat(4) { settle(150) }
        val end = System.currentTimeMillis() + 5_000
        while (loading.get() > 0 && System.currentTimeMillis() < end) { Thread.sleep(40); settle(20) }
        settle(300)
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File("build/screens/$name.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun screens(vararg list: Pair<String, Any>) {
        open(signedIn = true)
        list.forEach { (name, route) -> compose.runOnIdle { app.opening = route }; compose.waitForIdle(); save(name) }
    }

    @Test fun browsing() = screens("01-home" to HomeRoute, "02-shops" to ShopsRoute(), "03-category" to ShopsRoute(7, "Biryani & Rice"), "04-shop" to ShopRoute("biryani-darbar-8"), "05-dish" to DishRoute("biryani-darbar-8", 17), "06-reviews" to ReviewsRoute("biryani-darbar-8"), "07-search" to SearchRoute)
    @Test fun ordering() = screens("10-bucket" to BucketRoute, "11-checkout" to CheckoutRoute, "12-orders" to OrdersRoute, "13-order" to OrderRoute("DS-10482"), "14-delivered" to OrderRoute("DS-10391"), "15-track" to TrackRoute("DS-10482"))
    @Test fun account() = screens("20-chats" to ChatsRoute, "21-chat" to ChatRoute(31, "Hassaan Awan"), "22-profile" to ProfileRoute, "23-info" to PersonalInfoRoute, "24-addresses" to AddressesRoute, "25-favorites" to FavoritesRoute, "26-notifications" to NotificationsRoute, "27-help" to HelpRoute)

    /** Tall enough to see the parts below the fold. */
    @Test @Config(qualifiers = "w392dp-h1750dp-xhdpi") fun wholePages() = screens("40-home" to HomeRoute, "41-dish" to DishRoute("biryani-darbar-8", 17), "42-bucket" to BucketRoute, "43-order" to OrderRoute("DS-10482"))

    @Test fun guest() {
        open(signedIn = false)
        save("30-login")
        compose.runOnIdle { app.continueAsGuest() }
        compose.runOnIdle { app.opening = ProfileRoute }
        save("31-guest-profile")
    }
}
