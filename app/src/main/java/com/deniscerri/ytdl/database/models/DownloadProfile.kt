package com.kirinyt.app.database.models

import com.kirinyt.app.database.enums.DownloadType
import java.util.UUID

/**
 * Reusable, source-independent download settings.
 * Source-specific format IDs, cut ranges and crop coordinates are deliberately excluded.
 */
data class DownloadProfile(
    val id: String,
    val name: String,
    val type: DownloadType,
    val container: String,
    val downloadPath: String,
    val extraCommands: String,
    val customFileNameTemplate: String,
    val saveThumbnail: Boolean,
    val audioPreferences: AudioPreferences,
    val videoPreferences: VideoPreferences,
    val createdAt: Long
) {
    companion object {
        fun fromDownloadItem(name: String, item: DownloadItem): DownloadProfile {
            val audio = item.audioPreferences.copy(
                sponsorBlockFilters = ArrayList(item.audioPreferences.sponsorBlockFilters)
            )
            val video = item.videoPreferences.copy(
                sponsorBlockFilters = ArrayList(item.videoPreferences.sponsorBlockFilters),
                audioFormatIDs = arrayListOf(),
                cropValues = ""
            )

            return DownloadProfile(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                type = item.type,
                container = item.container,
                downloadPath = item.downloadPath,
                extraCommands = item.extraCommands,
                customFileNameTemplate = item.customFileNameTemplate,
                saveThumbnail = item.SaveThumb,
                audioPreferences = audio,
                videoPreferences = video,
                createdAt = System.currentTimeMillis()
            )
        }
    }

    fun applyTo(item: DownloadItem) {
        require(item.type == type) { "This profile is for a different download type." }

        item.container = if (type == DownloadType.video && videoPreferences.compatibilityMode) {
            "mp4"
        } else {
            container
        }
        if (downloadPath.isNotBlank()) item.downloadPath = downloadPath
        item.extraCommands = extraCommands
        item.customFileNameTemplate = customFileNameTemplate
        item.SaveThumb = saveThumbnail
        item.downloadSections = ""

        item.audioPreferences.apply {
            embedThumb = audioPreferences.embedThumb
            cropThumb = audioPreferences.cropThumb
            splitByChapters = audioPreferences.splitByChapters
            sponsorBlockFilters.clear()
            sponsorBlockFilters.addAll(audioPreferences.sponsorBlockFilters)
            bitrate = audioPreferences.bitrate
        }

        item.videoPreferences.apply {
            embedSubs = videoPreferences.embedSubs
            addChapters = videoPreferences.addChapters
            splitByChapters = videoPreferences.splitByChapters
            sponsorBlockFilters.clear()
            sponsorBlockFilters.addAll(videoPreferences.sponsorBlockFilters)
            writeSubs = videoPreferences.writeSubs
            writeAutoSubs = videoPreferences.writeAutoSubs
            subsLanguages = videoPreferences.subsLanguages
            removeAudio = videoPreferences.removeAudio
            alsoDownloadAsAudio = videoPreferences.alsoDownloadAsAudio
            recodeVideo = videoPreferences.recodeVideo
            liveFromStart = videoPreferences.liveFromStart
            waitForVideoMinutes = videoPreferences.waitForVideoMinutes
            compatibilityMode = videoPreferences.compatibilityMode
            embedThumbnail = videoPreferences.embedThumbnail
            cropValues = ""
        }
    }
}