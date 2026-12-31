package com.kirinyt.app.ui.more.settings.updating

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Date

class ChangelogReleaseTest {

    @Test
    fun releaseDatePrefersPublishedDate() {
        val createdAt = Date(1_700_000_000_000L)
        val publishedAt = Date(1_700_100_000_000L)
        val release = release(
            publishedAt = publishedAt,
            createdAt = createdAt
        )

        assertEquals(publishedAt, release.releaseDate)
    }

    @Test
    fun releaseDateFallsBackToCreatedDate() {
        val createdAt = Date(1_700_000_000_000L)
        val release = release(
            publishedAt = null,
            createdAt = createdAt
        )

        assertEquals(createdAt, release.releaseDate)
    }

    @Test
    fun releaseDateUsesEpochWhenApiOmitsBothDates() {
        val release = release(
            publishedAt = null,
            createdAt = null
        )

        assertEquals(Date(0), release.releaseDate)
    }

    @Test
    fun displayVersionUsesThreeNumericComponentsForLegacyBuildTags() {
        val release = release(null, null, "v1.9.7.3")

        assertEquals("1.9.7", release.displayVersion)
        assertEquals(3, release.legacyBuildNumber)
        assertEquals("1.9.7 · Build 3", release.dropdownLabel)
    }

    @Test
    fun displayVersionStripsLegacyBetaSuffix() {
        val release = release(null, null, "v1.9.5.9-beta")

        assertEquals("1.9.5", release.displayVersion)
        assertEquals("1.9.5 · Build 9", release.dropdownLabel)
    }

    @Test
    fun displayVersionKeepsThreePartStableTags() {
        val release = release(null, null, "v1.2.3")

        assertEquals("1.2.3", release.displayVersion)
        assertEquals("1.2.3", release.dropdownLabel)
    }

    @Test
    fun parsesGithubPreReleaseWithNullNotesAndLargeApkAsset() {
        val releases = ChangelogReleaseParser.parse(
            """
            [
              {
                "html_url": "https://github.com/Lanzkila/KirinYT/releases/tag/v1.9.8",
                "tag_name": "v1.9.8",
                "body": null,
                "published_at": "2026-12-31T05:57:36Z",
                "created_at": "2026-12-31T05:48:23Z",
                "assets": [
                  {
                    "name": "KirinYT-1.9.8-universal-release.apk",
                    "browser_download_url": "https://github.com/Lanzkila/KirinYT/releases/download/v1.9.8/KirinYT-1.9.8-universal-release.apk",
                    "size": 229029947
                  }
                ],
                "prerelease": true,
                "draft": false
              }
            ]
            """.trimIndent()
        )

        assertEquals(1, releases.size)
        val release = releases.single()
        assertEquals("v1.9.8", release.tag_name)
        assertEquals(Date.from(Instant.parse("2026-12-31T05:57:36Z")), release.releaseDate)
        assertNull(release.body)
        assertTrue(release.prerelease)
        assertEquals(1, release.assets?.size ?: 0)
        assertEquals(229029947L, release.assets?.single()?.size ?: -1L)
    }

    @Test
    fun parserRejectsNonArrayGithubErrorPayload() {
        val error = runCatching {
            ChangelogReleaseParser.parse("""{"message":"API rate limit exceeded"}""")
        }.exceptionOrNull()

        assertEquals(true, error is java.io.IOException)
    }

    private fun release(
        publishedAt: Date?,
        createdAt: Date?,
        tagName: String = "v1.9.6"
    ) = ChangelogRelease(
        html_url = "https://github.com/Lanzkila/KirinYT/releases/tag/$tagName",
        tag_name = tagName,
        body = null,
        published_at = publishedAt,
        created_at = createdAt,
        assets = emptyList()
    )
}
