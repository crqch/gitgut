package com.crqch.gitgut.ui.config

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crqch.gitgut.config.ColorSet
import com.crqch.gitgut.config.ThemePreset
import com.crqch.gitgut.config.ThemePresets
import com.crqch.gitgut.config.ThemeResolver
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigDefaults
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.WidgetFonts
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.config.parseHexColor
import com.crqch.gitgut.data.ContributionMath
import com.crqch.gitgut.ui.components.ColorPickerDialog
import com.crqch.gitgut.ui.components.FontLicensesDialog
import com.crqch.gitgut.ui.widgetpreview.WidgetPreviewFrame
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WidgetConfigScreen(
    viewModel: WidgetConfigViewModel,
    onCancel: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var colorPickerField by remember { mutableStateOf<CustomColorField?>(null) }
    var licensesOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val darkSystem = isSystemInDarkTheme()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                title = {
                    Column {
                        Text(
                            text = if (state.widgetType == WidgetType.GRAPH) "Contribution graph" else "Number widget",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (state.widgetType == WidgetType.GRAPH) "4×1 – 4×5 · resizable" else "1×1 – 2×2 · resizable",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 3.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("Cancel") }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = viewModel::save,
                        enabled = state.canSave,
                        modifier = Modifier.weight(1.7f).height(52.dp).testTag("save-widget"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.configured) "Save changes" else "Add widget", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PreviewHeader(
                state = state,
                onSelectSize = viewModel::selectPreviewSize,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            LazyColumn(
                modifier = Modifier.fillMaxSize().weight(1f).testTag("config-list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "data") {
                    DataSection(
                        state = state,
                        onUserInput = viewModel::setUserInput,
                        onAddUser = viewModel::addUser,
                        onRemoveUser = viewModel::removeUser,
                        onMakePrimary = viewModel::makePrimary,
                        onRefreshInterval = viewModel::setRefreshInterval,
                    )
                }
                item(key = "appearance") {
                    AppearanceSection(
                        state = state,
                        darkSystem = darkSystem,
                        onSelectTheme = viewModel::selectTheme,
                        onPickColor = { colorPickerField = it },
                        onUpdateConfig = viewModel::updateConfig,
                    )
                }
                item(key = "font") {
                    FontSection(
                        selected = state.config.font,
                        onSelectFont = viewModel::selectFont,
                        onShowLicenses = { licensesOpen = true },
                    )
                }
                item(key = "elements") {
                    ElementsSection(
                        state = state,
                        onUpdateConfig = viewModel::updateConfig,
                        onCustomLabel = viewModel::updateCustomLabel,
                    )
                }
                item(key = "layout") {
                    LayoutSection(
                        config = state.config,
                        onUpdateConfig = viewModel::updateConfig,
                    )
                }
                item(key = "about") {
                    Text(
                        text = "Tap the widget any time to refresh. Auto-refresh runs in the background via WorkManager. " +
                            "Public GitHub data only — no account, token, ads or analytics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }

    colorPickerField?.let { field ->
        ColorPickerDialog(
            title = field.label,
            initialHex = viewModel.currentHexFor(field),
            palette = viewModel.resolvedCustomBasePalette(),
            onDismiss = { colorPickerField = null },
            onSelect = { hex ->
                viewModel.updateCustomColor(field, hex)
                colorPickerField = null
            },
        )
    }
    if (licensesOpen) {
        FontLicensesDialog(
            onDismiss = { licensesOpen = false },
            initialFont = state.config.font,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewHeader(
    state: ConfigUiState,
    onSelectSize: (Int) -> Unit,
) {
    val sizes = state.previewSizes
    val index = state.previewSizeIndex.coerceIn(sizes.indices)
    val size = sizes[index]
    val data = state.previewData
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (data != null) {
            WidgetPreviewFrame(
                data = data,
                widthDp = size.widthDp,
                heightDp = size.heightDp,
                modifier = Modifier.fillMaxWidth(),
                maxWidthDp = 380.dp,
                maxHeightDp = 200.dp,
            )
        } else {
            Box(modifier = Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                sizes.forEachIndexed { i, item ->
                    FilterChip(
                        selected = i == index,
                        onClick = { onSelectSize(i) },
                        label = { Text(item.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
            if (state.previewLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
                Text("Updating", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataSection(
    state: ConfigUiState,
    onUserInput: (String) -> Unit,
    onAddUser: () -> Unit,
    onRemoveUser: (String) -> Unit,
    onMakePrimary: (String) -> Unit,
    onRefreshInterval: (Int) -> Unit,
) {
    SectionCard(
        title = "GitHub users",
        icon = Icons.Rounded.People,
        subtitle = "Public contributions only. Tap a user to make it primary.",
    ) {
        if (state.config.users.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.config.users.forEachIndexed { index, username ->
                    val primary = index == 0
                    Surface(
                        shape = CircleShape,
                        color = if (primary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(
                            width = if (primary) 1.5.dp else 1.dp,
                            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.clip(CircleShape).clickable(enabled = !primary) { onMakePrimary(username) },
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (primary) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = "Primary user",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Column {
                                Text(
                                    text = username,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium,
                                )
                                if (primary) {
                                    Text(
                                        text = "Primary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRemoveUser(username) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove $username",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        val issueMessages = state.config.users.mapNotNull { username ->
            state.issues[ContributionMath.normalizeUsername(username)]?.let { username to it.message }
        }
        if (issueMessages.isNotEmpty()) {
            issueMessages.forEach { (username, message) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp).padding(top = 1.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "@$username · $message",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            OutlinedTextField(
                value = state.userInput,
                onValueChange = onUserInput,
                modifier = Modifier.weight(1f).testTag("username-input"),
                label = { Text("Add GitHub username") },
                placeholder = { Text("octocat") },
                singleLine = true,
                isError = state.userInputError != null,
                supportingText = state.userInputError?.let { error -> { Text(error) } },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAddUser() }),
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAddUser,
                enabled = state.userInput.isNotBlank(),
                modifier = Modifier.height(56.dp).testTag("add-user"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Auto-refresh", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WidgetConfigDefaults.refreshIntervals.forEach { hours ->
                FilterChip(
                    selected = state.config.refreshIntervalHours == hours,
                    onClick = { onRefreshInterval(hours) },
                    label = { Text("${hours}h") },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Default every 6 hours. Tapping a widget always refreshes it immediately.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppearanceSection(
    state: ConfigUiState,
    darkSystem: Boolean,
    onSelectTheme: (ThemePreset) -> Unit,
    onPickColor: (CustomColorField) -> Unit,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
) {
    val context = LocalContext.current
    val config = state.config
    SectionCard(
        title = "Colors & theme",
        icon = Icons.Rounded.Palette,
        subtitle = "Presets, Material You, or your own palette.",
    ) {
        val presets = ThemePreset.entries
        val materialYouAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        for (pair in presets.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { preset ->
                    val selected = config.theme == preset
                    val enabled = preset != ThemePreset.MATERIAL_YOU || materialYouAvailable
                    val colors = when (preset) {
                        ThemePreset.CUSTOM -> config.customColors
                            ?: ThemePresets.GitHubLight
                        ThemePreset.MATERIAL_YOU -> ThemeResolver.materialYouColors(context, darkSystem)
                        else -> ThemePresets.forPreset(preset)
                    }
                    ThemeTile(
                        preset = preset,
                        colors = colors,
                        selected = selected,
                        enabled = enabled,
                        onClick = { onSelectTheme(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }

        if (config.theme == ThemePreset.CUSTOM) {
            Spacer(Modifier.height(4.dp))
            Text("Custom colors", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            val baseColors = config.customColors ?: ThemeResolver.resolve(context, config).colors
            val fields = CustomColorField.entries
            for (pair in fields.chunked(2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pair.forEach { field ->
                        val hex = field.get(baseColors)
                        ColorTile(
                            label = field.label,
                            hex = hex,
                            onClick = { onPickColor(field) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Spacer(Modifier.height(10.dp))

        ToggleRow(
            title = "AMOLED black",
            subtitle = "Use pure #000000 behind the widget",
            checked = config.amoledBlack,
            enabled = !config.transparentBackground,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(amoledBlack = checked) } },
        )
        ToggleRow(
            title = "Transparent background",
            subtitle = "Let the wallpaper show through",
            checked = config.transparentBackground,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(transparentBackground = checked) } },
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Background opacity", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                text = if (config.transparentBackground) "0%" else "${(config.backgroundOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = if (config.transparentBackground) 0f else config.backgroundOpacity,
            onValueChange = { value -> onUpdateConfig { it.copy(backgroundOpacity = value) } },
            valueRange = 0f..1f,
            enabled = !config.transparentBackground,
            modifier = Modifier.testTag("opacity-slider"),
        )
    }
}

@Composable
private fun ThemeTile(
    preset: ThemePreset,
    colors: ColorSet,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(parseHexColor(colors.background)))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(6.dp))
                listOf(colors.level1, colors.level2, colors.level3, colors.level4).forEach { hex ->
                    Box(
                        modifier = Modifier
                            .padding(end = 3.dp)
                            .size(11.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(parseHexColor(hex))),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(Color(parseHexColor(colors.accent))),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = preset.displayName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (preset == ThemePreset.MATERIAL_YOU && !enabled) "Requires Android 12+" else preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ColorTile(
    label: String,
    hex: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(parseHexColor(hex)))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(9.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    text = hex,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FontSection(
    selected: WidgetFont,
    onSelectFont: (WidgetFont) -> Unit,
    onShowLicenses: () -> Unit,
) {
    SectionCard(
        title = "Font",
        icon = Icons.Rounded.TextFields,
        subtitle = "Bundled offline · SIL Open Font License 1.1",
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(WidgetFont.entries, key = { it.id }) { font ->
                val isSelected = font == selected
                Surface(
                    onClick = { onSelectFont(font) },
                    modifier = Modifier.width(152.dp).height(98.dp).testTag("font-${font.id}"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "2,924",
                            fontFamily = WidgetFonts.composeFamily(font),
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = font.displayName,
                            fontFamily = WidgetFonts.composeFamily(font),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onShowLicenses)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Font licenses & notices",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ElementsSection(
    state: ConfigUiState,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onCustomLabel: (String) -> Unit,
) {
    val config = state.config
    SectionCard(
        title = "Elements",
        icon = Icons.Rounded.Tune,
        subtitle = if (state.widgetType == WidgetType.GRAPH) "Header, avatar and graph details." else "What appears around the big number.",
    ) {
        if (state.widgetType == WidgetType.GRAPH) {
            ToggleRow(
                title = "Avatar",
                subtitle = "Circular avatar of the primary user",
                checked = config.showAvatar,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(showAvatar = checked) } },
            )
            ToggleRow(
                title = "Title",
                subtitle = "e.g. octocat's contributions",
                checked = config.showTitle,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(showTitle = checked) } },
            )
            ToggleRow(
                title = "Total",
                subtitle = "Rolling-year total in the header",
                checked = config.showTotal,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(showTotal = checked) } },
            )
            ToggleRow(
                title = "Month labels",
                subtitle = "Optional month names above the grid (off by default)",
                checked = config.showMonthLabels,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(showMonthLabels = checked) } },
            )
        } else {
            ToggleRow(
                title = "Caption",
                subtitle = "Tiny “contributions” label under the number",
                checked = config.showCaption,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(showCaption = checked) } },
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = config.customLabel,
            onValueChange = onCustomLabel,
            modifier = Modifier.fillMaxWidth().testTag("title-label"),
            label = { Text("Title label (optional)") },
            placeholder = { Text(config.primaryUser().ifEmpty { "GitHub" }) },
            supportingText = {
                Text(
                    if (state.widgetType == WidgetType.GRAPH) {
                        "Shown as “${config.title()}”"
                    } else {
                        "Accessibility title: “${config.title()}” (number widget hides the title visually)"
                    },
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
    }
}

@Composable
private fun LayoutSection(
    config: WidgetConfig,
    onUpdateConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
) {
    SectionCard(
        title = "Shape & spacing",
        icon = Icons.Rounded.Straighten,
        subtitle = "Rounded corners use the system API on Android 12+.",
    ) {
        SliderRow(
            label = "Corner radius",
            valueLabel = "${config.cornerRadiusDp} dp",
            value = config.cornerRadiusDp.toFloat(),
            range = 0f..32f,
            onChange = { value -> onUpdateConfig { it.copy(cornerRadiusDp = value.roundToInt()) } },
        )
        SliderRow(
            label = "Padding",
            valueLabel = "${config.paddingDp} dp",
            value = config.paddingDp.toFloat(),
            range = 0f..24f,
            onChange = { value -> onUpdateConfig { it.copy(paddingDp = value.roundToInt()) } },
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
