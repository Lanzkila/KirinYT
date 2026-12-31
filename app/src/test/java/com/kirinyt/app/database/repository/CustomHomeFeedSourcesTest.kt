package com.kirinyt.app.database.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomHomeFeedSourcesTest {

    @Test
    fun parsesMultipleSourcesAndIgnoresBlankLines() {
        val sources = CustomHomeFeedSources.parse(
            "  https://www.youtube.com/@channelA/videos  \r\n\nhttps://www.youtube.com/playlist?list=PL123\n "
        )
        assertEquals(
            listOf(
                "https://www.youtube.com/@channelA/videos",
                "https://www.youtube.com/playlist?list=PL123"
            ),
            sources
        )
    }

    @Test
    fun keepsExistingSingleUrlPreferenceCompatible() {
        assertEquals(
            listOf("https://www.youtube.com/playlist?list=PL123"),
            CustomHomeFeedSources.parse("https://www.youtube.com/playlist?list=PL123")
        )
    }

    @Test
    fun removesExactDuplicateSourcesAndBuildsStableSignature() {
        val raw = "https://www.youtube.com/@channelA/videos\n\nhttps://www.youtube.com/@channelA/videos"
        assertEquals(listOf("https://www.youtube.com/@channelA/videos"), CustomHomeFeedSources.parse(raw))
        assertEquals("https://www.youtube.com/@channelA/videos", CustomHomeFeedSources.signature(raw))
    }

    @Test
    fun blankInputHasNoSources() {
        assertEquals(emptyList<String>(), CustomHomeFeedSources.parse(" \n  \r\n"))
        assertEquals("", CustomHomeFeedSources.signature(null))
    }
}
