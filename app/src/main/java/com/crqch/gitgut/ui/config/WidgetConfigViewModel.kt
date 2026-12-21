package com.crqch.gitgut.ui.config

import android.app.Application
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.crqch.gitgut.config.ColorSet
import com.crqch.gitgut.config.ThemePreset
import com.crqch.gitgut.config.ThemeResolver
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigCodec
import com.crqch.gitgut.config.WidgetConfigDefaults
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.config.argbToHex
import com.crqch.gitgut.config.normalizeHexColor
import com.crqch.gitgut.data.AvatarStore
import com.crqch.gitgut.data.CalendarCache
import com.crqch.gitgut.data.ContributionCalendar
import com.crqch.gitgut.data.ContributionMath
import com.crqch.gitgut.data.ContributionRepository
import com.crqch.gitgut.data.ContributionRepository.Companion.errorKind
import com.crqch.gitgut.data.ContributionRepository.Companion.friendlyMessage
import com.crqch.gitgut.data.GitHubException
import com.crqch.gitgut.data.StatusStore
import com.crqch.gitgut.data.UserRefreshResult
import com.crqch.gitgut.ui.widgetpreview.PreviewSizes
import com.crqch.gitgut.widget.UserIssue
import com.crqch.gitgut.widget.WidgetDataLoader
import com.crqch.gitgut.widget.WidgetEvents
import com.crqch.gitgut.widget.WidgetRefreshScheduler
import com.crqch.gitgut.widget.WidgetRenderData
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CustomColorField(val label: String) {
    BACKGROUND("Background"),
    EMPTY("Empty cell"),
    LEVEL1("Level 1"),
    LEVEL2("Level 2"),
    LEVEL3("Level 3"),
    LEVEL4("Level 4"),
    TEXT("Text"),
    ACCENT("Accent");

    fun get(colors: ColorSet): String = when (this) {
        BACKGROUND -> colors.background
        EMPTY -> colors.empty
        LEVEL1 -> colors.level1
        LEVEL2 -> colors.level2
        LEVEL3 -> colors.level3
        LEVEL4 -> colors.level4
        TEXT -> colors.text
        ACCENT -> colors.accent
    }

    fun set(colors: ColorSet, hex: String): ColorSet = when (this) {
        BACKGROUND -> colors.copy(background = hex)
        EMPTY -> colors.copy(empty = hex)
        LEVEL1 -> colors.copy(level1 = hex)
        LEVEL2 -> colors.copy(level2 = hex)
        LEVEL3 -> colors.copy(level3 = hex)
        LEVEL4 -> colors.copy(level4 = hex)
        TEXT -> colors.copy(text = hex)
        ACCENT -> colors.copy(accent = hex)
    }
}

data class ConfigUiState(
    val appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val widgetType: WidgetType = WidgetType.GRAPH,
    val config: WidgetConfig = WidgetConfig(),
    val previewSizeIndex: Int = 1,
    val previewData: WidgetRenderData? = null,
    val previewLoading: Boolean = false,
    val userInput: String = "",
    val userInputError: String? = null,
    val issues: Map<String, UserIssue> = emptyMap(),
    val saved: Boolean = false,
    val configured: Boolean = false,
    val previewOnly: Boolean = true,
) {
    val previewSizes get() = PreviewSizes.forType(widgetType)
    val canSave: Boolean get() = !previewOnly && config.users.isNotEmpty()
}

