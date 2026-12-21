package com.crqch.gitgut.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class CachedCalendarDto(
    val username: String,
    val fetchedAt: Long,
    val days: List<CachedDayDto>,
)

@Serializable
private data class CachedDayDto(
    val date: String,
    val count: Int,
    val level: Int,
)

/** Disk cache of parsed calendars under `filesDir/calendars/<username>.json`. */
object CalendarCache {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private const val DIR = "calendars"

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    fun fileFor(context: Context, username: String): File? {
        val key = safeKey(username) ?: return null
        return File(dir(context), "$key.json")
    }

    fun read(context: Context, username: String): ContributionCalendar? {
        val file = fileFor(context, username) ?: return null
        if (!file.isFile) return null
        return try {
            val dto = json.decodeFromString(CachedCalendarDto.serializer(), file.readText())
            val days = dto.days.mapNotNull { day ->
                runCatching {
                    val date = java.time.LocalDate.parse(day.date)
                    ContributionDay(date, day.count.coerceAtLeast(0), day.level.coerceIn(0, 4))
                }.getOrNull()
            }.sortedBy { it.date }
            if (days.isEmpty()) null
            else ContributionCalendar(dto.username, days, dto.fetchedAt)
        } catch (_: Exception) {
            file.delete()
            null
        }
    }

    fun write(context: Context, calendar: ContributionCalendar) {
        val file = fileFor(context, calendar.username) ?: return
        val dto = CachedCalendarDto(
            username = calendar.username,
            fetchedAt = calendar.fetchedAt,
            days = calendar.days.map { CachedDayDto(it.date.toString(), it.count, it.level) },
        )
        val text = json.encodeToString(CachedCalendarDto.serializer(), dto)
        val tmp = File(file.parentFile, "${file.name}.${System.nanoTime()}.tmp")
        try {
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                file.writeText(text)
                tmp.delete()
            }
        } catch (_: Exception) {
            tmp.delete()
        }
    }

    fun delete(context: Context, username: String) {
        fileFor(context, username)?.delete()
    }

    fun cachedUsernames(context: Context): List<String> {
        val files = File(context.filesDir, DIR).listFiles() ?: return emptyList()
        return files.filter { it.isFile && it.name.endsWith(".json") }.map { it.name.removeSuffix(".json") }
    }

    internal fun safeKey(username: String): String? {
        val normalized = ContributionMath.normalizeUsername(username)
        if (!ContributionMath.isValidUsername(normalized)) return null
        return normalized
    }
}
