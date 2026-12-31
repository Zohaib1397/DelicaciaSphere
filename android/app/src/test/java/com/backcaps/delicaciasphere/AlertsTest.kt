package com.backcaps.delicaciasphere

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.backcaps.delicaciasphere.core.Alerts
import com.backcaps.delicaciasphere.core.Api
import com.backcaps.delicaciasphere.core.Push
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AlertsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val shown get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getString(Notification.EXTRA_TITLE) }

    @Test fun onlyNewUnreadMessagesAreShownOnce() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var list = listOf(item(5, "Old"))
        val api = Api().apply { token = "x"; demo = { _, _ -> """{"data":[${list.joinToString()}]}""" } }
        val alerts = Alerts(app).apply { start() }

        alerts.check(api)
        assertEquals("the first look shows nothing", emptyList<String>(), shown)

        // The whole list, as a server without `after` answers.
        list = listOf(item(7, "On its way"), item(6, "Read on the website", read = true)) + list
        alerts.check(api)
        alerts.check(api)
        assertEquals(listOf("On its way"), shown)
        assertEquals("orders", shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single().channelId)
    }

    @Test fun aPushIsNotShownTwice() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var list = listOf(item(5, "Old"))
        val api = Api().apply { token = "x"; demo = { _, _ -> """{"data":[${list.joinToString()}]}""" } }
        val alerts = Alerts(app).apply { start() }
        alerts.check(api)

        list = listOf(item(6, "Accepted")) + list
        alerts.check(api)
        alerts.showPush(100, "Accepted", "Text", emptyMap())
        assertEquals("our server was first", listOf("Accepted"), shown)

        alerts.showPush(101, "On its way", "Text", mapOf("order_number" to "A1"))
        list = listOf(item(7, "On its way")) + list
        alerts.check(api)
        assertEquals("the push was first", listOf("Accepted", "On its way"), shown.sortedBy { it })
    }

    @Test fun thePhoneIsRememberedAndForgottenOnTheServer() = runBlocking {
        val calls = mutableListOf<String>()
        val api = Api().apply { token = "x"; demo = { method, path -> calls += "$method $path"; "{}" } }
        val push = Push(app)
        push.send(api, "address-of-this-phone")
        api.token = null
        push.forget(api)
        push.forget(api)
        push.send(api, "address-of-this-phone")
        assertEquals(listOf("POST push/devices", "DELETE push/devices"), calls)
    }

    private fun item(id: Int, title: String, read: Boolean = false) = """{"id":$id,"title":"$title","body":"Text","is_read":$read,"created_at":"2026-12-30T12:00:00Z"}"""
}