class WidgetConfigViewModel(
    private val app: Application,
    private val appWidgetId: Int,
    private val widgetType: WidgetType,
    private val repository: ContributionRepository = ContributionRepository(),
) : ViewModel() {

    private val store = WidgetConfigStore(app)
    private val cachedCalendars = LinkedHashMap<String, ContributionCalendar>()
    private val issues = LinkedHashMap<String, UserIssue>()
    private val fetching = HashSet<String>()
    private var avatarBitmap: Bitmap? = null
    private var avatarFor: String? = null

    private val previewOnly = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID

    private val _uiState = MutableStateFlow(
        run {
            val existing = if (previewOnly) null else store.get(appWidgetId)
            val base = (existing ?: WidgetConfig(type = widgetType)).copy(type = widgetType)
            val clean = WidgetConfigCodec.sanitize(base)
            ConfigUiState(
                appWidgetId = appWidgetId,
                widgetType = widgetType,
                config = clean,
                previewSizeIndex = if (widgetType == WidgetType.GRAPH) 0 else 2,
                configured = existing != null,
                previewOnly = previewOnly,
            )
        },
    )
    val uiState: StateFlow<ConfigUiState> = _uiState.asStateFlow()

    init {
        loadCachedState()
        rebuildPreview()
        val config = _uiState.value.config
        for (username in config.users) {
            val key = ContributionMath.normalizeUsername(username)
            val cached = cachedCalendars[key]
            val stale = cached == null ||
                System.currentTimeMillis() - cached.fetchedAt > config.refreshIntervalHours * 3_600_000L
            if (stale) fetchUser(username)
        }
    }

    private fun loadCachedState() {
        val config = _uiState.value.config
        for (username in config.users) {
            val key = ContributionMath.normalizeUsername(username)
            CalendarCache.read(app, username)?.let { cachedCalendars[key] = it }
            StatusStore.read(app, username)?.takeIf { it.hasError }?.let { status ->
                issues[key] = UserIssue(
                    username = username,
                    kind = status.errorKind ?: ContributionRepository.KIND_NETWORK,
                    message = status.errorMessage ?: ContributionRepository.friendlyMessageFor(status.errorKind),
                )
            }
        }
    }

    private fun rebuildPreview() {
        val state = _uiState.value
        val config = state.config
        val calendars = config.users.mapNotNull { cachedCalendars[ContributionMath.normalizeUsername(it)] }
        val missing = config.users.filter { ContributionMath.normalizeUsername(it) !in cachedCalendars }
        val currentKeys = config.users.map { ContributionMath.normalizeUsername(it) }.toSet()
        val relevantIssues = issues.filterKeys { it in currentKeys }
        val issueList = config.users.mapNotNull { relevantIssues[ContributionMath.normalizeUsername(it)] }

        val primaryKey = ContributionMath.normalizeUsername(config.primaryUser())
        if (widgetType == WidgetType.GRAPH && config.showAvatar && primaryKey.isNotEmpty()) {
            if (avatarFor != primaryKey || avatarBitmap == null) {
                avatarBitmap = AvatarStore.readCircular(app, config.primaryUser())
                avatarFor = primaryKey
            }
        }

        val data = WidgetDataLoader.buildRenderData(
            context = app,
            appWidgetId = appWidgetId.takeIf { !previewOnly },
            config = config,
            configured = true,
            calendars = calendars,
            missingUsers = missing,
            issues = issueList,
            today = LocalDate.now(),
            usedDemoData = false,
            loadAvatar = false,
        ).copy(avatar = if (widgetType == WidgetType.GRAPH && config.showAvatar) avatarBitmap else null)

        _uiState.update {
            it.copy(
                previewData = data,
                previewLoading = fetching.isNotEmpty(),
                issues = relevantIssues,
            )
        }
    }

    private fun fetchUser(username: String) {
        val key = ContributionMath.normalizeUsername(username)
        if (key.isEmpty() || !fetching.add(key)) return
        _uiState.update { it.copy(previewLoading = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repository.refreshUser(app, username) }
            fetching.remove(key)
            when (result) {
                is UserRefreshResult.Success -> {
                    cachedCalendars[key] = result.calendar
                    issues.remove(key)
                    if (avatarFor == key) avatarBitmap = null
                }
                is UserRefreshResult.Failure -> {
                    result.cached?.let { cachedCalendars[key] = it }
                    val message = if (result.error is GitHubException.Network && result.cached == null) {
                        "Offline — no cached data yet"
                    } else {
                        result.error.friendlyMessage(username)
                    }
                    issues[key] = UserIssue(
                        username = username,
                        kind = result.error.errorKind(),
                        message = message,
                    )
                }
            }
            rebuildPreview()
        }
    }

    fun setUserInput(value: String) {
        _uiState.update { it.copy(userInput = value, userInputError = null) }
    }

    fun addUser() {
        val state = _uiState.value
        val raw = state.userInput.trim()
        if (raw.isEmpty()) return
        if (!ContributionMath.isValidUsername(raw)) {
            _uiState.update {
                it.copy(userInputError = "Use letters, numbers and single hyphens (max 39 characters).")
            }
            return
        }
        val key = ContributionMath.normalizeUsername(raw)
        if (state.config.users.any { ContributionMath.normalizeUsername(it) == key }) {
            _uiState.update { it.copy(userInputError = "@$raw is already in this widget.") }
            return
        }
        if (state.config.users.size >= WidgetConfigDefaults.MAX_USERS) {
            _uiState.update { it.copy(userInputError = "Up to ${WidgetConfigDefaults.MAX_USERS} users per widget.") }
            return
        }
        val updated = WidgetConfigCodec.sanitize(state.config.copy(users = state.config.users + raw))
        if (key !in cachedCalendars) {
            CalendarCache.read(app, raw)?.let { cached ->
                cachedCalendars[key] = cached
                issues.remove(key)
            }
        }
        _uiState.update { it.copy(config = updated, userInput = "", userInputError = null) }
        rebuildPreview()
        if (!hasFreshCache(raw)) fetchUser(raw)
    }

    private fun hasFreshCache(username: String): Boolean {
        val cached = cachedCalendars[ContributionMath.normalizeUsername(username)] ?: return false
        val maxAgeMs = _uiState.value.config.refreshIntervalHours * 3_600_000L
        return System.currentTimeMillis() - cached.fetchedAt <= maxAgeMs
    }

    fun removeUser(username: String) {
        val state = _uiState.value
        val updated = WidgetConfigCodec.sanitize(state.config.copy(users = state.config.users.filterNot { it == username }))
        _uiState.update { it.copy(config = updated, userInputError = null) }
        rebuildPreview()
    }

    fun makePrimary(username: String) {
        val state = _uiState.value
        if (state.config.users.firstOrNull() == username) return
        val reordered = listOf(username) + state.config.users.filterNot { it == username }
        _uiState.update { it.copy(config = state.config.copy(users = reordered)) }
        rebuildPreview()
    }

    fun updateCustomLabel(label: String) {
        _uiState.update { it.copy(config = it.config.copy(customLabel = label.take(80))) }
        rebuildPreview()
    }

    fun setRefreshInterval(hours: Int) {
        _uiState.update { it.copy(config = it.config.copy(refreshIntervalHours = hours)) }
    }

    fun selectTheme(preset: ThemePreset) {
        val state = _uiState.value
        var config = state.config.copy(theme = preset)
        if (preset == ThemePreset.CUSTOM && config.customColors == null) {
            config = config.copy(customColors = ThemeResolver.resolve(app, state.config).colors)
        }
        _uiState.update { it.copy(config = config) }
        rebuildPreview()
    }

    fun updateCustomColor(field: CustomColorField, hex: String) {
        val normalized = normalizeHexColor(hex) ?: return
        val state = _uiState.value
        val baseColors = state.config.customColors ?: ThemeResolver.resolve(app, state.config).colors
        val updated = WidgetConfigCodec.sanitize(
            state.config.copy(
                theme = ThemePreset.CUSTOM,
                customColors = field.set(baseColors, normalized),
            ),
        )
        _uiState.update { it.copy(config = updated) }
        rebuildPreview()
    }

    fun selectFont(font: WidgetFont) {
        _uiState.update { it.copy(config = it.config.copy(font = font)) }
        rebuildPreview()
    }

    fun updateConfig(transform: (WidgetConfig) -> WidgetConfig) {
        _uiState.update { it.copy(config = WidgetConfigCodec.sanitize(transform(it.config))) }
        rebuildPreview()
    }

    fun selectPreviewSize(index: Int) {
        val sizes = _uiState.value.previewSizes
        if (index in sizes.indices) {
            _uiState.update { it.copy(previewSizeIndex = index) }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.previewOnly || state.config.users.isEmpty() || state.saved) return
        val clean = WidgetConfigCodec.sanitize(state.config.copy(type = widgetType))
        store.save(appWidgetId, clean)
        WidgetRefreshScheduler.schedulePeriodic(app, appWidgetId, clean.refreshIntervalHours)
        WidgetRefreshScheduler.enqueueImmediate(app, appWidgetId)
        WidgetEvents.bump()
        _uiState.update { it.copy(config = clean) }
        viewModelScope.launch {
            WidgetRefreshScheduler.updateWidget(app, appWidgetId, widgetType)
            _uiState.update { it.copy(saved = true, configured = true) }
        }
    }

    fun resolvedCustomBasePalette(): List<String> {
        val state = _uiState.value
        val colors = state.config.customColors ?: ThemeResolver.resolve(app, state.config).colors
        return listOf(
            colors.background, colors.empty, colors.level1, colors.level2,
            colors.level3, colors.level4, colors.text, colors.accent,
        )
    }

    fun currentHexFor(field: CustomColorField): String {
        val state = _uiState.value
        val colors = state.config.customColors ?: ThemeResolver.resolve(app, state.config).colors
        return normalizeHexColor(field.get(colors)) ?: argbToHex(0xFF000000.toInt())
    }

    class Factory(
        private val app: Application,
        private val appWidgetId: Int,
        private val widgetType: WidgetType,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            WidgetConfigViewModel(app, appWidgetId, widgetType) as T
    }
}
