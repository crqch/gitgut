package com.crqch.gitgut.widget

import android.content.Context
import com.crqch.gitgut.config.ThemeResolver
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.data.AvatarStore
import com.crqch.gitgut.data.CalendarCache
import com.crqch.gitgut.data.ContributionCalendar
import com.crqch.gitgut.data.ContributionMath
import com.crqch.gitgut.data.ContributionRepository
import com.crqch.gitgut.data.StatusStore
import com.crqch.gitgut.data.TitleFormatter
import java.time.LocalDate
import java.util.Locale

/** Builds render data from local caches and settings. Call on Dispatchers.IO. */
object WidgetDataLoader {

    fun load(
        context: Context,
        appWidgetId: Int,
        type: WidgetType,
        today: LocalDate = LocalDate.now(),
    ): WidgetRenderData {
        val store = WidgetConfigStore(context)
        val configured = store.exists(appWidgetId)
        val stored = store.get(appWidgetId)
        val config = (stored ?: WidgetConfig(type = type)).copy(type = type)
        val calendars = ArrayList<ContributionCalendar>()
        val issues = ArrayList<UserIssue>()
        val missing = ArrayList<String>()

        for (username in config.users) {
            val calendar = CalendarCache.read(context, username)
            if (calendar != null) {
                calendars.add(calendar)
            } else {
                missing.add(username)
                val status = StatusStore.read(context, username)
                val kind = status?.errorKind ?: ContributionRepository.KIND_NETWORK
                val message = if (status?.hasError == true) {
                    status.errorMessage ?: ContributionRepository.friendlyMessageFor(kind)
                } else {
                    "No data yet — tap to refresh"
                }
                issues.add(UserIssue(username, kind, message))
            }
        }

        return buildRenderData(
            context = context,
            appWidgetId = appWidgetId,
            config = config,
            configured = configured,
            calendars = calendars,
            missingUsers = missing,
            issues = issues,
            today = today,
            usedDemoData = false,
            loadAvatar = type == WidgetType.GRAPH && config.showAvatar,
        )
    }

    fun buildRenderData(
        context: Context,
        appWidgetId: Int?,
        config: WidgetConfig,
        configured: Boolean,
        calendars: List<ContributionCalendar>,
        missingUsers: List<String> = emptyList(),
        issues: List<UserIssue> = emptyList(),
        today: LocalDate = LocalDate.now(),
        usedDemoData: Boolean = false,
        loadAvatar: Boolean = true,
    ): WidgetRenderData {
        val theme = ThemeResolver.resolve(context, config)
        val merged = ContributionMath.merge(calendars)
        val grid = ContributionMath.buildGrid(merged, today)
        val title = TitleFormatter.contributionsTitle(config.users, config.customLabel)
        val totalText = ContributionMath.formatCount(merged.total, Locale.getDefault())

        val emptyMessage = when {
            config.users.isEmpty() ->
                if (configured) "Add a GitHub username in widget settings" else "Configure this widget to get started"
            calendars.isEmpty() ->
                issues.firstOrNull()?.message ?: "No data yet — tap to refresh"
            else -> null
        }

        val description = buildString {
            append(title)
            append(", ")
            append(totalText)
            append(" contributions")
            if (emptyMessage != null) {
                append(". ")
                append(emptyMessage)
            }
            if (missingUsers.isNotEmpty() && calendars.isNotEmpty()) {
                append(". Unavailable: ")
                append(missingUsers.joinToString(", ") { "@$it" })
            }
            if (usedDemoData) append(". Demo data")
        }

        val avatar = if (loadAvatar && config.showAvatar && config.primaryUser().isNotEmpty()) {
            AvatarStore.readCircular(context, config.primaryUser())
        } else {
            null
        }

        return WidgetRenderData(
            appWidgetId = appWidgetId,
            config = config,
            configured = configured,
            theme = theme,
            font = config.font,
            title = title,
            total = merged.total,
            totalText = totalText,
            merged = merged,
            grid = grid,
            calendars = calendars,
            missingUsers = missingUsers,
            issues = issues,
            avatar = avatar,
            emptyMessage = emptyMessage,
            contentDescription = description,
            today = today,
            usedDemoData = usedDemoData,
        )
    }
}
