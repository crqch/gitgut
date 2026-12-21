package com.crqch.gitgut

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import com.crqch.gitgut.widget.WidgetRefreshScheduler
import java.util.TimeZone

/**
 * Watches runtime configuration changes (dark mode / Material You palette, timezone) while the
 * process is alive and refreshes widgets from cache so dynamic colors follow the system promptly.
 */
class GitgutApp : Application() {

    private var lastUiMode: Int = -1
    private var lastTimeZoneId: String = ""

    private val configReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val timeZoneId = TimeZone.getDefault().id
            val darkChanged = lastUiMode != -1 && uiMode != lastUiMode
            val zoneChanged = lastTimeZoneId.isNotEmpty() && timeZoneId != lastTimeZoneId
            lastUiMode = uiMode
            lastTimeZoneId = timeZoneId
            if (darkChanged || zoneChanged) {
                WidgetRefreshScheduler.enqueueMaintenance(this@GitgutApp, refreshNetwork = false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        lastUiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        lastTimeZoneId = TimeZone.getDefault().id
        ContextCompat.registerReceiver(
            this,
            configReceiver,
            IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }
}
