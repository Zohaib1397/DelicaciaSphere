package com.backcaps.delicaciasphere

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.backcaps.delicaciasphere.core.Alerts
import com.backcaps.delicaciasphere.core.AppState
import com.backcaps.delicaciasphere.core.Phase
import com.backcaps.delicaciasphere.ui.ChatRoute
import com.backcaps.delicaciasphere.ui.OrderRoute
import com.backcaps.delicaciasphere.ui.Root
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

class DelicaciaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Alerts(this).start()
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = cacheDir
            osmdroidTileCache = cacheDir.resolve("tiles")
        }
    }
}

class MainActivity : ComponentActivity() {
    private val app: AppState by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Root(app) }
        if (savedInstanceState == null) openTapped(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openTapped(intent)
    }

    /** From a tapped notification. A push that Android showed itself brings the same words with it. */
    private fun openTapped(intent: Intent) {
        if (intent.hasExtra("google.message_id")) Alerts(this).pushArrived()
        val chat = intent.getStringExtra(Alerts.CHAT)?.toIntOrNull()
        val order = intent.getStringExtra(Alerts.ORDER)
        if (chat != null) app.opening = ChatRoute(chat, intent.getStringExtra("title")?.removePrefix("Message from ") ?: "Chat")
        else if (order != null) app.opening = OrderRoute(order)
    }

    override fun onRestart() {
        super.onRestart()
        if (app.phase == Phase.Main) lifecycleScope.launch { app.refreshBucket(); app.refreshUnread(); app.checkAlerts() }
    }
}
