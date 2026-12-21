package com.crqch.gitgut.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.crqch.gitgut.ui.config.WidgetConfigActivity

/**
 * Receives the success callback from [AppWidgetManager.requestPinAppWidget]. The launcher does not
 * launch the widget's configure activity for pin requests, so we open it ourselves with the newly
 * assigned appWidgetId.
 */
class WidgetPinReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_PINNED) return
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val launch = Intent(context, WidgetConfigActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(WidgetConfigActivity.EXTRA_EDIT_MODE, true)
        }
        context.startActivity(launch)
    }

    companion object {
        const val ACTION_PINNED = "com.crqch.gitgut.action.WIDGET_PINNED"

        fun pendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, WidgetPinReceiver::class.java).setAction(ACTION_PINNED)
            return PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
