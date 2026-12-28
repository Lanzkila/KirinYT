package com.kirinyt.app.util.extractors.ytdlp

import java.net.URI
import java.util.Locale

/**
 * Download rules for Instagram media, including Reels, video posts and archived Live replay permalinks.
 *
 * Instagram media URLs are short-lived CDN URLs. Use yt-dlp's native HTTP downloader
 * instead of aria2c and refresh the extractor metadata when the download starts.
 */
internal object InstagramDownloadPolicy {
    const val NATIVE_HTTP_DOWNLOADER = "http,https:native"

    fun isInstagramDownload(videoUrl: String?, playlistUrl: String?): Boolean {
        return isInstagramUrl(videoUrl) || isInstagramUrl(playlistUrl)
    }

    fun isInstagramUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false

        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return false

        val host = uri.host?.lowercase(Locale.ROOT)?.removeSuffix(".") ?: return false
        return host == "instagram.com" ||
            host.endsWith(".instagram.com") ||
            host == "instagr.am" ||
            host.endsWith(".instagr.am")
    }
}
