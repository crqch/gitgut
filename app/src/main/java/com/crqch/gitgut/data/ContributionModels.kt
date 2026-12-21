package com.crqch.gitgut.data

import java.time.LocalDate

/** One day of a GitHub contribution calendar. */
data class ContributionDay(
    val date: LocalDate,
    val count: Int,
    val level: Int,
)

/**
 * A parsed public contribution calendar. GitHub renders a rolling window: the Sunday of the week
 * 52 weeks before the current week through today, which is normally 53 week columns with a partial
 * final week. We keep the exact days GitHub returned and never reinterpret them as a calendar year.
 */
data class ContributionCalendar(
    val username: String,
    val days: List<ContributionDay>,
    val fetchedAt: Long,
) {
    val total: Int get() = days.sumOf { it.count }
}

/** The HTML did not contain a calendar we understand. Cached data should be kept in this case. */
class ContributionParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Raised for any failure talking to GitHub. */
sealed class GitHubException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidUsername(val username: String) : GitHubException("Invalid GitHub username: $username")
    class NotFound(val username: String) : GitHubException("GitHub user not found: $username")
    class RateLimited(val retryAfterSeconds: Long? = null) :
        GitHubException("GitHub rate limit reached; try again later")

    class Http(val code: Int, message: String = "GitHub returned HTTP $code") : GitHubException(message)
    class Network(message: String, cause: Throwable? = null) : GitHubException(message, cause)
}
