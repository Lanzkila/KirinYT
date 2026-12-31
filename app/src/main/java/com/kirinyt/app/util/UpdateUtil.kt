package com.kirinyt.app.util

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.preference.PreferenceManager
import com.kirinyt.app.BuildConfig
import com.kirinyt.app.R
import com.kirinyt.app.core.RuntimeManager
import com.kirinyt.app.core.models.YTDLRequest
import com.kirinyt.app.core.packages.PackageBase.Companion.sharedClient
import com.kirinyt.app.database.models.GithubRelease
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException


class UpdateUtil(var context: Context) {
    private val tag = "UpdateUtil"
    private val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    private val channelMap = mapOf(
        Pair<String, RuntimeManager.UpdateChannel>("stable", RuntimeManager.UpdateChannel.STABLE),
        Pair<String, RuntimeManager.UpdateChannel>("nightly", RuntimeManager.UpdateChannel.NIGHTLY),
        Pair<String, RuntimeManager.UpdateChannel>("master", RuntimeManager.UpdateChannel.MASTER)
    )

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun tryGetNewVersion(): Result<GithubRelease> {
        return try {
            val skippedVersions = sharedPreferences.getString("skip_updates", "")
                ?.split(",")
                ?.distinct()
                .orEmpty()
            val releases = getGithubReleases()

            if (releases.isEmpty()) {
                return Result.failure(Error(context.getString(R.string.network_error)))
            }

            val selectedRelease = UpdateReleaseSelector.findUpdate(
                releases = releases,
                currentVersion = BuildConfig.VERSION_NAME,
                includePrereleases = sharedPreferences.getBoolean("update_beta", false)
            )

            if (selectedRelease == null || skippedVersions.contains(selectedRelease.tag_name)) {
                Result.failure(Error(context.getString(R.string.you_are_in_latest_version)))
            } else {
                Result.success(selectedRelease)
            }
        } catch (error: Exception) {
            Log.e(tag, "Unable to check for app updates", error)
            Result.failure(error)
        }
    }

    fun getGithubReleases(): List<GithubRelease> {
        val repository = BuildConfig.KIRINYT_UPDATE_REPOSITORY.trim()
        if (repository.isBlank()) {
            Log.w(tag, "KirinYT update repository is not configured")
            return emptyList()
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = URL(
                "https://api.github.com/repos/$repository/releases?per_page=100"
            ).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "KirinYT-Android")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000

            val responseCode = connection.responseCode
            if (responseCode !in HttpURLConnection.HTTP_OK..299) {
                Log.e(tag, "GitHub Releases request failed (HTTP $responseCode)")
                emptyList()
            } else {
                val releaseType = object : TypeToken<List<GithubRelease>>() {}.type
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    Gson().fromJson<List<GithubRelease>>(reader, releaseType).orEmpty()
                }
            }
        } catch (error: Exception) {
            Log.e(tag, "Unable to fetch GitHub Releases", error)
            emptyList()
        } finally {
            connection?.disconnect()
        }
    }

    data class YTDLPUpdateResponse (
        val status: YTDLPUpdateStatus,
        val message: String = ""
    )

    enum class YTDLPUpdateStatus {
        DONE, ALREADY_UP_TO_DATE, PROCESSING, ERROR
    }

    suspend fun updateYTDL(c: String? = null) : YTDLPUpdateResponse =
        withContext(Dispatchers.IO){
            val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
            if (updatingYTDL) {
                return@withContext YTDLPUpdateResponse(YTDLPUpdateStatus.PROCESSING)
            }

            updatingYTDL = true

            try {
                val channel = if (c.isNullOrBlank()) sharedPreferences.getString("ytdlp_source", "stable") else c

                when(channel) {
                    "stable", "nightly", "master" -> {
                        val res = RuntimeManager.getInstance().updateYTDL(context, channelMap[channel]!!)
                        if (res != RuntimeManager.UpdateStatus.DONE) {
                            YTDLPUpdateResponse(YTDLPUpdateStatus.ALREADY_UP_TO_DATE)
                        }else {
                            val version = RuntimeManager.getInstance().version(context)
                            YTDLPUpdateResponse(YTDLPUpdateStatus.DONE, "Updated yt-dlp to ${channel}@${version}")
                        }
                    }
                    else -> {
                        val request = YTDLRequest(emptyList())
                        request.addOption("--update-to", "$channel")

                        val res = RuntimeManager.getInstance().execute(request)
                        val out = res.out.lines().last { it.isNotBlank() }

                        when {
                            out.contains("ERROR") -> YTDLPUpdateResponse(YTDLPUpdateStatus.ERROR, out)
                            out.contains("yt-dlp is up to date") -> YTDLPUpdateResponse(YTDLPUpdateStatus.ALREADY_UP_TO_DATE, out)
                            else -> YTDLPUpdateResponse(YTDLPUpdateStatus.DONE, out)
                        }
                    }
                }
            } finally {
                updatingYTDL = false
            }
        }

    @SuppressLint("Range", "UnspecifiedRegisterReceiverFlag")
    suspend fun downloadReleaseApk(release: GithubRelease, onProgress: (Long) -> Unit) : Result<File> {
        return withContext(Dispatchers.IO) {
            try {
                val releaseVersion = release.assets.firstOrNull {
                    it.name.contains(Build.SUPPORTED_ABIS[0])
                    && !it.name.contains("foss")
                    && !it.name.contains("izzy")
                }!!
                File(FileUtil.getDefaultApksPath()).mkdirs()
                val tempApk = File(FileUtil.getDefaultApksPath(), "${releaseVersion.browser_download_url.split("/").last()}")

                //download
                val request = Request.Builder()
                    .url(releaseVersion.browser_download_url)
                    .build()

                val response = sharedClient.newCall(request).execute()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Throwable(response.body.string()))
                }

                val body = response.body
                val totalBytes = body.contentLength()
                var bytesDownloaded = 0L

                body.byteStream().use { inputStream ->
                    tempApk.outputStream().use { outputStream ->
                        val buffer = ByteArray(8192) // 8KB buffer
                        var bytesRead: Int

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            if (!isActive) throw CancellationException("Download cancelled by user")

                            outputStream.write(buffer, 0, bytesRead)
                            bytesDownloaded += bytesRead

                            // Calculate percentage
                            val progress = ((bytesDownloaded * 100) / totalBytes)
                            onProgress(progress)
                        }
                    }
                }

                Result.success(tempApk)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    companion object {
        var updatingYTDL = false
        var updatingApp = false
    }
}

