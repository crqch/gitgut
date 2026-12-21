package com.crqch.gitgut.config

import com.crqch.gitgut.data.ContributionMath
import com.crqch.gitgut.data.TitleFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class WidgetType { GRAPH, NUMBER }

@Serializable
enum class ThemePreset(val displayName: String, val subtitle: String) {
    GITHUB_LIGHT("GitHub Light", "Classic white and green"),
    GITHUB_DARK("GitHub Dark", "Dark canvas, bright greens"),
    GITHUB_DARK_DIMMED("GitHub Dark Dimmed", "Soft charcoal contrast"),
    GITHUB_DARK_HIGH_CONTRAST("GitHub Dark High Contrast", "Maximum contrast on near-black"),
    MATERIAL_YOU("Material You", "Follows your wallpaper and system theme"),
    CUSTOM("Custom", "Pick every color yourself"),
}

/**
 * Per-widget configuration. Serialized to JSON in SharedPreferences under `widget_<appWidgetId>`,
 * so every widget instance carries its own user list, theme, font and layout settings.
 */
@Serializable
data class WidgetConfig(
    val version: Int = 1,
    val type: WidgetType = WidgetType.GRAPH,
    val users: List<String> = listOf(DEFAULT_USER),
    val customLabel: String = "",
    val theme: ThemePreset = ThemePreset.GITHUB_DARK,
    val customColors: ColorSet? = null,
    val backgroundOpacity: Float = 1f,
    val amoledBlack: Boolean = false,
    val transparentBackground: Boolean = false,
    val font: WidgetFont = WidgetFont.PLUS_JAKARTA_SANS,
    val showAvatar: Boolean = true,
    val showTitle: Boolean = true,
    val showTotal: Boolean = true,
    val showCaption: Boolean = true,
    val showMonthLabels: Boolean = false,
    val cornerRadiusDp: Int = 20,
    val paddingDp: Int = 10,
    val refreshIntervalHours: Int = DEFAULT_REFRESH_HOURS,
) {
    /** Graph widgets only use the caption toggle in the number widget; keep data clean. */
    fun primaryUser(): String = users.firstOrNull().orEmpty()

    fun title(): String = TitleFormatter.contributionsTitle(users, customLabel)
}

object WidgetConfigDefaults {
    const val DEFAULT_USER = "crqch"
    const val DEFAULT_REFRESH_HOURS = 6
    val refreshIntervals: List<Int> = listOf(1, 3, 6, 12, 24)
    const val MAX_USERS = 8
}

private const val DEFAULT_USER = WidgetConfigDefaults.DEFAULT_USER
private const val DEFAULT_REFRESH_HOURS = WidgetConfigDefaults.DEFAULT_REFRESH_HOURS

object WidgetConfigCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    fun encode(config: WidgetConfig): String = json.encodeToString(WidgetConfig.serializer(), config)

    fun decode(raw: String?): WidgetConfig? {
        if (raw.isNullOrBlank()) return null
        return try {
            sanitize(json.decodeFromString(WidgetConfig.serializer(), raw))
        } catch (_: Exception) {
            null
        }
    }

    /** Normalize user input, dedupe users case-insensitively and clamp numeric ranges. */
    fun sanitize(config: WidgetConfig): WidgetConfig {
        val seen = HashSet<String>()
        val users = config.users.asSequence()
            .map { it.trim() }
            .filter { ContributionMath.isValidUsername(it) }
            .filter { seen.add(ContributionMath.normalizeUsername(it)) }
            .take(WidgetConfigDefaults.MAX_USERS)
            .toList()
        return config.copy(
            users = users,
            customLabel = config.customLabel.trim().take(80),
            customColors = config.customColors?.normalized(ThemePresets.forPreset(config.theme)),
            backgroundOpacity = config.backgroundOpacity.coerceIn(0f, 1f),
            cornerRadiusDp = config.cornerRadiusDp.coerceIn(0, 32),
            paddingDp = config.paddingDp.coerceIn(0, 24),
            refreshIntervalHours = if (config.refreshIntervalHours in WidgetConfigDefaults.refreshIntervals) {
                config.refreshIntervalHours
            } else {
                WidgetConfigDefaults.DEFAULT_REFRESH_HOURS
            },
        )
    }
}
