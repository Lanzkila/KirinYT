# Changelog Rework

**Project:** KirinYT  
**Area:** Settings → Updating → Changelog  
**Status:** Plan recorded; implementation in progress  
**Audit date:** 29 November 2026

## Current implementation audit

The current screen obtains published releases from the GitHub Releases API using
`BuildConfig.KIRINYT_UPDATE_REPOSITORY`.

The relevant flow is:

`UpdateSettingsModule → ChangeLogFragment → UpdateUtil → GithubRelease → ChangelogAdapter`

Main files:

- `app/src/main/java/com/deniscerri/ytdl/ui/more/settings/updating/ChangeLogFragment.kt`
- `app/src/main/java/com/deniscerri/ytdl/ui/adapter/ChangelogAdapter.kt`
- `app/src/main/java/com/deniscerri/ytdl/util/UpdateUtil.kt`
- `app/src/main/java/com/deniscerri/ytdl/database/models/GithubRelease.kt`
- `app/src/main/res/layout/fragment_changelog.xml`
- `app/src/main/res/layout/changelog_item.xml`
- `app/src/main/res/xml/updating_preferences.xml`

### Findings

1. The screen loads releases on a background dispatcher, but the UI has no explicit loading state.
2. `UpdateUtil.getGithubReleases()` converts HTTP and parsing failures into an empty list. The screen therefore cannot distinguish a network/API error from a genuinely empty release history.
3. The releases request uses the API's default page size instead of explicitly requesting a larger page.
4. All release bodies are rendered as full Markdown blocks. Long histories become difficult to scan.
5. Stable and prerelease entries are mixed without a filter or visible release-type marker.
6. The adapter creates a Markwon renderer for every bound row and its DiffUtil content comparison only checks the tag name.
7. Asset names are shown as raw filenames, which makes the download area unnecessarily wide and noisy.
8. The existing no-results layout does not provide a dedicated retry action for failed requests.

The repository currently exposes both stable and beta releases through GitHub Releases. The changelog screen should continue to use this source so newly published releases appear without manually maintaining a second in-app list.

## Rework plan

### 1. Release data and request handling

- Keep GitHub Releases as the source of truth.
- Request up to 100 published releases per API page.
- Expose request success and failure separately to the screen.
- Preserve the existing updater-facing behavior of `getGithubReleases()` and `tryGetNewVersion()`; the changelog-specific result API must not change the app-update decision logic.
- Carry the GitHub prerelease flag in the release model.
- Keep release ordering from GitHub so the newest published release is first.

### 2. Changelog screen

- Add **All**, **Stable**, and **Beta** filters.
- Show a clear loading state while releases are fetched.
- Separate an empty release history from a network/API error.
- Add a retry action for request failures.
- Keep the existing Settings navigation and toolbar title behavior.

### 3. Release cards

- Use Material 3 cards that match the existing KirinYT theme.
- Show the version, published date, and release type clearly.
- Mark the newest release as **Latest**.
- Render the release body with Markdown support and readable spacing.
- Collapse long release notes by default with an expand/collapse action.
- Keep links in the Markdown body usable.

### 4. Release assets

- Replace raw long APK filenames with concise architecture labels (for example ARM64, ARMv7, Universal, x86, and x86_64).
- Keep checksums identifiable.
- Preserve the original GitHub asset URLs and open the selected asset externally, matching current behavior.
- Avoid changing app self-update APK selection or installation behavior.

### 5. Quality checks

- Verify All / Stable / Beta filtering.
- Verify loading, empty, error, and retry states.
- Verify Markdown links and asset links.
- Verify long release notes and RecyclerView recycling.
- Verify light theme, dark theme, and the available accent themes.
- Run the applicable Android unit tests and build before preparing any APK.

## Explicitly out of scope

- Do not redesign the wider Settings screens.
- Do not change yt-dlp update channels or package update logic.
- Do not change app self-update checks, skipped-version preferences, APK selection, or install method.
- Do not replace GitHub Releases with `CHANGELOG.md` or Fastlane metadata.

## Implementation record

The plan is recorded before implementation. Completed code changes and verification results will be appended here as the rework progresses.
