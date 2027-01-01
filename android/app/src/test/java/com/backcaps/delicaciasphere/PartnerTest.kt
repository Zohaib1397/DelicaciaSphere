package com.backcaps.delicaciasphere

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.backcaps.delicaciasphere.core.*
import com.backcaps.delicaciasphere.partner.*
import com.backcaps.delicaciasphere.ui.*
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** The shop's and the driver's side, drawn into build/screens and tried out with sample answers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w392dp-h851dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PartnerTest : PartnerRun() {
    private fun save(name: String) {
        repeat(3) { settle(200) }
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            File("build/screens/$name.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    private fun show(name: String, route: Any) { compose.runOnIdle { app.opening = route }; settle(500); save(name) }

    @Test @Config(qualifiers = "w392dp-h1500dp-xhdpi") fun shop() {
        open("shop"); save("p1-shop-home")
        show("p2-orders", ShopOrdersRoute); show("p3-order", OrderRoute("DS-10490")); show("p4-menu", MenuRoute); show("p5-reviews", ShopReviewsRoute); show("p6-profile", ProfileRoute)
    }
    @Test @Config(qualifiers = "w392dp-h2300dp-xhdpi") fun shopForms() {
        open("shop"); show("p7-dish", DishEditRoute(17)); show("p8-shop-profile", ShopProfileRoute); show("p9-delivery", ShopDeliveryRoute)
        show("q1-drivers", OwnDriversRoute); show("q2-payments", PaymentsRoute); show("q3-account", ShopAccountRoute); show("q4-statements", StatementsRoute); show("q5-statement", StatementRoute(5))
        show("r1-offers", OffersRoute); compose.onAllNodesWithText("Change").onFirst().performClick(); settle(500); save("r2-offer"); show("r3-extras", ExtrasRoute); compose.onNodeWithText("Drinks").performClick(); settle(500); save("r4-drinks")
    }
    @Test fun changesAreNotLostByGoingBack() {
        open("shop")
        compose.runOnIdle { app.opening = DishEditRoute(17) }; settle(600)
        compose.onNodeWithText("30 min").performScrollTo().performClick(); settle(200)
        compose.onNodeWithContentDescription("Back").performClick(); settle(300)
        compose.onNodeWithText("Leave without saving?").assertExists()
        compose.onNodeWithText("Keep editing").performClick(); settle(300)
        compose.onNodeWithText("Save dish").performClick(); settle(500)
        assertTrue("POST vendor/products/17" in asked)
    }
    /** The styles with a picture, drawn with a real one: the words must stay readable and nothing may spill out. */
    @Test fun bannersWithPictures() {
        val picture = java.io.File("src/main/res/drawable-nodpi/logo.png").readBytes()
        val b = Banner(1, "Hot & Crispy Offer", "Get up to 20% off", href = "#", discountPercent = "20")
        app = AppState(compose.activity.application, Api().apply { demo = Demo.partner("shop") }, isPartner = true)
        compose.setContent { CompositionLocalProvider(LocalInspectionMode provides true, LocalApp provides app) { androidx.compose.material3.MaterialTheme(typography = androidx.compose.material3.Typography()) {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier, androidx.compose.foundation.layout.Arrangement.spacedBy(androidx.compose.ui.unit.Dp(10f))) {
                listOf(b.copy(style = "background"), b.copy(style = "background", textAlign = "right", textColor = "dark", shadeStrength = "strong"), b.copy(style = "color", textAlign = "left"), b.copy(style = "picture", pictureFit = "whole"), b.copy(style = "picture"))
                    .forEach { BannerSlide(it, androidx.compose.ui.unit.Dp(if (it.style == "picture") 112f else 160f), picture) }
            }
        } } }
        settle(400); save("s1-banners")
    }
    /** Sharing ends with the job, but not because the phone lost its connection for a moment. */
    @Test fun sharingThePlaceEndsWithTheJob() { listOf(401, 403, 404, 422).forEach { assertTrue(LocationService.isOver(it)) }; listOf(0, 429, 500, 503).forEach { assertFalse(LocationService.isOver(it)) } }
    /** An offer cannot be brought back, so one tap never deletes it. */
    @Test fun deletingAnOfferAsks() {
        open("shop")
        compose.runOnIdle { app.opening = OffersRoute }; settle(600)
        compose.onAllNodesWithText("Change").onFirst().performClick(); settle(500)
        compose.onNodeWithText("Delete this offer").performScrollTo().performClick(); settle(300)
        assertFalse("DELETE vendor/offers/1" in asked)
        compose.onNodeWithText("Delete").performClick(); settle(400)
        assertTrue("DELETE vendor/offers/1" in asked)
    }
    @Test fun turningADriverOffAsks() {
        open("shop")
        compose.runOnIdle { app.opening = OwnDriversRoute }; settle(600)
        compose.onNodeWithContentDescription("Hassaan Awan is turned on").performClick(); settle(300)
        assertFalse("PUT vendor/drivers/12/status" in asked)
        compose.onNodeWithText("Turn off").performClick(); settle(300)
        assertTrue("PUT vendor/drivers/12/status" in asked)
    }
    @Test fun aReceiptNeedsAnAccountAndAFile() {
        open("shop")
        compose.runOnIdle { app.opening = PaymentsRoute }; settle(600)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Send receipt"))
        compose.onNodeWithText("Send receipt").performClick(); settle(200)
        compose.onNodeWithText("Choose the account you paid to.").assertExists()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Easypaisa"))
        compose.onAllNodesWithText("Easypaisa").onFirst().performClick(); settle(200)
        compose.onNodeWithText("Send receipt").performClick(); settle(200)
        compose.onNodeWithText("Add a picture or PDF of your receipt.").assertExists()
        assertFalse("POST vendor/payments" in asked)
    }
    /** Only one receipt can wait at a time. */
    @Test fun noSecondReceiptWhileOneWaits() {
        open("shop") { m, p -> if ("$m $p" == "GET vendor/payments") Demo.partner("shop")(m, p).replaceFirst("\"has_waiting\":false", "\"has_waiting\":true") else null }
        compose.runOnIdle { app.opening = PaymentsRoute }; settle(600)
        compose.onNodeWithText("Your receipt is waiting for approval.").assertExists()
        compose.onNodeWithText("Send receipt").assertDoesNotExist()
    }
    /** Only one can deliver, so a second one asks before it takes over. */
    @Test fun switchingWhoDeliversAsks() {
        open("shop")
        compose.runOnIdle { app.opening = ShopDeliveryRoute }; settle(600)
        compose.onNodeWithContentDescription("My own drivers").performScrollTo().performClick(); settle(300)
        assertFalse("PUT vendor/shop/delivery" in asked)
        compose.onNodeWithText("Switch").performClick(); settle(400)
        assertTrue("PUT vendor/shop/delivery" in asked)
    }
    @Test fun driver() { open("driver"); save("p10-driver-home"); show("p11-job", OrderRoute("DS-10482")); show("p12-jobs", JobsRoute); show("p13-wallet", WalletRoute) }
    @Test fun joining() { open("shop", signedIn = false); save("p20-login"); compose.onNodeWithText("Join as a shop or driver").performClick(); save("p21-apply") }

    @Test fun aShopApprovesAnOrder() {
        open("shop")
        compose.onNodeWithText("Approve").performScrollTo().performClick()
        settle(300)
        assertTrue("PUT vendor/orders/DS-10490/status" in asked)
        assertTrue("home is asked again", asked.count { it == "GET vendor" } >= 2)
    }
    /** Closing an order records the cash, so it is never one tap away. */
    @Test fun deliveringAsksAboutTheCash() {
        open("driver")
        compose.runOnIdle { app.opening = JobRoute("DS-10482") }; settle(600)
        compose.onNodeWithText("Confirm order delivered").performClick(); settle(300)
        assertFalse(asked.any { it.endsWith("/delivered") })
        compose.onNodeWithText("Yes, delivered").performClick(); settle(300)
        assertTrue("PUT driver/jobs/DS-10482/delivered" in asked)
    }
    @Test fun anApplicantWaits() {
        open("driver") { m, p -> if ("$m $p" == "GET auth/me") Demo.partner("driver")(m, p).replace("\"is_approved\":true", "\"is_approved\":false") else null }
        assertEquals(Phase.Waiting, app.phase)
        assertFalse("GET driver" in asked)
        save("p22-waiting")
    }
    @Test fun aCustomerIsTurnedAway() {
        open("shop") { m, p -> if ("$m $p" == "GET auth/me") Demo.answer(m, p) else null }
        assertEquals(Phase.Welcome, app.phase)
        assertNull(app.user)
    }
}

/** With Robolectric's own screen size: on the size above even a plain text field in a dialog never settles. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PartnerFormTest : PartnerRun() {
    /** The server may have counted it, so the list is loaded again and nothing is sent twice. */
    @Test fun aLostConnectionNeverCollectsCashTwice() {
        open("shop") { m, p -> if ("$m $p" == "POST vendor/drivers/12/cash") throw ApiException(0, "No connection") else null }
        compose.runOnIdle { app.opening = OwnDriversRoute }; settle(600)
        val before = asked.count { it == "GET vendor/drivers" }
        compose.onNodeWithText("Collect cash").performScrollTo().performClick(); settle(300)
        compose.onNodeWithText("Yes, I have Rs. 3,150").performClick(); settle(500)
        assertEquals(1, asked.count { it == "POST vendor/drivers/12/cash" })
        assertEquals(before + 1, asked.count { it == "GET vendor/drivers" })
        compose.onNodeWithText(CHECK_FIRST).assertExists()
        compose.onNodeWithText("Yes, I have Rs. 3,150").assertDoesNotExist()
    }
    @Test fun aRejectionNeedsAReason() {
        open("shop")
        compose.onNodeWithText("Reject").performScrollTo().performClick(); settle(300)
        compose.onNodeWithText("Reject order").performClick(); settle(300)
        compose.onNodeWithText("Write a reason.").assertExists()
        assertFalse(asked.any { it.endsWith("/reject") })
    }
}

abstract class PartnerRun {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    protected val asked = mutableListOf<String>()
    protected lateinit var app: AppState

    protected fun open(side: String, signedIn: Boolean = true, answer: (String, String) -> String? = { _, _ -> null }) {
        val demo = Demo.partner(side)
        app = AppState(compose.activity.application, Api().apply { this.demo = { m, p -> asked += "$m $p"; answer(m, p) ?: demo(m, p) }; if (signedIn) token = "demo" }, isPartner = true)
        compose.setContent { CompositionLocalProvider(LocalInspectionMode provides true) { Root(app) } }
        repeat(40) { if (app.phase == Phase.Splash) settle(100) }
        settle(600)
    }
    protected fun settle(millis: Long) { ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS); compose.mainClock.advanceTimeBy(millis); compose.waitForIdle() }
}
