package com.crqch.gitgut.config

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

/** Final colors for one render, including background alpha / AMOLED / transparency. */
data class ResolvedTheme(
    val colors: ColorSet,
    val backgroundArgb: Int,
    val isDark: Boolean,
) {
    val backgroundAlpha: Float get() = (backgroundArgb ushr 24) / 255f
}

object ThemeResolver {

    fun isNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    fun resolve(context: Context, config: WidgetConfig, dark: Boolean = isNight(context)): ResolvedTheme {
        val colors = when (config.theme) {
            ThemePreset.CUSTOM -> (config.customColors ?: ThemePresets.GitHubLight).normalized()
            ThemePreset.MATERIAL_YOU -> materialYouColors(context, dark)
            else -> ThemePresets.forPreset(config.theme)
        }
        val baseBackground = if (config.amoledBlack) "#000000" else colors.background
        val alpha = if (config.transparentBackground) 0f else config.backgroundOpacity.coerceIn(0f, 1f)
        return ResolvedTheme(
            colors = colors,
            backgroundArgb = applyAlpha(parseHexColor(baseBackground), alpha),
            isDark = dark,
        )
    }

    /** Material You is available on Android 12+; older devices fall back to GitHub Dark/Light. */
    fun materialYouColors(context: Context, dark: Boolean): ColorSet {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return if (dark) ThemePresets.GitHubDark else ThemePresets.GitHubLight
        }
        val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return colorsFromScheme(scheme, dark)
    }

    fun colorsFromScheme(scheme: ColorScheme, dark: Boolean): ColorSet {
        val background = scheme.surface
        val empty = blend(scheme.surfaceVariant, scheme.surface, if (dark) 0.15f else 0.10f)
        val accent = scheme.primary
        return ColorSet(
            background = argbToHex(background.toArgb()),
            empty = argbToHex(empty.toArgb()),
            level1 = argbToHex(lerp(scheme.surfaceVariant, accent, 0.32f).toArgb()),
            level2 = argbToHex(lerp(scheme.surfaceVariant, accent, 0.55f).toArgb()),
            level3 = argbToHex(lerp(scheme.surfaceVariant, accent, 0.78f).toArgb()),
            level4 = argbToHex(accent.toArgb()),
            text = argbToHex(scheme.onSurface.toArgb()),
            accent = argbToHex(accent.toArgb()),
        )
    }

    private fun blend(from: Color, to: Color, fraction: Float): Color = lerp(from, to, fraction)
}
