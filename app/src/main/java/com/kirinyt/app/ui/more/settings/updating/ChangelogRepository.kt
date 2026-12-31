package com.kirinyt.app.ui.more.settings.updating

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.kirinyt.app.BuildConfig
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.JsonDeserializer
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.cancellation.CancellationException

/**
 * Release-history data source for Settings → Updating → Changelog.
 *
 * Keeps the last valid GitHub response locally so a temporary API failure or
 * unauthenticated rate limit does not make the entire changelog disappear.
 */
class ChangelogRepository(context: Context) {

    private val cache: SharedPreferences = context.applicationContext.getSharedPreferences(
        CACHE_PREFERENCES,
        Context.MODE_PRIVATE
    )

    suspend fun fetchReleases(): Result<List<ChangelogRelease>> =
        withContext(Dispatchers.IO) {
            requestReleases()
        }

    private fun requestReleases(): Result<List<ChangelogRelease>> {
        val repository = BuildConfig.KIRINYT_UPDATE_REPOSITORY.trim()
        if (repository.isBlank()) {
            return cachedReleasesOrFailure(
                IllegalStateException("KirinYT update repository is not configured")
            )
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = URL(
                "https://api.github.com/repos/" + repository + "/releases?per_page=" + RELEASE_PAGE_SIZE
            ).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "KirinYT-Android")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.connectTimeout = CONNECTION_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS

            val responseCode = connection.responseCode
            if (responseCode !in HttpURLConnection.HTTP_OK..299) {
                val details = connection.errorStream
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?.replace(Regex("\\s+"), " ")
                    ?.take(MAX_ERROR_DETAILS_LENGTH)

                val error = IOException(buildString {
                    append("GitHub Releases request failed (HTTP ")
                    append(responseCode)
                    append(")")
                    if (!details.isNullOrBlank()) {
                        append(": ")
                        append(details)
                    }
                })
                cachedReleasesOrFailure(error)
            } else {
                val responseBody = connection.inputStream
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val releases = ChangelogReleaseParser.parse(responseBody)

                cache.edit()
                    .putString(CACHE_RELEASES_KEY, responseBody)
                    .apply()

                Result.success(releases)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            cachedReleasesOrFailure(error)
        } finally {
            connection?.disconnect()
        }
    }

    private fun cachedReleasesOrFailure(error: Throwable): Result<List<ChangelogRelease>> {
        val cachedJson = cache.getString(CACHE_RELEASES_KEY, null)
        if (!cachedJson.isNullOrBlank()) {
            val cachedReleases = runCatching {
                ChangelogReleaseParser.parse(cachedJson)
            }.getOrNull()

            if (cachedReleases != null) {
                Log.w(TAG, "GitHub Releases request failed; using cached release history", error)
                return Result.success(cachedReleases)
            }
        }

        Log.e(TAG, "Unable to load GitHub releases", error)
        return Result.failure(error)
    }

    private companion object {
        const val TAG = "ChangelogRepository"
        const val CACHE_PREFERENCES = "kirinyt_changelog_cache"
        const val CACHE_RELEASES_KEY = "github_releases_json"
        const val RELEASE_PAGE_SIZE = 100
        const val CONNECTION_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
        const val MAX_ERROR_DETAILS_LENGTH = 240
    }
}

/** Parses the public GitHub Releases payload independently from network access. */
internal object ChangelogReleaseParser {
    private val releaseListType = object : TypeToken<List<ChangelogRelease>>() {}.type

    private val gson = GsonBuilder()
        .registerTypeAdapter(
            Date::class.java,
            JsonDeserializer<Date> { json, _, _ ->
                if (json == null || json.isJsonNull) {
                    null
                } else {
                    try {
                        parseApiDate(json.asString)
                    } catch (_: Exception) {
                        throw JsonParseException("Invalid GitHub release date: " + json.asString)
                    }
                }
            }
        )
        .create()

    private fun parseApiDate(value: String): Date {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX"
        )
        patterns.forEach { pattern ->
            val formatter = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            try {
                formatter.parse(value)?.let { return it }
            } catch (_: ParseException) {
                // Try the next supported ISO-8601 precision.
            }
        }
        throw ParseException("Unsupported GitHub release date: " + value, 0)
    }

    fun parse(json: String): List<ChangelogRelease> {
        val payload = JsonParser.parseString(json)
        if (!payload.isJsonArray) {
            throw IOException("GitHub Releases response was not a JSON array")
        }

        return gson.fromJson<List<ChangelogRelease>>(payload, releaseListType)
            .orEmpty()
            .asSequence()
            .filterNot { it.draft }
            .filter { it.tag_name.isNotBlank() }
            .sortedByDescending { it.releaseDate.time }
            .toList()
    }
}
