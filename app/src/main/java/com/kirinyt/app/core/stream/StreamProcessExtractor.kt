package com.kirinyt.app.core.stream

import android.util.Log
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern

internal class StreamProcessExtractor(
    private val buffer: StringBuffer,
    private val stream: InputStream,
    private val callback: ((Float, Long, String) -> Unit)?
) : Thread() {
    private val p = Pattern.compile("\\[download\\]\\s+(\\d+\\.\\d)% .* ETA (\\d+):(\\d+)")
    private val pAria2c = Pattern.compile("\\[#\\w{6}.*\\((\\d*\\.*\\d+)%\\).*?((\\d+)m)*((\\d+)s)*]")
    private val pFFmpeg = Pattern.compile("size=.*")
    private var progress = PERCENT
    private var eta = ETA

    init {
        start()
    }

    override fun run() {
        val currentLine = StringBuilder()

        try {
            // ProcessBuilder exposes process output as bytes. Decode UTF-8 explicitly so
            // Japanese, Chinese, emoji and other multibyte metadata survive intact.
            InputStreamReader(stream, StandardCharsets.UTF_8).use { reader ->
                while (true) {
                    val nextChar = reader.read()
                    if (nextChar == -1) break

                    val character = nextChar.toChar()
                    if (character == '\r' || character == '\n') {
                        if (currentLine.isNotEmpty()) {
                            emitLine(currentLine.toString(), persist = character == '\n')
                            currentLine.setLength(0)
                        }
                    } else {
                        currentLine.append(character)
                    }
                }
            }

            // Some tools finish their final status line without a trailing newline.
            if (currentLine.isNotEmpty()) {
                emitLine(currentLine.toString(), persist = true)
            }
        } catch (e: IOException) {
            Log.e(TAG, "failed to read stream", e)
        }
    }

    private fun emitLine(line: String, persist: Boolean) {
        processOutputLine(line)

        // Do not store rapid carriage-return progress updates in the permanent log.
        if (persist && buffer.length < MAX_BUFFER_LENGTH) {
            buffer.append(line).append('\n')
        }
    }

    private fun processOutputLine(line: String) {
        callback?.let { it(getProgress(line), getEta(line), line) }
    }

    private fun getProgress(line: String): Float {
        val matcher = p.matcher(line)
        if (matcher.find()) {
            return matcher.group(GROUP_PERCENT)!!.toFloat().also { progress = it }
        }

        val mAria2c = pAria2c.matcher(line)
        if (mAria2c.find()) {
            return mAria2c.group(1)!!.toFloat().also { progress = it }
        }

        val mFFmpeg = pFFmpeg.matcher(line)
        if (mFFmpeg.find()) {
            return 99f.also { progress = it }
        }

        return progress
    }

    private fun getEta(line: String): Long {
        val matcher = p.matcher(line)
        if (matcher.find()) return convertToSeconds(
            matcher.group(GROUP_MINUTES),
            matcher.group(GROUP_SECONDS)
        ).also { eta = it.toLong() }.toLong() else {
            val mAria2c = pAria2c.matcher(line)
            if (mAria2c.find()) return convertToSeconds(
                mAria2c.group(3),
                mAria2c.group(5)
            ).also { eta = it.toLong() }.toLong()
        }
        return eta
    }

    private fun convertToSeconds(minutes: String?, seconds: String?): Int {
        if (seconds == null) return 0 else if (minutes == null) return seconds.toInt()
        return minutes.toInt() * 60 + seconds.toInt()
    }

    companion object {
        private val TAG = StreamProcessExtractor::class.java.simpleName
        private const val MAX_BUFFER_LENGTH = 500_000
        private const val ETA: Long = -1
        private const val PERCENT = -1.0f
        private const val GROUP_PERCENT = 1
        private const val GROUP_MINUTES = 2
        private const val GROUP_SECONDS = 3
    }
}