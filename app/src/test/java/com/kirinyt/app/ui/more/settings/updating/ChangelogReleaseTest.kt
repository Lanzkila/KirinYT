package com.kirinyt.app.ui.more.settings.updating

import org.junit.Assert.assertEquals
import org.junit.Test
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

    private fun release(
        publishedAt: Date?,
        createdAt: Date?
    ) = ChangelogRelease(
        html_url = "https://github.com/Lanzkila/KirinYT/releases/tag/v1.9.6",
        tag_name = "v1.9.6",
        body = null,
        published_at = publishedAt,
        created_at = createdAt,
        assets = emptyList()
    )
}
