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
 * Alerts from our own server, without Firebase (ADR 0031). While the app is open, a live event says there is
 * something new. In the background the phone asks about every 15 minutes, the shortest time Android allows.
 * Either way it asks for the messages after the last one it showed.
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
        if (seen != null) list.filter { it.id > seen && !it.isRead }.sortedBy { it.id }.forEach(::show)
    }

    private fun show(item: AppNotification) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(ORDER, item.orderNumber)
        val tap = PendingIntent.getActivity(context, item.id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        NotificationManagerCompat.from(context).notify(item.id, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_alert).setContentTitle(item.title).setContentText(item.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.body)).setContentIntent(tap).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setDefaults(NotificationCompat.DEFAULT_ALL).build())
    }

    fun watchInBackground() {
        val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES).setConstraints(online).build())
    }

    /** After signing out the next person starts fresh. */
    fun forget() {
        store[LAST] = null
        NotificationManagerCompat.from(context).cancelAll()
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    companion object {
        /** The channel id the API names in `push.android_channel`. */
        const val CHANNEL = "orders"
        const val ORDER = "order_number"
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
