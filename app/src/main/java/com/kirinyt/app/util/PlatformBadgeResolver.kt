package com.kirinyt.app.util

import java.net.URI
import java.util.Locale

data class PlatformBadge(
    val name: String,
    val backgroundColor: Int,
    val textColor: Int
)

/**
 * Resolves known source platforms from a media URL without trusting partial host matches.
 * Unknown domains intentionally return null so generic sites are not mislabeled.
 */
object PlatformBadgeResolver {
    private data class Platform(
        val badge: PlatformBadge,
        val domains: Set<String>
    )

    private val platforms = listOf(
        Platform(PlatformBadge("YouTube", 0xFFE62117.toInt(), 0xFFFFFFFF.toInt()), setOf("youtube.com", "youtu.be", "youtube-nocookie.com")),
        Platform(PlatformBadge("TikTok", 0xFF101010.toInt(), 0xFFFFFFFF.toInt()), setOf("tiktok.com", "tiktokv.com")),
        Platform(PlatformBadge("Instagram", 0xFFAF2D67.toInt(), 0xFFFFFFFF.toInt()), setOf("instagram.com", "instagr.am")),
        Platform(PlatformBadge("Facebook", 0xFF155DB5.toInt(), 0xFFFFFFFF.toInt()), setOf("facebook.com", "fb.com", "fb.watch")),
        Platform(PlatformBadge("X", 0xFF111111.toInt(), 0xFFFFFFFF.toInt()), setOf("x.com", "twitter.com", "t.co")),
        Platform(PlatformBadge("Twitch", 0xFF6A35B7.toInt(), 0xFFFFFFFF.toInt()), setOf("twitch.tv")),
        Platform(PlatformBadge("Reddit", 0xFFC43A12.toInt(), 0xFFFFFFFF.toInt()), setOf("reddit.com", "redd.it")),
        Platform(PlatformBadge("Spotify", 0xFF147A3B.toInt(), 0xFFFFFFFF.toInt()), setOf("spotify.com", "spotify.link")),
        Platform(PlatformBadge("SoundCloud", 0xFFB83D00.toInt(), 0xFFFFFFFF.toInt()), setOf("soundcloud.com")),
        Platform(PlatformBadge("Vimeo", 0xFF006B91.toInt(), 0xFFFFFFFF.toInt()), setOf("vimeo.com")),
        Platform(PlatformBadge("Dailymotion", 0xFF075AB5.toInt(), 0xFFFFFFFF.toInt()), setOf("dailymotion.com")),
        Platform(PlatformBadge("Pinterest", 0xFFC7172D.toInt(), 0xFFFFFFFF.toInt()), setOf("pinterest.com", "pin.it")),
        Platform(PlatformBadge("Bilibili", 0xFF006A8D.toInt(), 0xFFFFFFFF.toInt()), setOf("bilibili.com", "b23.tv")),
        Platform(PlatformBadge("Rumble", 0xFF39751F.toInt(), 0xFFFFFFFF.toInt()), setOf("rumble.com")),
        Platform(PlatformBadge("Odysee", 0xFFB3165B.toInt(), 0xFFFFFFFF.toInt()), setOf("odysee.com")),
        Platform(PlatformBadge("Kick", 0xFF53FC18.toInt(), 0xFF101010.toInt()), setOf("kick.com")),
        Platform(PlatformBadge("Threads", 0xFF161616.toInt(), 0xFFFFFFFF.toInt()), setOf("threads.net")),
        Platform(PlatformBadge("Snapchat", 0xFFFFFC00.toInt(), 0xFF101010.toInt()), setOf("snapchat.com", "snap.com")),
        Platform(PlatformBadge("LinkedIn", 0xFF0A66C2.toInt(), 0xFFFFFFFF.toInt()), setOf("linkedin.com")),
        Platform(PlatformBadge("VK", 0xFF0066CC.toInt(), 0xFFFFFFFF.toInt()), setOf("vk.com", "vkvideo.ru")),
        Platform(PlatformBadge("Niconico", 0xFFC73E78.toInt(), 0xFFFFFFFF.toInt()), setOf("nicovideo.jp", "nico.ms")),
        Platform(PlatformBadge("Tumblr", 0xFF35465C.toInt(), 0xFFFFFFFF.toInt()), setOf("tumblr.com"))
    )

    fun resolve(url: String?): PlatformBadge? {
        val host = extractHost(url) ?: return null
        return platforms.firstOrNull { platform ->
            platform.domains.any { domain -> host.isDomainOrSubdomain(domain) }
        }?.badge
    }

    private fun extractHost(rawUrl: String?): String? {
        val value = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val normalized = when {
            value.startsWith("//") -> "https:$value"
            value.contains("://") -> value
            else -> "https://$value"
        }

        return runCatching {
            URI(normalized).host
                ?.lowercase(Locale.ROOT)
                ?.trimEnd('.')
                ?.removePrefix("www.")
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun String.isDomainOrSubdomain(domain: String): Boolean =
        this == domain || endsWith(".$domain")
}
