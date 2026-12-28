package com.kirinyt.app.ui.more.settings.updating

import com.google.gson.annotations.SerializedName
import java.util.Date

data class ChangelogRelease(
    @SerializedName("html_url")
    val html_url: String,
    @SerializedName("tag_name")
    val tag_name: String,
    @SerializedName("body")
    val body: String?,
    @SerializedName("published_at")
    val published_at: Date?,
    @SerializedName("created_at")
    val created_at: Date?,
    @SerializedName("assets")
    val assets: List<ChangelogReleaseAsset>?,
    @SerializedName("prerelease")
    val prerelease: Boolean = false,
    @SerializedName("draft")
    val draft: Boolean = false
) {
    val releaseDate: Date
        get() = published_at ?: created_at ?: Date(0)
}

data class ChangelogReleaseAsset(
    @SerializedName("name")
    val name: String,
    @SerializedName("browser_download_url")
    val browser_download_url: String,
    @SerializedName("size")
    val size: Long
)
