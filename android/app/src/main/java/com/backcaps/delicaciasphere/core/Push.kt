package com.backcaps.delicaciasphere.core

import android.content.Context
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlin.coroutines.resume
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine

/** Tells our server where to send this phone's pushes. Firebase is used for nothing else. */
class Push(private val context: Context) {
    private val store = Store(context)

    /** After signing in, and again on every start, so the server knows the phone is still in use. */
    suspend fun register(api: Api) {
        // Without google-services.json, or without Google Play, there is no push.
        if (FirebaseApp.getApps(context).isEmpty()) return
        val address = suspendCancellableCoroutine { wait -> FirebaseMessaging.getInstance().token.addOnCompleteListener { wait.resume(if (it.isSuccessful) it.result else null) } }
        if (address != null) send(api, address)
    }

    suspend fun send(api: Api, address: String) {
        val signedInAs = api.token ?: return
        try { api.call("POST", "push/devices", mapOf("token" to address, "platform" to "android", "label" to "${Build.MANUFACTURER} ${Build.MODEL}".take(100))) } catch (_: ApiException) { return }
        store[ADDRESS] = address
        // Signed out while this was on its way.
        if (api.token != signedInAs) forget(api)
    }

    /** After signing out. The server needs no login for this, only the address. */
    suspend fun forget(api: Api) {
        val address = store[ADDRESS] ?: return
        try { api.call("DELETE", "push/devices", mapOf("token" to address)); store[ADDRESS] = null } catch (_: ApiException) {}
    }

    private companion object { const val ADDRESS = "push_address" }
}

class PushService : FirebaseMessagingService() {
    /** Firebase gave the phone a new address. It runs without the app's screens, so it uses the saved login. */
    override fun onNewToken(token: String) {
        val api = Api().apply { this.token = Store(applicationContext).secret("token") }
        runBlocking { Push(applicationContext).send(api, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: return
        Alerts(applicationContext).showPush(message.messageId.hashCode(), title, message.notification?.body ?: message.data["body"], message.data)
    }
}
