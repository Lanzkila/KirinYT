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

    /** The user-facing version always uses MAJOR.MINOR.PATCH. */
    val displayVersion: String
        get() {
            val match = VERSION_TAG.matchEntire(tag_name) ?: return tag_name.removePrefix("v")
            return "${match.groupValues[1]}.${match.groupValues[2]}.${match.groupValues[3]}"
        }

    /** Historical build suffix, displayed separately from the three-part version. */
    val legacyBuildNumber: Int?
        get() = VERSION_TAG.matchEntire(tag_name)?.groupValues?.get(4)?.toIntOrNull()?.takeIf { it > 0 }

    /** Distinguishes old numbered builds without creating a fourth version component. */
    val dropdownLabel: String
        get() = legacyBuildNumber?.let { "$displayVersion · Build $it" } ?: displayVersion

    private companion object {
        val VERSION_TAG = Regex("""^v?(\d+)\.(\d+)\.(\d+)(?:\.(\d+))?(?:-[0-9A-Za-z.-]+)?$""")
    }
}

data class ChangelogReleaseAsset(
    @SerializedName("name")
    val name: String,
    @SerializedName("browser_download_url")
    val browser_download_url: String,
    @SerializedName("size")
    val size: Long
)
