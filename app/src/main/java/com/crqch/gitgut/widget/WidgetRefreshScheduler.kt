package com.crqch.gitgut.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetType
import java.util.concurrent.TimeUnit

/** Schedules periodic, on-tap, and maintenance work for each widget independently. */
object WidgetRefreshScheduler {
    const val KEY_APP_WIDGET_ID = "appWidgetId"
    const val KEY_REFRESH_NETWORK = "refreshNetwork"
    const val ALL_WIDGETS = -1

    private fun periodicName(id: Int) = "refresh-widget-$id"
    private fun immediateName(id: Int) = if (id == ALL_WIDGETS) "refresh-now-all" else "refresh-now-$id"
    private const val MAINTENANCE_NAME = "widget-maintenance"

    fun schedulePeriodic(context: Context, appWidgetId: Int, intervalHours: Int) {
        val hours = intervalHours.coerceAtLeast(1).toLong()
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(hours, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(KEY_APP_WIDGET_ID to appWidgetId))
            .setInitialDelay(hours, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            periodicName(appWidgetId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun enqueueImmediate(context: Context, appWidgetId: Int) {
        val request = OneTimeWorkRequestBuilder<RefreshWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(KEY_APP_WIDGET_ID to appWidgetId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            immediateName(appWidgetId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun enqueueRefreshAll(context: Context) {
        enqueueImmediate(context, ALL_WIDGETS)
    }

    /** Update widgets from cache right away (midnight/boot/config change), then refresh online. */
    fun enqueueMaintenance(context: Context, refreshNetwork: Boolean = true) {
        val data = Data.Builder().putBoolean(KEY_REFRESH_NETWORK, refreshNetwork).build()
        val request = OneTimeWorkRequestBuilder<MaintenanceWorker>()
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            MAINTENANCE_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelWidget(context: Context, appWidgetId: Int) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(periodicName(appWidgetId))
        workManager.cancelUniqueWork(immediateName(appWidgetId))
    }

    fun ensureScheduledForAll(context: Context) {
        val store = WidgetConfigStore(context)
        val ids = store.allWidgetIds()
        for (id in ids) {
            val config = store.get(id) ?: continue
            schedulePeriodic(context, id, config.refreshIntervalHours)
        }
        if (ids.isEmpty()) {
            MidnightAlarmScheduler.cancel(context)
        } else {
            MidnightAlarmScheduler.scheduleNext(context)
        }
    }

    /** Live widget ids for both providers, used for cleanup and global refreshes. */
    fun liveWidgetIds(context: Context): List<Int> {
        val manager = AppWidgetManager.getInstance(context)
        val graph = manager.getAppWidgetIds(
            ComponentName(context, ContributionGraphWidgetReceiver::class.java),
        ).toList()
        val number = manager.getAppWidgetIds(
            ComponentName(context, NumberWidgetReceiver::class.java),
        ).toList()
        return (graph + number).distinct()
    }

    suspend fun updateWidget(context: Context, appWidgetId: Int, type: WidgetType) {
        try {
            val glanceId = androidx.glance.appwidget.GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            when (type) {
                WidgetType.GRAPH -> ContributionGraphWidget().update(context, glanceId)
                WidgetType.NUMBER -> NumberWidget().update(context, glanceId)
            }
        } catch (_: Exception) {
            // Widget may have been removed between lookup and update.
        }
    }

    suspend fun updateAllWidgets(context: Context) {
        try {
            ContributionGraphWidget().updateAll(context)
        } catch (_: Exception) {
        }
        try {
            NumberWidget().updateAll(context)
        } catch (_: Exception) {
        }
    }
}
