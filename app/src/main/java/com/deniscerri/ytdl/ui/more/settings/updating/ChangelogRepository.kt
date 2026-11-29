package com.kirinyt.app.ui.more.settings.updating

import android.util.Log
import com.kirinyt.app.BuildConfig
import com.kirinyt.app.database.models.GithubRelease
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Release-history data source used only by the Settings Changelog screen.
 * It is deliberately separate from UpdateUtil so app-update popup behavior
 * and version selection remain untouched.
 */
class ChangelogRepository {
    suspend fun fetchReleases(): Result<List<GithubRelease>> =
        withContext(Dispatchers.IO) {
            requestReleases()
        }

    private fun requestReleases(): Result<List<GithubRelease>> {
        val repository = BuildConfig.KIRINYT_UPDATE_REPOSITORY.trim()
        if (repository.isBlank()) {
            return Result.failure(
                IllegalStateException("KirinYT update repository is not configured")
            )
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = URL(
                "https://api.github.com/repos/$repository/releases?per_page=100"
            ).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val details = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    ?.replace(Regex("\\s+"), " ")
                    ?.take(240)
                val message = buildString {
                    append("GitHub Releases request failed (HTTP ")
                    append(responseCode)
                    append(")")
                    if (!details.isNullOrBlank()) {
                        append(": ")
                        append(details)
                    }
                }
                Result.failure(IOException(message))
            } else {
                val type = object : TypeToken<List<GithubRelease>>() {}.type
                val releases = connection.inputStream.bufferedReader().use { reader ->
                    Gson().fromJson<List<GithubRelease>>(reader, type) ?: emptyList()
                }
                Result.success(
                    releases
                        .filterNot { it.draft }
                        .sortedByDescending { it.published_at.time }
                )
            }
        } catch (error: Exception) {
            Log.e("ChangelogRepository", "Unable to load GitHub releases", error)
            Result.failure(error)
        } finally {
            connection?.disconnect()
        }
    }
}
