package com.kirinyt.app

import android.util.Log
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kirinyt.app.core.RuntimeManager
import com.kirinyt.app.core.models.YTDLRequest
import org.json.JSONObject
import org.junit.Assert.assertTrue
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Network diagnostics for the yt-dlp runtime shipped with KirinYT.
 *
 * Individual website failures are logged rather than failing the whole CI job because
 * public endpoints can require cookies, be geo-restricted, or block hosted runner IPs.
 */
@RunWith(AndroidJUnit4::class)
class YTDLPPlatformSmokeTest {

    @Before
    fun initializeRuntime() {
        // App.onCreate initializes libraries asynchronously. Instrumentation can begin
        // before that background task has completed, so initialize explicitly here.
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        Log.i(TAG, "RUNTIME_INIT_BEGIN")
        RuntimeManager.initForPlatformSmokeTest(context)
        RuntimeManager.assertInit()
        Log.i(TAG, "RUNTIME_INIT_DONE python=${RuntimeManager.pythonLocation.isAvailable} aria2=${RuntimeManager.aria2Location.isAvailable}")
    }

    @Test
    fun bundledRuntimeHasTheExpectedPlatformExtractors() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val versionRequest = YTDLRequest(emptyList())
            .addOption("--version")
        val version = executeWithTimeout(versionRequest, timeoutSeconds = 30).out.trim()

        val listRequest = YTDLRequest(emptyList())
            .addOption("--list-extractors")
            .addOption("--no-warnings")
        val output = executeWithTimeout(listRequest, timeoutSeconds = 30).out
        val extractors = output.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        val expectedPlatforms = listOf(
            "Youtube",
            "Instagram",
            "BiliBili",
            "TikTok",
            "Twitter",
            "Facebook",
            "Twitch",
            "Vimeo",
            "Soundcloud",
            "Reddit"
        )
        val missing = expectedPlatforms.filterNot { expected ->
            extractors.any { it.contains(expected, ignoreCase = true) }
        }

        Log.i(TAG, "YT-DLP_VERSION=$version")
        Log.i(TAG, "EXTRACTOR_COUNT=${extractors.size}")
        Log.i(TAG, "EXPECTED_PLATFORMS=${expectedPlatforms.joinToString(",")}")
        Log.i(TAG, "MISSING_EXTRACTORS=${missing.joinToString(",")}")

