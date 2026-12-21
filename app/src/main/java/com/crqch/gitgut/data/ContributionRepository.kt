package com.crqch.gitgut.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class UserStatus(
    val username: String,
    val lastAttemptAt: Long,
    val lastSuccessAt: Long? = null,
    val errorKind: String? = null,
    val errorMessage: String? = null,
) {
    val hasError: Boolean get() = errorKind != null
}

/** Last refresh outcome per user, persisted so widgets can explain an empty cache offline. */
object StatusStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private const val DIR = "status"

    private fun fileFor(context: Context, username: String): File? {
        val key = CalendarCache.safeKey(username) ?: return null
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        return File(dir, "$key.json")
    }

    fun read(context: Context, username: String): UserStatus? {
        val file = fileFor(context, username) ?: return null
        if (!file.isFile) return null
        return try {
            json.decodeFromString(UserStatus.serializer(), file.readText())
        } catch (_: Exception) {
            null
        }
    }

    fun write(context: Context, status: UserStatus) {
        val file = fileFor(context, status.username) ?: return
        val tmp = File(file.parentFile, "${file.name}.${System.nanoTime()}.tmp")
        try {
            tmp.writeText(json.encodeToString(UserStatus.serializer(), status))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
            tmp.delete()
        }
    }

    fun delete(context: Context, username: String) {
        fileFor(context, username)?.delete()
    }
}

sealed class UserRefreshResult {
    data class Success(
        val calendar: ContributionCalendar,
        val avatarUpdated: Boolean,
    ) : UserRefreshResult()

    data class Failure(
        val username: String,
        val error: Throwable,
        val cached: ContributionCalendar?,
        val status: UserStatus,
    ) : UserRefreshResult()
}

/**
 * Coordinates fetching, parsing, caching and merging. Network calls run on [Dispatchers.IO]; cache
 * reads are local and never throw. On any failure the previous cached calendar is kept untouched.
 */
class ContributionRepository(
    private val source: GitHubDataSource = GitHubClient(),
    private val clock: () -> Long = System::currentTimeMillis,
) {

    suspend fun refreshUser(context: Context, rawUsername: String): UserRefreshResult =
        withContext(Dispatchers.IO) {
            val username = rawUsername.trim()
            val now = clock()
            if (!ContributionMath.isValidUsername(username)) {
                val status = UserStatus(
                    username = username,
                    lastAttemptAt = now,
                    lastSuccessAt = StatusStore.read(context, username)?.lastSuccessAt,
                    errorKind = KIND_INVALID,
                    errorMessage = "Not a valid GitHub username",
                )
                return@withContext UserRefreshResult.Failure(
                    username,
                    GitHubException.InvalidUsername(username),
                    CalendarCache.read(context, username),
                    status,
                )
            }

            val previous = StatusStore.read(context, username)
            try {
                val html = source.fetchContributionHtml(username)
                val calendar = ContributionHtmlParser.parse(html, username, fetchedAt = now)
                CalendarCache.write(context, calendar)
                val avatarUpdated = try {
                    val bytes = source.fetchAvatarBytes(username)
                    AvatarStore.save(context, username, bytes)
                } catch (_: Exception) {
                    false
                }
                StatusStore.write(
                    context,
                    UserStatus(
                        username = username,
                        lastAttemptAt = now,
                        lastSuccessAt = now,
                        errorKind = null,
                        errorMessage = null,
                    ),
                )
                UserRefreshResult.Success(calendar, avatarUpdated)
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val cached = CalendarCache.read(context, username)
                val message = when {
                    e is GitHubException.Network && cached == null -> "Offline — no cached data yet"
                    e is ContributionParseException && cached == null ->
                        "GitHub changed its calendar page; try again later"
                    else -> e.friendlyMessage(username)
                }
                val status = UserStatus(
                    username = username,
                    lastAttemptAt = now,
                    lastSuccessAt = previous?.lastSuccessAt,
                    errorKind = e.errorKind(),
                    errorMessage = message,
                )
                StatusStore.write(context, status)
                UserRefreshResult.Failure(
                    username = username,
                    error = e,
                    cached = cached,
                    status = status,
                )
            }
        }

    /** Refresh users sequentially; stop early if GitHub rate-limits us. */
    suspend fun refreshUsers(context: Context, usernames: List<String>): List<UserRefreshResult> {
        val results = ArrayList<UserRefreshResult>()
        for (username in usernames) {
            val result = refreshUser(context, username)
            results.add(result)
            if (result is UserRefreshResult.Failure && result.error is GitHubException.RateLimited) break
        }
        return results
    }

    /** Delete caches/status for users that no longer belong to any configured widget. */
    suspend fun pruneUnusedUsers(context: Context, keepUsers: Set<String>) = withContext(Dispatchers.IO) {
        val keep = keepUsers.map { ContributionMath.normalizeUsername(it) }.toSet()
        for (key in CalendarCache.cachedUsernames(context)) {
            if (key !in keep) {
                CalendarCache.delete(context, key)
                AvatarStore.delete(context, key)
                StatusStore.delete(context, key)
            }
        }
    }

    companion object {
        const val KIND_INVALID = "INVALID_USERNAME"
        const val KIND_NOT_FOUND = "NOT_FOUND"
        const val KIND_RATE_LIMITED = "RATE_LIMITED"
        const val KIND_NETWORK = "NETWORK"
        const val KIND_PARSE = "PARSE"
        const val KIND_HTTP = "HTTP"

        fun Throwable.errorKind(): String = when (this) {
            is GitHubException.InvalidUsername -> KIND_INVALID
            is GitHubException.NotFound -> KIND_NOT_FOUND
            is GitHubException.RateLimited -> KIND_RATE_LIMITED
            is GitHubException.Network -> KIND_NETWORK
            is ContributionParseException -> KIND_PARSE
            is GitHubException.Http -> KIND_HTTP
            else -> KIND_NETWORK
        }

        fun Throwable.friendlyMessage(username: String): String = when (this) {
            is GitHubException.InvalidUsername -> "Not a valid GitHub username"
            is GitHubException.NotFound -> "No GitHub user named @$username"
            is GitHubException.RateLimited -> "GitHub rate limit reached — try again later"
            is ContributionParseException -> "GitHub changed its calendar page; showing cached data"
            is GitHubException.Network -> "Offline — showing cached data"
            is GitHubException.Http -> "GitHub returned an error ($message)"
            else -> "Could not refresh — showing cached data"
        }

        fun friendlyMessageFor(kind: String?): String = when (kind) {
            KIND_INVALID -> "Not a valid GitHub username"
            KIND_NOT_FOUND -> "GitHub user not found"
            KIND_RATE_LIMITED -> "GitHub rate limit reached"
            KIND_NETWORK -> "Offline — no cached data yet"
            KIND_PARSE -> "GitHub calendar markup changed"
            KIND_HTTP -> "GitHub returned an error"
            else -> "No data yet — tap to refresh"
        }
    }
}
