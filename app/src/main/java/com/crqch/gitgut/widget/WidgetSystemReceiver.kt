package com.crqch.gitgut.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.crqch.gitgut.data.ContributionRepository
import com.crqch.gitgut.config.WidgetConfigStore

/**
 * Receives midnight alarms, date/time/timezone changes, boot and package-replaced broadcasts.
 * Widgets are updated from cache first (so rollover works offline) and then refreshed online.
 */
class WidgetSystemReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_MIDNIGHT,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                MidnightAlarmScheduler.scheduleNext(context)
                WidgetRefreshScheduler.enqueueMaintenance(context, refreshNetwork = true)
            }
        }
    }

    companion object {
        const val ACTION_MIDNIGHT = "com.crqch.gitgut.action.MIDNIGHT"
    }
}

/** Deletes per-widget settings, scheduled work and generated bitmaps when a widget is removed. */
object WidgetCleanup {
    suspend fun cleanup(context: Context, appWidgetId: Int) {
        val store = WidgetConfigStore(context)
        store.delete(appWidgetId)
        WidgetRefreshScheduler.cancelWidget(context, appWidgetId)
        WidgetBitmapStore.deleteForWidget(context, appWidgetId)

        val remainingIds = store.allWidgetIds()
        val keepUsers = remainingIds.flatMap { id -> store.get(id)?.users.orEmpty() }.toSet()
        ContributionRepository().pruneUnusedUsers(context, keepUsers)
        if (remainingIds.isEmpty()) {
            MidnightAlarmScheduler.cancel(context)
        }
    }
}
