package com.crqch.gitgut.ui.home

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.crqch.gitgut.BuildConfig
import com.crqch.gitgut.config.ThemePreset
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.data.DemoData
import com.crqch.gitgut.ui.components.FontLicensesDialog
import com.crqch.gitgut.ui.config.WidgetConfigActivity
import com.crqch.gitgut.ui.theme.GitgutTheme
import com.crqch.gitgut.ui.widgetpreview.PreviewBackdrop
import com.crqch.gitgut.ui.widgetpreview.PreviewSizes
import com.crqch.gitgut.ui.widgetpreview.WidgetPreviewFrame
import com.crqch.gitgut.widget.ContributionGraphWidgetReceiver
import com.crqch.gitgut.widget.NumberWidgetReceiver
import com.crqch.gitgut.widget.WidgetDataLoader
import com.crqch.gitgut.widget.WidgetRefreshScheduler
import java.time.LocalDate
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GitgutTheme {
                HomeScreen()
            }
        }
    }
}

private data class ConfiguredWidget(
    val id: Int,
    val type: WidgetType,
    val title: String,
    val userCount: Int,
)

private fun loadConfiguredWidgets(context: Context): List<ConfiguredWidget> {
    val store = WidgetConfigStore(context)
    val live = runCatching { WidgetRefreshScheduler.liveWidgetIds(context) }.getOrDefault(emptyList()).toSet()
    return store.allWidgetIds().mapNotNull { id ->
        if (live.isNotEmpty() && id !in live) return@mapNotNull null
        val config = store.get(id) ?: return@mapNotNull null
        ConfiguredWidget(id = id, type = config.type, title = config.title(), userCount = config.users.size)
    }
}

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val today = remember { LocalDate.now() }
    var demoType by remember { mutableStateOf(WidgetType.GRAPH) }
    var demoDark by remember { mutableStateOf(true) }
    var licensesOpen by remember { mutableStateOf(false) }
    var configuredWidgets by remember { mutableStateOf(loadConfiguredWidgets(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                configuredWidgets = loadConfiguredWidgets(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val demoConfig = remember(demoType, demoDark) {
        WidgetConfig(
            type = demoType,
            users = listOf(DemoData.PRIMARY_USER),
            theme = if (demoDark) ThemePreset.GITHUB_DARK else ThemePreset.GITHUB_LIGHT,
            font = WidgetFont.PLUS_JAKARTA_SANS,
            showCaption = true,
            cornerRadiusDp = 22,
            paddingDp = 12,
        )
    }
    val demoData = remember(demoConfig, today) {
        val calendars = DemoData.demoCalendars(today, demoConfig.users)
        WidgetDataLoader.buildRenderData(
            context = context,
            appWidgetId = null,
            config = demoConfig,
            configured = true,
            calendars = calendars,
            today = today,
            usedDemoData = true,
            loadAvatar = true,
        )
    }
    val demoSize = if (demoType == WidgetType.GRAPH) PreviewSizes.graph[1] else PreviewSizes.number[2]

    fun pinWidget(type: WidgetType) {
        val receiver = if (type == WidgetType.GRAPH) ContributionGraphWidgetReceiver::class.java else NumberWidgetReceiver::class.java
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, receiver)
        if (manager.isRequestPinAppWidgetSupported) {
            val requested = manager.requestPinAppWidget(component, null, null)
            if (!requested) {
                scope.launch {
                    snackbarHostState.showSnackbar("Open your home screen, long-press, and choose Widgets → Gitgut.")
                }
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Long-press your home screen → Widgets → Gitgut to add a widget.")
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "brand") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandMark(size = 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Gitgut",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.weight(1f))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "No login",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "hero") {
                Column {
                    Text(
                        text = "Your GitHub year, at a glance.",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 42.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "A tightly packed contribution graph and a big, honest number — right on your home screen.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 24.sp,
                    )
                }
            }

            item(key = "demo") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Live demo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Demo data · updates with your choices",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { demoDark = !demoDark }) {
                            Icon(
                                imageVector = if (demoDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (demoDark) "Switch demo to light theme" else "Switch demo to dark theme",
                            )
                        }
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val options = listOf(WidgetType.GRAPH to "Contribution graph", WidgetType.NUMBER to "Number")
                        options.forEachIndexed { index, (type, label) ->
                            SegmentedButton(
                                selected = demoType == type,
                                onClick = { demoType = type },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                                label = { Text(label, maxLines = 1) },
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        WidgetPreviewFrame(
                            data = demoData,
                            widthDp = demoSize.widthDp,
                            heightDp = demoSize.heightDp,
                            modifier = Modifier.fillMaxWidth(),
                            maxWidthDp = 380.dp,
                            maxHeightDp = 210.dp,
                            backdrop = if (demoDark) PreviewBackdrop.default else PreviewBackdrop.light,
                            framePadding = 16.dp,
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.42f),
                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                        ) {
                            Text(
                                text = "DEMO",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            item(key = "actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { pinWidget(WidgetType.GRAPH) },
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("add-graph-widget"),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add contribution graph", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { pinWidget(WidgetType.NUMBER) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("add-number-widget"),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Icon(Icons.Rounded.FormatSize, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add number widget", fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "Android will ask where to place it, then open the customization screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )
                }
            }

            if (configuredWidgets.isNotEmpty()) {
                item(key = "configured") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("On your home screen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        configuredWidgets.forEach { widget ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (widget.type == WidgetType.GRAPH) Icons.Rounded.Widgets else Icons.Rounded.FormatSize,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(widget.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text(
                                            text = (if (widget.type == WidgetType.GRAPH) "Graph" else "Number") +
                                                " · " + widget.userCount + if (widget.userCount == 1) " user" else " users",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            val intent = Intent(context, WidgetConfigActivity::class.java).apply {
                                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget.id)
                                                putExtra(WidgetConfigActivity.EXTRA_EDIT_MODE, true)
                                            }
                                            context.startActivity(intent)
                                        },
                                    ) { Text("Edit") }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "steps") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Set up in seconds", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        StepRow(1, "Add a widget", "Tap a button above, or long-press your home screen → Widgets → Gitgut.")
                        StepRow(2, "Pick GitHub users", "One or several public usernames. The first is primary; add an optional custom title.")
                        StepRow(3, "Make it yours", "Themes, Material You, custom colors, nine bundled fonts, and which elements show.")
                    }
                }
            }

            item(key = "features") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        FeatureRow("Rolling 12-month calendar, not a calendar year")
                        FeatureRow("Multiple users merged into one graph and total")
                        FeatureRow("Offline cache — a widget never blanks on a network error")
                        FeatureRow("Refreshes every 6 hours by default, or tap to refresh")
                        FeatureRow("Independent settings per widget, cleaned up when removed")
                        FeatureRow("Public GitHub data only · no accounts, tokens, ads or analytics")
                    }
                }
            }

            item(key = "footer") {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { licensesOpen = true }) { Text("Font licenses") }
                    Text(
                        text = "Gitgut ${BuildConfig.VERSION_NAME} · Not affiliated with GitHub",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    if (licensesOpen) {
        FontLicensesDialog(onDismiss = { licensesOpen = false })
    }
}

@Composable
private fun BrandMark(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val gap = this.size.width * 0.07f
        val cell = (this.size.width - gap * 2f) / 3f
        val palette = listOf(
            0xFF9BE9A8, 0xFF40C463, 0xFF216E39,
            0xFF39D353, 0xFF26A641, 0xFF006D32,
            0xFF0E4429, 0xFF39D353, 0xFF9BE9A8,
        )
        palette.forEachIndexed { index, argb ->
            val row = index / 3
            val col = index % 3
            drawRoundRect(
                color = Color(argb.toInt()),
                topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                size = Size(cell, cell),
                cornerRadius = CornerRadius(cell * 0.24f, cell * 0.24f),
            )
        }
    }
}

@Composable
private fun StepRow(number: Int, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun FeatureRow(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp).padding(top = 1.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, lineHeight = 20.sp)
    }
}
