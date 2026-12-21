package com.crqch.gitgut.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.data.ContributionMath
import com.crqch.gitgut.data.ContributionRepository
import com.crqch.gitgut.data.GitHubException
import com.crqch.gitgut.data.UserRefreshResult

/** Fetches public GitHub data for one widget (or all widgets) and refreshes the Glance UI. */
class RefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val requestedId = inputData.getInt(WidgetRefreshScheduler.KEY_APP_WIDGET_ID, WidgetRefreshScheduler.ALL_WIDGETS)
        val store = WidgetConfigStore(applicationContext)
        val ids = if (requestedId == WidgetRefreshScheduler.ALL_WIDGETS) {
            (store.allWidgetIds() + WidgetRefreshScheduler.liveWidgetIds(applicationContext)).distinct()
        } else {
            listOf(requestedId)
        }
        if (ids.isEmpty()) return Result.success()

        val configs = ids.mapNotNull { id -> store.get(id)?.let { id to it } }
        if (configs.isEmpty()) return Result.success()

        // Deduplicate usernames case-insensitively while preserving the first spelling.
        val seen = HashSet<String>()
        val usernames = configs.flatMap { it.second.users }
            .filter { seen.add(ContributionMath.normalizeUsername(it)) }

        val results = ContributionRepository().refreshUsers(applicationContext, usernames)
        val transientFailure = results.any { result ->
            result is UserRefreshResult.Failure && (
                result.error is GitHubException.Network ||
                    result.error is GitHubException.RateLimited ||
                    result.error is GitHubException.Http
                )
        }

        WidgetEvents.bump()
        for ((id, config) in configs) {
            WidgetRefreshScheduler.updateWidget(applicationContext, id, config.type)
        }

        return if (transientFailure && runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}

/** Updates every widget from local cache immediately, then optionally starts an online refresh. */
class MaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WidgetRefreshScheduler.ensureScheduledForAll(applicationContext)
        WidgetBitmapStore.pruneOlderThan(applicationContext)
        WidgetEvents.bump()
        WidgetRefreshScheduler.updateAllWidgets(applicationContext)
        if (inputData.getBoolean(WidgetRefreshScheduler.KEY_REFRESH_NETWORK, true)) {
            val store = WidgetConfigStore(applicationContext)
            val ids = (store.allWidgetIds() + WidgetRefreshScheduler.liveWidgetIds(applicationContext)).distinct()
            for (id in ids) {
                val config = store.get(id) ?: continue
                if (config.type == WidgetType.GRAPH || config.type == WidgetType.NUMBER) {
                    WidgetRefreshScheduler.enqueueImmediate(applicationContext, id)
                }
            }
        }
        return Result.success()
    }
}
