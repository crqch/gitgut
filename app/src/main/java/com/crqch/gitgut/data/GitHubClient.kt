package com.crqch.gitgut.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Network surface for the repository, injectable so refresh logic can be unit tested. */
interface GitHubDataSource {
    suspend fun fetchContributionHtml(username: String): String
    suspend fun fetchAvatarBytes(username: String): ByteArray
}

/**
 * Minimal public GitHub client over HttpURLConnection. No API tokens, no accounts, no analytics:
 * it only reads the public contributions HTML and the public avatar redirect.
 */
class GitHubClient(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 10_000,
) : GitHubDataSource {

    override suspend fun fetchContributionHtml(username: String): String = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(username, StandardCharsets.UTF_8.name())
        val connection = open("https://github.com/users/$encoded/contributions")
        try {
            val code = connection.responseCode
            checkResponse(connection, code, username)
            val text = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                readLimited(reader, MAX_HTML_CHARS)
            }
            if (text.isBlank()) throw GitHubException.Network("GitHub returned an empty response")
            text
        } catch (e: GitHubException) {
            throw e
        } catch (e: IOException) {
            throw GitHubException.Network("Could not reach GitHub", e)
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun fetchAvatarBytes(username: String): ByteArray = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(username, StandardCharsets.UTF_8.name())
        val connection = open("https://github.com/$encoded.png?size=128")
        try {
            val code = connection.responseCode
            checkResponse(connection, code, username)
            val bytes = connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_AVATAR_BYTES) throw GitHubException.Network("Avatar response was too large")
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
            if (bytes.isEmpty()) throw GitHubException.Network("GitHub returned an empty avatar")
            bytes
        } catch (e: GitHubException) {
            throw e
        } catch (e: IOException) {
            throw GitHubException.Network("Could not reach GitHub", e)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("User-Agent", "Gitgut/1.0 (Android; public contribution widget)")
            setRequestProperty("Accept", "text/html,application/xhtml+xml,image/*;q=0.8,*/*;q=0.5")
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Cache-Control", "no-cache")
        }

    private fun checkResponse(connection: HttpURLConnection, code: Int, username: String) {
        if (code in 200..299) return
        val retryAfter = connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
        val remaining = connection.getHeaderField("X-RateLimit-Remaining")?.trim()
        when {
            code == 404 -> throw GitHubException.NotFound(username)
            code == 429 || (code == 403 && (remaining == "0" || retryAfter != null)) ->
                throw GitHubException.RateLimited(retryAfter)
            else -> throw GitHubException.Http(code)
        }
    }

    private fun readLimited(reader: java.io.Reader, limit: Int): String {
        val out = StringBuilder()
        val buffer = CharArray(16 * 1024)
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            if (out.length + read > limit) throw GitHubException.Network("GitHub response was too large")
            out.append(buffer, 0, read)
        }
        return out.toString()
    }

    companion object {
        private const val MAX_HTML_CHARS = 6_000_000
        private const val MAX_AVATAR_BYTES = 2_000_000
    }
}
