package com.kirinyt.app.util

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * KirinYT backup containers:
 * - .json: UTF-8 JSON payload, compatible with older backups.
 * - .txt: readable UTF-8 header followed by the restorable JSON payload.
 * - .kyt: KYT1 signature followed by a GZIP-compressed UTF-8 JSON payload.
 *
 * KYT compression is not encryption.
 */
object BackupFormatUtil {
    private const val KYT_MAGIC = "KYT1\r\n"
    private const val TXT_HEADER = "KirinYT Text Backup\nFormat: 1\nPayload: JSON\n\n"
    private const val MAX_BACKUP_BYTES = 64 * 1024 * 1024

    fun fileExtension(format: String): String = when (format.lowercase()) {
        "json" -> "json"
        "txt" -> "txt"
        "kyt" -> "kyt"
        else -> throw IllegalArgumentException("Unsupported backup format: $format")
    }

    fun encode(jsonPayload: String, format: String): ByteArray {
        val payload = jsonPayload.toByteArray(StandardCharsets.UTF_8)
        require(payload.size <= MAX_BACKUP_BYTES) {
            "Backup data exceeds the supported size limit."
        }

        return when (format.lowercase()) {
            "json" -> payload
            "txt" -> (TXT_HEADER + jsonPayload).toByteArray(StandardCharsets.UTF_8)
            "kyt" -> ByteArrayOutputStream().use { output ->
                output.write(KYT_MAGIC.toByteArray(StandardCharsets.UTF_8))
                GZIPOutputStream(output).use { gzip ->
                    gzip.write(payload)
                }
                output.toByteArray()
            }
            else -> throw IllegalArgumentException("Unsupported backup format: $format")
        }
    }

    fun decode(input: InputStream): String {
        val bytes = readLimited(input, MAX_BACKUP_BYTES)
        val magic = KYT_MAGIC.toByteArray(StandardCharsets.UTF_8)

        if (bytes.size >= magic.size &&
            bytes.copyOfRange(0, magic.size).contentEquals(magic)
        ) {
            val compressed = ByteArrayInputStream(bytes, magic.size, bytes.size - magic.size)
            val restored = GZIPInputStream(compressed).use {
                readLimited(it, MAX_BACKUP_BYTES)
            }
            return String(restored, StandardCharsets.UTF_8)
        }

        val text = String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
        return if (text.startsWith(TXT_HEADER)) {
            text.substring(TXT_HEADER.length)
        } else {
            text
        }
    }

    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0

        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= limit) { "Backup file exceeds the supported size limit." }
            output.write(buffer, 0, count)
        }

        return output.toByteArray()
    }
}
