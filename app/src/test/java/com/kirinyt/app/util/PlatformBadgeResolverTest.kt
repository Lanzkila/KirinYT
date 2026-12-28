package com.kirinyt.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlatformBadgeResolverTest {

    @Test
    fun resolvesYoutubeMainAndShortDomains() {
        assertEquals("YouTube", PlatformBadgeResolver.resolve("https://www.youtube.com/watch?v=123")?.name)
        assertEquals("YouTube", PlatformBadgeResolver.resolve("https://youtu.be/123")?.name)
    }

    @Test
    fun resolvesMobileAndNestedPlatformSubdomains() {
        assertEquals("TikTok", PlatformBadgeResolver.resolve("https://vm.tiktok.com/abc")?.name)
        assertEquals("Instagram", PlatformBadgeResolver.resolve("https://www.instagram.com/reel/abc")?.name)
    }

    @Test
    fun resolvesPlatformAliases() {
        assertEquals("X", PlatformBadgeResolver.resolve("https://twitter.com/user/status/123")?.name)
        assertEquals("Facebook", PlatformBadgeResolver.resolve("https://fb.watch/abc")?.name)
    }

    @Test
    fun supportsUrlsWithoutExplicitScheme() {
        assertEquals("YouTube", PlatformBadgeResolver.resolve("youtu.be/123")?.name)
    }

    @Test
    fun rejectsLookalikeDomains() {
        assertNull(PlatformBadgeResolver.resolve("https://youtube.com.example.org/watch?v=123"))
        assertNull(PlatformBadgeResolver.resolve("https://notyoutube.com/watch?v=123"))
    }

    @Test
    fun hidesBadgeForUnknownOrInvalidUrls() {
        assertNull(PlatformBadgeResolver.resolve("https://example.org/video"))
        assertNull(PlatformBadgeResolver.resolve("not a valid url"))
        assertNull(PlatformBadgeResolver.resolve(null))
    }
}
