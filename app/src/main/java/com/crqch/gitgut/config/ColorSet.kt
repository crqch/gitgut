package com.crqch.gitgut.config

import kotlin.math.roundToInt

/** Opaque sRGB colors stored as `#RRGGBB` so config JSON stays readable and stable. */
@kotlinx.serialization.Serializable
data class ColorSet(
    val background: String,
    val empty: String,
    val level1: String,
    val level2: String,
    val level3: String,
    val level4: String,
    val text: String,
    val accent: String,
) {
    fun normalized(fallback: ColorSet = ThemePresets.GitHubLight): ColorSet = ColorSet(
        background = normalizeHexColor(background) ?: fallback.background,
        empty = normalizeHexColor(empty) ?: fallback.empty,
        level1 = normalizeHexColor(level1) ?: fallback.level1,
        level2 = normalizeHexColor(level2) ?: fallback.level2,
        level3 = normalizeHexColor(level3) ?: fallback.level3,
        level4 = normalizeHexColor(level4) ?: fallback.level4,
        text = normalizeHexColor(text) ?: fallback.text,
        accent = normalizeHexColor(accent) ?: fallback.accent,
    )
}

object ThemePresets {
    val GitHubLight = ColorSet(
        background = "#FFFFFF",
        empty = "#EBEDF0",
        level1 = "#9BE9A8",
        level2 = "#40C463",
        level3 = "#30A14E",
        level4 = "#216E39",
        text = "#1F2328",
        accent = "#1F883D",
    )

    val GitHubDark = ColorSet(
        background = "#0D1117",
        empty = "#21262D",
        level1 = "#0E4429",
        level2 = "#006D32",
        level3 = "#26A641",
        level4 = "#39D353",
        text = "#E6EDF3",
        accent = "#39D353",
    )

    val GitHubDarkDimmed = ColorSet(
        background = "#22272E",
        empty = "#373E47",
        level1 = "#0E4429",
        level2 = "#006D32",
        level3 = "#26A641",
        level4 = "#39D353",
        text = "#ADBAC7",
        accent = "#57AB5A",
    )

    val GitHubDarkHighContrast = ColorSet(
        background = "#0A0C10",
        empty = "#272B33",
        level1 = "#033A16",
        level2 = "#196C2E",
        level3 = "#2EA043",
        level4 = "#56D364",
        text = "#F0F6FC",
        accent = "#56D364",
    )

    fun forPreset(preset: ThemePreset): ColorSet = when (preset) {
        ThemePreset.GITHUB_LIGHT -> GitHubLight
        ThemePreset.GITHUB_DARK -> GitHubDark
        ThemePreset.GITHUB_DARK_DIMMED -> GitHubDarkDimmed
        ThemePreset.GITHUB_DARK_HIGH_CONTRAST -> GitHubDarkHighContrast
        ThemePreset.MATERIAL_YOU -> GitHubDark
        ThemePreset.CUSTOM -> GitHubLight
    }

    val all: List<ColorSet> = listOf(
        GitHubLight,
        GitHubDark,
        GitHubDarkDimmed,
        GitHubDarkHighContrast,
    )
}

/** Parse `#RGB`, `#RRGGBB`, or the same without `#`; returns null when not a color. */
fun normalizeHexColor(raw: String): String? {
    val cleaned = raw.trim().removePrefix("#")
    val expanded = when (cleaned.length) {
        3 -> cleaned.map { "$it$it" }.joinToString("")
        6 -> cleaned
        else -> return null
    }
    if (!expanded.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return "#${expanded.uppercase()}"
}

/** Opaque ARGB int from a hex string, falling back to [fallback]. */
fun parseHexColor(raw: String, fallback: Int = 0xFF000000.toInt()): Int {
    val normalized = normalizeHexColor(raw) ?: return fallback
    val rgb = normalized.substring(1).toLong(16).toInt()
    return rgb or 0xFF000000.toInt()
}

fun argbToHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

fun applyAlpha(argb: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
    return (a shl 24) or (argb and 0xFFFFFF)
}
