package com.backcaps.delicaciasphere.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.backcaps.delicaciasphere.MainActivity
import com.backcaps.delicaciasphere.R
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The phone's notifications. They come as pushes through Firebase (Push.kt). Until the first push arrives the
 * phone also asks our own server: on a live event while the app is open, and about every 15 minutes in the
 * background. So nobody misses news where Firebase does not work.
 */
class Alerts(private val context: Context) {
    private val store = Store(context)

    fun start() {
        val channel = NotificationChannel(CHANNEL, "Orders", NotificationManager.IMPORTANCE_HIGH).apply { description = "News about your orders and chats" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Shows what arrived since last time. The first time only remembers where the list stands. */
    suspend fun check(api: Api) = once.withLock {
        if (api.token == null) return@withLock
        val seen = store[LAST]?.toIntOrNull()
        val list = try { api.get<ListAnswer<AppNotification>>("notifications", if (seen != null) mapOf("after" to "$seen") else emptyMap()).data } catch (_: ApiException) { return@withLock }
        store[LAST] = "${maxOf(list.maxOfOrNull { it.id } ?: 0, seen ?: 0)}"
        // A server without `after` answers with the whole list, so older ones are dropped here too.
        if (seen != null && !pushArrives()) list.filter { it.id > seen && !it.isRead }.sortedBy { it.id }.forEach {
            fromServer += it.title to it.body
            show(it.id, it.title, it.body, mapOf(ORDER to it.orderNumber))
        }
    }

    /** A push that came while the app is open. Android shows the others itself. */
    fun showPush(id: Int, title: String, body: String?, data: Map<String, String>) {
        pushArrived()
        if (!fromServer.remove(title to body)) show(id, title, body, data)
    }

    /** From now on the pushes are enough. */
    fun pushArrived() { store[PUSH_ARRIVED] = "1" }

    private fun pushArrives(): Boolean {
        if (store[PUSH_ARRIVED] == null && context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.tag?.startsWith("FCM-") == true }) pushArrived()
        return store[PUSH_ARRIVED] != null
    }

    private fun show(id: Int, title: String, body: String?, data: Map<String, String?>) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        data.forEach { (key, value) -> open.putExtra(key, value) }
        val tap = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        NotificationManagerCompat.from(context).notify(id, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_alert).setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body)).setContentIntent(tap).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setDefaults(NotificationCompat.DEFAULT_ALL).build())
    }

    fun watchInBackground() {
        val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES).setConstraints(online).build())
    }

    /** After signing out the next person starts fresh. */
    fun forget() {
        store[LAST] = null
        store[PUSH_ARRIVED] = null
        fromServer.clear()
        NotificationManagerCompat.from(context).cancelAll()
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    companion object {
        /** The channel id the API names in `push.android_channel`. */
        const val CHANNEL = "orders"
        const val ORDER = "order_number"
        const val CHAT = "conversation_id"
        private const val PUSH_ARRIVED = "push_arrived"
        /** Shown from our server already, so the push with the same words is not shown again. */
        private val fromServer: MutableSet<Pair<String, String?>> = java.util.concurrent.ConcurrentHashMap.newKeySet()
        private const val LAST = "last_alert"
        private const val WORK = "alerts"
        /** The app and the background work never show the same message twice. */
        private val once = Mutex()
    }
}

/** Runs without the app's screens, so it signs in with the saved token itself. */
class AlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val api = Api().apply { token = Store(applicationContext).secret("token") }
        Alerts(applicationContext).check(api)
        return Result.success()
    }
}
