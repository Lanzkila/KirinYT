package com.kirinyt.app.util

import com.kirinyt.app.database.models.GithubRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class UpdateReleaseSelectorTest {

    @Test
    fun stableChannelIgnoresNewerGithubPrereleases() {
        val stable = release("v1.10.0")
        val prerelease = release("v1.11.0", prerelease = true)

        val selected = UpdateReleaseSelector.findUpdate(
            releases = listOf(prerelease, stable),
            currentVersion = "1.9.9",
            includePrereleases = false
        )

        assertEquals("v1.10.0", selected?.tag_name)
    }

    @Test
    fun betaOptInSelectsPrereleaseWhenStableIsNotNewer() {
        val stable = release("v1.10.0")
        val prerelease = release("v1.11.0", prerelease = true)

        val selected = UpdateReleaseSelector.findUpdate(
            releases = listOf(prerelease, stable),
            currentVersion = "1.10.0",
            includePrereleases = true
        )

        assertEquals("v1.11.0", selected?.tag_name)
    }

    @Test
    fun betaOptInRecognizesLegacyBetaTagWithoutGithubPrereleaseFlag() {
        val stable = release("v1.9.9")
        val legacyBeta = release("v1.10.0-beta", prerelease = false)

        val selected = UpdateReleaseSelector.findUpdate(
            releases = listOf(legacyBeta, stable),
            currentVersion = "1.9.9",
            includePrereleases = true
        )

        assertEquals("v1.10.0-beta", selected?.tag_name)
    }

    @Test
    fun stableChannelDoesNotOfferReleaseMarkedPrereleaseEvenWithoutBetaSuffix() {
        val stable = release("v1.9.9")
        val prerelease = release("v1.10.0", prerelease = true)

        val selected = UpdateReleaseSelector.findUpdate(
            releases = listOf(prerelease, stable),
            currentVersion = "1.9.9",
            includePrereleases = false
        )

        assertNull(selected)
    }

    @Test
    fun switchingOffBetaAllowsReturningToStable() {
        val stable = release("v1.9.8")
        val selected = UpdateReleaseSelector.findUpdate(
            releases = listOf(stable),
            currentVersion = "1.10.0-beta",
            includePrereleases = false
        )

        assertEquals("v1.9.8", selected?.tag_name)
    }

    @Test
    fun comparesVersionComponentsNumerically() {
        val stable = release("v1.10.0")

        val selected = UpdateReleaseSelector.findUpdate(
            releases = listOf(stable),
            currentVersion = "1.9.9",
            includePrereleases = false
        )

        assertEquals("v1.10.0", selected?.tag_name)
    }

    @Test
    fun githubReleaseAllowsMissingReleaseNotes() {
        val release = release("v1.9.8")

        assertNull(release.body)
    }

    private fun release(
        tag: String,
        prerelease: Boolean = false,
        publishedAt: Long = 1_735_689_600_000L
    ) = GithubRelease(
        html_url = "https://github.com/Lanzkila/KirinYT/releases/tag/$tag",
        tag_name = tag,
        body = null,
        published_at = Date(publishedAt),
        assets = emptyList(),
        prerelease = prerelease
    )
}
