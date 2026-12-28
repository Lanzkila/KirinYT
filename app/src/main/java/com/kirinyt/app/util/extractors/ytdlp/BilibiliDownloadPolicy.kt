package com.kirinyt.app.util.extractors.ytdlp

import java.net.URI
import java.util.Locale

/**
 * Download rules for Bilibili's CDN.
 *
 * Bilibili formats carry downloader_options.http_chunk_size. The native yt-dlp HTTP
 * downloader uses that value to issue bounded range requests; aria2c does not.
 */
internal object BilibiliDownloadPolicy {
    const val NATIVE_HTTP_DOWNLOADER = "http,https:native"

    fun isBilibiliDownload(videoUrl: String?, playlistUrl: String?): Boolean {
        return isBilibiliUrl(videoUrl) || isBilibiliUrl(playlistUrl)
    }

    fun isBilibiliUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false

        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return false

        val host = uri.host?.lowercase(Locale.ROOT)?.removeSuffix(".") ?: return false
        return host == "bilibili.com" || host.endsWith(".bilibili.com")
    }
}
