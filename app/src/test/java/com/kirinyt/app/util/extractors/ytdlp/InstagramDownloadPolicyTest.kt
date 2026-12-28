package com.kirinyt.app.util.extractors.ytdlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramDownloadPolicyTest {

    @Test
    fun matchesInstagramReelsPostsAndLiveReplayHosts() {
        assertTrue(InstagramDownloadPolicy.isInstagramUrl("https://www.instagram.com/reel/DXg3EUrD_9n/"))
        assertTrue(InstagramDownloadPolicy.isInstagramUrl("https://instagram.com/p/ABC123/"))
        assertTrue(InstagramDownloadPolicy.isInstagramUrl("https://m.instagram.com/tv/ABC123/"))
        assertTrue(InstagramDownloadPolicy.isInstagramUrl("https://www.instagram.com/username/live/"))
    }

    @Test
    fun matchesInstagramSubdomainsAndShortLinks() {
        assertTrue(InstagramDownloadPolicy.isInstagramUrl("https://graph.instagram.com/media"))
        assertTrue(InstagramDownloadPolicy.isInstagramUrl("https://instagr.am/p/ABC123/"))
    }

    @Test
    fun rejectsLookalikeAndNonHttpDomains() {
        assertFalse(InstagramDownloadPolicy.isInstagramUrl("https://notinstagram.com/reel/ABC123/"))
        assertFalse(InstagramDownloadPolicy.isInstagramUrl("https://instagram.com.example.org/reel/ABC123/"))
        assertFalse(InstagramDownloadPolicy.isInstagramUrl("ftp://www.instagram.com/reel/ABC123/"))
        assertFalse(InstagramDownloadPolicy.isInstagramUrl("not a url"))
        assertFalse(InstagramDownloadPolicy.isInstagramUrl(null))
    }

    @Test
    fun detectsInstagramPlaylistUrlWhenItemUrlIsNotInstagram() {
        assertTrue(
            InstagramDownloadPolicy.isInstagramDownload(
                "https://example.org/media",
                "https://www.instagram.com/reel/DXg3EUrD_9n/"
            )
        )
    }

    @Test
    fun exposesNativeHttpOverrideForInstagram() {
        assertEquals("http,https:native", InstagramDownloadPolicy.NATIVE_HTTP_DOWNLOADER)
    }
}
