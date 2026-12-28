package com.kirinyt.app.util.extractors.ytdlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BilibiliDownloadPolicyTest {

    @Test
    fun matchesBilibiliRootAndNestedSubdomains() {
        assertTrue(BilibiliDownloadPolicy.isBilibiliUrl("https://www.bilibili.com/video/BV123"))
        assertTrue(BilibiliDownloadPolicy.isBilibiliUrl("https://m.bilibili.com/video/BV123"))
        assertTrue(BilibiliDownloadPolicy.isBilibiliUrl("http://bilibili.com/video/BV123?p=1"))
    }

    @Test
    fun rejectsLookalikeAndNonHttpDomains() {
        assertFalse(BilibiliDownloadPolicy.isBilibiliUrl("https://notbilibili.com/video/BV123"))
        assertFalse(BilibiliDownloadPolicy.isBilibiliUrl("https://bilibili.com.example.org/video/BV123"))
        assertFalse(BilibiliDownloadPolicy.isBilibiliUrl("ftp://www.bilibili.com/video/BV123"))
        assertFalse(BilibiliDownloadPolicy.isBilibiliUrl("not a url"))
        assertFalse(BilibiliDownloadPolicy.isBilibiliUrl(null))
    }

    @Test
    fun detectsBilibiliPlaylistUrlWhenItemUrlIsNotBilibili() {
        assertTrue(
            BilibiliDownloadPolicy.isBilibiliDownload(
                "https://example.org/entry",
                "https://www.bilibili.com/video/BV123"
            )
        )
    }

    @Test
    fun exposesNativeHttpOverrideForBilibili() {
        assertEquals("http,https:native", BilibiliDownloadPolicy.NATIVE_HTTP_DOWNLOADER)
    }
}
