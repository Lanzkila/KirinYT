package com.kirinyt.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStyleTest {
    @Test
    fun allEightPlayerStylesHaveUniqueKeys() {
        assertEquals(8, PlayerStyle.entries.size)
        assertEquals(8, PlayerStyle.entries.map(PlayerStyle::key).distinct().size)
    }

    @Test
    fun unknownStyleFallsBackToStoryboard() {
        assertEquals(PlayerStyle.STORYBOARD, PlayerStyle.fromKey("not-a-style"))
        assertEquals(PlayerStyle.STORYBOARD, PlayerStyle.fromKey(null))
    }

    @Test
    fun progressIsBoundedAndHandlesLiveMedia() {
        assertEquals(0f, playerProgress(50L, 0L))
        assertEquals(0f, playerProgress(-10L, 100L))
        assertEquals(1f, playerProgress(150L, 100L))
        assertTrue(playerProgress(25L, 100L) in 0f..1f)
    }

    @Test
    fun timeFormattingSupportsLongMedia() {
        assertEquals("00:00", formatPlayerTime(0L))
        assertEquals("01:05", formatPlayerTime(65_000L))
        assertEquals("1:01:01", formatPlayerTime(3_661_000L))
    }
}
