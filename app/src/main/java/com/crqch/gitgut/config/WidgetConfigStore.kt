package com.crqch.gitgut.config

import android.annotation.SuppressLint
import android.content.Context

/**
 * Per-widget settings keyed by `appWidgetId` in SharedPreferences. Reads are synchronous so the
 * widget composition can reload config instantly; writes commit before the widget is updated.
 */
class WidgetConfigStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(appWidgetId: Int): WidgetConfig? {
        val raw = prefs.getString(key(appWidgetId), null) ?: return null
        return WidgetConfigCodec.decode(raw)
    }

    @SuppressLint("ApplySharedPref")
    fun save(appWidgetId: Int, config: WidgetConfig): WidgetConfig {
        val clean = WidgetConfigCodec.sanitize(config)
        prefs.edit().putString(key(appWidgetId), WidgetConfigCodec.encode(clean)).commit()
        return clean
    }

    @SuppressLint("ApplySharedPref")
    fun delete(appWidgetId: Int) {
        prefs.edit().remove(key(appWidgetId)).commit()
    }

    fun allWidgetIds(): List<Int> =
        prefs.all.keys.mapNotNull { key ->
            if (key.startsWith(PREFIX)) key.removePrefix(PREFIX).toIntOrNull() else null
        }.sorted()

    fun exists(appWidgetId: Int): Boolean = prefs.contains(key(appWidgetId))

    private fun key(appWidgetId: Int) = "$PREFIX$appWidgetId"

    companion object {
        const val PREFS_NAME = "gitgut_widget_configs"
        private const val PREFIX = "widget_"
    }
}