/**
 * Selects an application release using GitHub's prerelease metadata and numeric
 * version components. GitHub release titles are not a reliable channel flag:
 * a release such as v1.9.8 can be a Pre-release without containing "beta".
 */
internal object UpdateReleaseSelector {

    fun findUpdate(
        releases: List<GithubRelease>,
        currentVersion: String,
        includePrereleases: Boolean
    ): GithubRelease? {
        val current = parseVersion(currentVersion) ?: return null
        val candidates = releases.mapNotNull { release ->
            parseVersion(release.tag_name)?.let { ParsedRelease(release, it) }
        }
        if (candidates.isEmpty()) return null

        val stableRelease = candidates
            .filterNot { isPrerelease(it.release) }
            .maxWithOrNull(Comparator(::compareParsedReleases))
            ?.release
        val prerelease = candidates
            .filter { isPrerelease(it.release) }
            .maxWithOrNull(Comparator(::compareParsedReleases))
            ?.release

        fun isNewer(release: GithubRelease): Boolean {
            val version = parseVersion(release.tag_name) ?: return false
            return compareVersions(version, current) > 0
        }

        if (includePrereleases) {
            // Prefer a newer Stable release; otherwise offer the newest opted-in
            // Pre-release. This matches YTDLnis' update-channel behavior.
            return stableRelease?.takeIf(::isNewer)
                ?: prerelease?.takeIf(::isNewer)
        }

        // When leaving a beta build, allow returning to Stable even when its
        // numeric version is equal to or lower than the installed beta version.
        if (currentVersion.contains("beta", ignoreCase = true)) {
            return stableRelease
        }

        return stableRelease?.takeIf(::isNewer)
    }

    private data class ParsedRelease(
        val release: GithubRelease,
        val version: List<Int>
    )

    private fun isPrerelease(release: GithubRelease): Boolean =
        release.prerelease || release.tag_name.contains("beta", ignoreCase = true)

    private fun parseVersion(tag: String): List<Int>? {
        val numericVersion = tag.removePrefix("v").substringBefore("-")
        if (numericVersion.isBlank()) return null

        val components = numericVersion.split(".")
        if (components.isEmpty()) return null
        return components.map { component ->
            component.toIntOrNull() ?: return null
        }
    }

    private fun compareVersions(first: List<Int>, second: List<Int>): Int {
        for (index in 0 until maxOf(first.size, second.size)) {
            val difference = first.getOrElse(index) { 0 }
                .compareTo(second.getOrElse(index) { 0 })
            if (difference != 0) return difference
        }
        return 0
    }

    private fun compareParsedReleases(first: ParsedRelease, second: ParsedRelease): Int {
        val versionComparison = compareVersions(first.version, second.version)
        if (versionComparison != 0) return versionComparison

        val firstPublished = first.release.published_at.time
        val secondPublished = second.release.published_at.time
        return firstPublished.compareTo(secondPublished)
    }
}