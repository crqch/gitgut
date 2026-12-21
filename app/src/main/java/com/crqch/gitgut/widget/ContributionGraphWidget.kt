package com.crqch.gitgut.widget

import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.crqch.gitgut.config.WidgetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Widget 1: the 7 × 53 contribution graph with a compact adaptive header. */
class ContributionGraphWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initial = withContext(Dispatchers.IO) {
            WidgetDataLoader.load(context, appWidgetId, WidgetType.GRAPH)
        }
        provideContent {
            val tick by WidgetEvents.tick.collectAsState()
            var data by remember { mutableStateOf(initial) }
            LaunchedEffect(tick) {
                data = withContext(Dispatchers.IO) {
                    WidgetDataLoader.load(context, appWidgetId, WidgetType.GRAPH)
                }
            }
            GraphWidgetContent(
                data = data,
                appWidgetId = appWidgetId,
                onClick = { WidgetRefreshScheduler.enqueueImmediate(context, appWidgetId) },
            )
        }
    }

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        WidgetCleanup.cleanup(context, appWidgetId)
    }
}

class ContributionGraphWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContributionGraphWidget()
}
