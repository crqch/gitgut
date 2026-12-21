package com.crqch.gitgut.ui.config

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.ui.theme.GitgutTheme
import com.crqch.gitgut.widget.ContributionGraphWidgetReceiver
import com.crqch.gitgut.widget.NumberWidgetReceiver

class WidgetConfigActivity : ComponentActivity() {

    private val appWidgetId: Int by lazy {
        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    }
    private val editMode: Boolean by lazy {
        intent.getBooleanExtra(EXTRA_EDIT_MODE, false)
    }
    private val widgetType: WidgetType by lazy {
        val existing = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetConfigStore(applicationContext).get(appWidgetId)
        } else {
            null
        }
        val providerClass = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            AppWidgetManager.getInstance(applicationContext).getAppWidgetInfo(appWidgetId)?.provider?.className
        } else {
            null
        }
        when {
            intent.hasExtra(EXTRA_WIDGET_TYPE) ->
                runCatching { WidgetType.valueOf(intent.getStringExtra(EXTRA_WIDGET_TYPE).orEmpty()) }.getOrDefault(WidgetType.GRAPH)
            existing != null -> existing.type
            providerClass == NumberWidgetReceiver::class.java.name -> WidgetType.NUMBER
            providerClass == ContributionGraphWidgetReceiver::class.java.name -> WidgetType.GRAPH
            else -> WidgetType.GRAPH
        }
    }
    private val viewModel: WidgetConfigViewModel by viewModels {
        WidgetConfigViewModel.Factory(application, appWidgetId, widgetType)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (!editMode && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
        }
        setContent {
            GitgutTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(state.saved) {
                    if (state.saved) {
                        setResult(
                            RESULT_OK,
                            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                        )
                        finish()
                    }
                }
                WidgetConfigScreen(
                    viewModel = viewModel,
                    onCancel = {
                        if (!editMode && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            setResult(RESULT_CANCELED)
                        }
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_TYPE = "com.crqch.gitgut.extra.WIDGET_TYPE"
        const val EXTRA_EDIT_MODE = "com.crqch.gitgut.extra.EDIT_MODE"
    }
}
