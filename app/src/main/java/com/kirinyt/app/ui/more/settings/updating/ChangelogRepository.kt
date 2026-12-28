package com.kirinyt.app.ui.more.settings.updating

import android.util.Log
import com.kirinyt.app.BuildConfig
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException

/**
 * Release-history data source for Settings → Updating → Changelog.
 *
 * This source remains independent from UpdateUtil so loading the release
 * history cannot change the app-update notification or installation flow.
 */
class ChangelogRepository {

    suspend fun fetchReleases(): Result<List<ChangelogRelease>> =
        withContext(Dispatchers.IO) {
            requestReleases()
        }

    private fun requestReleases(): Result<List<ChangelogRelease>> {
        val repository = BuildConfig.KIRINYT_UPDATE_REPOSITORY.trim()
        if (repository.isBlank()) {
            return Result.failure(
                IllegalStateException("KirinYT update repository is not configured")
            )
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = URL(
                "https://api.github.com/repos/$repository/releases?per_page=$RELEASE_PAGE_SIZE"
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

                Result.failure(
                    IOException(buildString {
                        append("GitHub Releases request failed (HTTP ")
                        append(responseCode)
                        append(")")
                        if (!details.isNullOrBlank()) {
                            append(": ")
                            append(details)
                        }
                    })
                )
            } else {
                val listType = object : TypeToken<List<ChangelogRelease>>() {}.type
                val releases = connection.inputStream
                    .bufferedReader(Charsets.UTF_8)
                    .use { reader ->
                        Gson().fromJson<List<ChangelogRelease>>(reader, listType)
                    }.orEmpty()

                Result.success(
                    releases
                        .asSequence()
                        .filterNot { it.draft }
                        .filter { it.tag_name.isNotBlank() }
                        .sortedByDescending { it.releaseDate.time }
                        .toList()
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e(TAG, "Unable to load GitHub releases", error)
            Result.failure(error)
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val TAG = "ChangelogRepository"
        const val RELEASE_PAGE_SIZE = 100
        const val CONNECTION_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 10_000
        const val MAX_ERROR_DETAILS_LENGTH = 240
    }
}
