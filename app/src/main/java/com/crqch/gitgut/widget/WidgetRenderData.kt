package com.crqch.gitgut.widget

import android.content.Context
import android.graphics.Bitmap
import com.crqch.gitgut.config.ResolvedTheme
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetFont
import com.crqch.gitgut.data.ContributionCalendar
import com.crqch.gitgut.data.ContributionGrid
import com.crqch.gitgut.data.ContributionMath
import com.crqch.gitgut.data.MergedContributions
import java.time.LocalDate

/** A user that could not be loaded, with a short human-readable explanation. */
data class UserIssue(
    val username: String,
    val kind: String,
    val message: String,
)

/** Everything needed to draw either widget, loaded from disk (never the network). */
data class WidgetRenderData(
    val appWidgetId: Int?,
    val config: WidgetConfig,
    val configured: Boolean,
    val theme: ResolvedTheme,
    val font: WidgetFont,
    val title: String,
    val total: Int,
    val totalText: String,
    val merged: MergedContributions,
    val grid: ContributionGrid,
    val calendars: List<ContributionCalendar>,
    val missingUsers: List<String>,
    val issues: List<UserIssue>,
    val avatar: Bitmap?,
    val emptyMessage: String?,
    val contentDescription: String,
    val today: LocalDate,
    val usedDemoData: Boolean,
) {
    val hasData: Boolean get() = calendars.any { it.days.isNotEmpty() }
}
