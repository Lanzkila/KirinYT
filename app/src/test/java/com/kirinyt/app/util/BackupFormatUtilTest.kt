package com.kirinyt.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class BackupFormatUtilTest {
    private val payload = """{"app":"KirinYT_backup","backup_schema_version":1}"""

    @Test
    fun kytFormatRoundTripsCompressedJson() {
        val encoded = BackupFormatUtil.encode(payload, "kyt")
        assertTrue(String(encoded, 0, 6, StandardCharsets.UTF_8).startsWith("KYT1"))
        assertEquals(payload, BackupFormatUtil.decode(ByteArrayInputStream(encoded)))
    }

    @Test
    fun textFormatRoundTripsRestorableJson() {
        val encoded = BackupFormatUtil.encode(payload, "txt")
        assertTrue(String(encoded, StandardCharsets.UTF_8).startsWith("KirinYT Text Backup"))
        assertEquals(payload, BackupFormatUtil.decode(ByteArrayInputStream(encoded)))
    }

    @Test
    fun legacyJsonRemainsRestorable() {
        val encoded = BackupFormatUtil.encode(payload, "json")
        assertEquals(payload, BackupFormatUtil.decode(ByteArrayInputStream(encoded)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unsupportedFormatIsRejected() {
        BackupFormatUtil.encode(payload, "zip")
    }
}
