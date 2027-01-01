package com.backcaps.delicaciasphere.partner

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.backcaps.delicaciasphere.MainActivity
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*
import kotlinx.coroutines.*

/**
 * Sends the driver's place while an order is on its way, also when the phone shows another app or is locked.
 * Android shows a notification as long as it runs. It starts only from the open job and ends by itself.
 */
class LocationService : Service() {
    private val scope = MainScope()
    private var work: kotlinx.coroutines.Job? = null
    private var last: Location? = null
    private val listener = LocationListener { new ->
        // The network's place is rough, so it counts only when GPS has said nothing for a while.
        val old = last
        if (new.provider == LocationManager.GPS_PROVIDER || old?.provider != LocationManager.GPS_PROVIDER || new.elapsedRealtimeNanos - old.elapsedRealtimeNanos > 20_000_000_000) last = new
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val number = intent?.getStringExtra(NUMBER)
        val token = Store(this).secret("token")
        if (number == null || token == null || !begin(number)) { stopSelf(); return START_NOT_STICKY }
        current = number
        val api = Api().apply { this.token = token }
        work?.cancel()
        work = scope.launch {
            while (true) {
                last?.let { p ->
                    try { api.call("POST", "driver/jobs/$number/location", mapOf("latitude" to p.latitude, "longitude" to p.longitude)) }
                    catch (e: ApiException) { if (isOver(e.status)) { stopSelf(); return@launch } }
                }
                delay(if (last == null) 2_000 else 10_000)
            }
        }
        return START_NOT_STICKY
    }

    private fun begin(number: String): Boolean {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "Sharing your place", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(Alerts.ORDER, number), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notice = NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_alert).setContentTitle("Order $number is on its way").setContentText("The customer can see where you are.").setContentIntent(open).setOngoing(true).build()
        return try {
            ServiceCompat.startForeground(this, ID, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            val manager = getSystemService(LocationManager::class.java)
            manager.removeUpdates(listener)
            val asked = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { manager.allProviders.contains(it) }.count { runCatching { manager.requestLocationUpdates(it, 5_000, 0f, listener, Looper.getMainLooper()) }.isSuccess }
            asked > 0
        } catch (e: RuntimeException) { false } // Android refuses it when the app is not open.
    }

    override fun onDestroy() {
        getSystemService(LocationManager::class.java).removeUpdates(listener)
        scope.cancel()
        current = null
        super.onDestroy()
    }

    companion object {
        private const val NUMBER = "number"
        private const val CHANNEL = "location"
        private const val ID = 7_001
        /** The order being shared. Looking at an older job must not stop it. */
        private var current: String? = null

        /** The order is no longer this driver's or on its way, or the driver signed out. Anything else may pass. */
        fun isOver(status: Int) = status in listOf(401, 403, 404, 422)
        fun isAllowed(context: Context) = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        /** Android ends the app if this service starts and cannot show its notification, so what it needs is checked before. */
        fun start(context: Context, number: String) { if (isAllowed(context) && Store(context).secret("token") != null) runCatching { ContextCompat.startForegroundService(context, Intent(context, LocationService::class.java).putExtra(NUMBER, number)) } }
        fun stop(context: Context, number: String) { if (current == number) context.stopService(Intent(context, LocationService::class.java)) }
    }
}