        assertTrue("yt-dlp returned an unexpectedly small extractor list: ${extractors.size}", extractors.size > 500)
        assertTrue("Missing expected platform extractors: ${missing.joinToString(", ")}", missing.isEmpty())
        assertTrue("Runtime context is not KirinYT", context.packageName == "com.kirinyt.app")
    }

    @Test
    fun probesPublicMediaPagesAcrossMajorPlatforms() {
        val samples = listOf(
            Sample("YouTube", "https://www.youtube.com/watch?v=BaW_jenozKc"),
            Sample("Bilibili", "https://www.bilibili.com/video/BV13x41117TL"),
            Sample("Instagram", "https://www.instagram.com/reel/Chunk8-jurw/"),
            Sample("TikTok", "https://www.tiktok.com/@leenabhushan/video/6748451240264420610"),
            Sample("X", "https://twitter.com/starwars/status/665052190608723968"),
            Sample("Facebook", "https://www.facebook.com/WatchESLOne/videos/359649331226507/"),
            Sample("Twitch", "https://www.twitch.tv/videos/635475444"),
            Sample("Vimeo", "https://vimeo.com/160743502/abd0e13fb4"),
            Sample("SoundCloud", "https://soundcloud.com/jaimemf/youtube-dl-test-video-a-y-baw/s-8Pjrp"),
            Sample("Reddit", "https://www.reddit.com/r/videos/comments/6rrwyj/that_small_heart_attack/")
        )

        var passed = 0
        val summary = mutableListOf<String>()

        samples.forEach { sample ->
            val request = YTDLRequest(sample.url)
                .addOption("--dump-single-json")
                .addOption("--skip-download")
                .addOption("--no-playlist")
                .addOption("--no-warnings")
                .addOption("--quiet")
                .addOption("--socket-timeout", 15)
                .addOption("--retries", 0)
                .addOption("--extractor-retries", 0)

            Log.i(TAG, "PROBE_BEGIN platform=${sample.name}")
            try {
                val result = executeWithTimeout(request, timeoutSeconds = 20)
                val jsonLine = result.out.lineSequence()
                    .map { it.trim() }
                    .lastOrNull { it.startsWith("{") && it.endsWith("}") }
                    ?: throw IllegalStateException("yt-dlp did not return a JSON media result")

                val info = JSONObject(jsonLine)
                val extractor = info.optString("extractor_key", info.optString("extractor", "unknown"))
                val mediaId = info.optString("id", "unknown")
                passed += 1
                summary += "${sample.name}=PASS($extractor/$mediaId)"
                Log.i(TAG, "PROBE_PASS platform=${sample.name} extractor=$extractor id=$mediaId")
            } catch (error: Exception) {
                val reason = (error.message ?: error.javaClass.simpleName)
                    .replace('\n', ' ')
                    .take(500)
                summary += "${sample.name}=FAIL($reason)"
                Log.w(TAG, "PROBE_FAIL platform=${sample.name} reason=$reason")
            }
        }

        Log.i(TAG, "PROBE_SUMMARY passed=$passed total=${samples.size}")
        summary.forEach { Log.i(TAG, it) }

        // This is a diagnostic probe, not a certification of every website.
        // Keep CI green when external sites block the hosted runner or require login.
        assertTrue("No platform sample could be extracted; inspect KirinYTPlatformSmoke logs", passed > 0)
    }

    @Test
    fun comparesRealTransfersUsingAria2AndNativeHttp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val samples = listOf(
            Sample("YouTube", "https://www.youtube.com/watch?v=BaW_jenozKc"),
            Sample("Instagram", "https://www.instagram.com/reel/Chunk8-jurw/"),
            Sample("TikTok", "https://www.tiktok.com/@leenabhushan/video/6748451240264420610")
        )
        val modes = listOf(
            "aria2" to "libaria2c.so",
            "native" to "http,https:native"
        )

        samples.forEach { sample ->
            modes.forEach { mode ->
                val outputDir = File(
                    context.cacheDir,
                    "platform-smoke/${sample.name.lowercase()}/${mode.first}"
                )
                outputDir.deleteRecursively()
                outputDir.mkdirs()

                val request = YTDLRequest(sample.url)
                    .addOption("--downloader", mode.second)
                    .addOption("-f", "worst")
                    .addOption("--no-part")
                    .addOption("--no-playlist")
                    .addOption("--no-warnings")
                    .addOption("--quiet")
                    .addOption("--socket-timeout", 20)
                    .addOption("--retries", 0)
                    .addOption("--fragment-retries", 0)
                    .addOption("-P", outputDir.absolutePath)
                    .addOption("-o", "%(id)s.%(ext)s")

                Log.i(TAG, "TRANSFER_BEGIN platform=${sample.name} downloader=${mode.first}")
                try {
                    val result = executeWithTimeout(request, timeoutSeconds = 30)
                    val downloadedFile = outputDir.walkTopDown()
                        .firstOrNull { it.isFile && it.length() > 0L }

                    if (downloadedFile != null) {
                        Log.i(
                            TAG,
                            "TRANSFER_PASS platform=${sample.name} downloader=${mode.first} " +
                                "bytes=${downloadedFile.length()} file=${downloadedFile.name}"
                        )
                    } else {
                        val reason = (result.err.ifBlank { result.out })
                            .replace('\n', ' ')
                            .take(500)
                        Log.w(
                            TAG,
                            "TRANSFER_FAIL platform=${sample.name} downloader=${mode.first} reason=$reason"
                        )
                    }
                } catch (error: Exception) {
                    val reason = (error.message ?: error.javaClass.simpleName)
                        .replace('\n', ' ')
                        .take(500)
                    Log.w(
                        TAG,
                        "TRANSFER_FAIL platform=${sample.name} downloader=${mode.first} reason=$reason"
                    )
                } finally {
                    outputDir.deleteRecursively()
                }
            }
        }
    }

    private fun executeWithTimeout(
        request: YTDLRequest,
        timeoutSeconds: Long
    ): com.kirinyt.app.core.models.ExecuteResponse {
        val processId = "platform-smoke-${UUID.randomUUID()}"
        val future = commandExecutor.submit<com.kirinyt.app.core.models.ExecuteResponse> {
            RuntimeManager.execute(
                request,
                processId = processId,
                usingCacheDir = false
            )
        }

        return try {
            future.get(timeoutSeconds, TimeUnit.SECONDS)
        } catch (timeout: TimeoutException) {
            val process = RuntimeManager.idProcessMap[processId]
            RuntimeManager.destroyProcessById(processId)
            process?.destroyForcibly()
            future.cancel(true)
            Log.e(TAG, "COMMAND_TIMEOUT seconds=$timeoutSeconds")
            throw IllegalStateException("yt-dlp command exceeded ${timeoutSeconds}s and was terminated", timeout)
        } catch (error: ExecutionException) {
            val cause = error.cause
            if (cause is Exception) throw cause
            throw error
        }
    }

    private data class Sample(
        val name: String,
        val url: String
    )

    companion object {
        private const val TAG = "KirinYTPlatformSmoke"
        private val commandExecutor = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "KirinYT-platform-smoke").apply { isDaemon = true }
        }
    }
}
