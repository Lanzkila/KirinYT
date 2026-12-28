package com.kirinyt.app.core.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class StreamProcessExtractorTest {

    @Test
    fun decodesUtf8MetadataWithoutMojibake() {
        val expectedLine = "[MetadataParser] Changed title to: ラブライブ！虹ヶ咲学園スクールアイドル同好会 🎤"
        val output = "$expectedLine\n"
        val buffer = StringBuffer()
        val capturedLines = mutableListOf<String>()

        val extractor = StreamProcessExtractor(
            buffer,
            ByteArrayInputStream(output.toByteArray(StandardCharsets.UTF_8))
        ) { _, _, line ->
            capturedLines.add(line)
        }

        extractor.join(2_000)

        assertFalse("Stream reader should finish", extractor.isAlive)
        assertEquals(listOf(expectedLine), capturedLines)
        assertEquals(output, buffer.toString())
    }

    @Test
    fun flushesFinalUtf8LineWithoutTrailingNewline() {
        val expectedLine = "字幕と日本語のタイトル"
        val buffer = StringBuffer()
        val capturedLines = mutableListOf<String>()

        val extractor = StreamProcessExtractor(
            buffer,
            ByteArrayInputStream(expectedLine.toByteArray(StandardCharsets.UTF_8))
        ) { _, _, line ->
            capturedLines.add(line)
        }

        extractor.join(2_000)

        assertFalse("Stream reader should finish", extractor.isAlive)
        assertEquals(listOf(expectedLine), capturedLines)
        assertEquals("$expectedLine\n", buffer.toString())
    }
}
