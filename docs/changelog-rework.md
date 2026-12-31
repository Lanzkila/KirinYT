# Changelog Rework

**Project:** KirinYT  
**Area:** Settings → Updating → Changelog  
**Status:** Changelog data/UI refresh implemented on the feature branch; updater popup source preserved byte-for-byte; CI and device verification pending  
**Audit date:** 28 December 2026

## Current implementation audit

The Changelog screen obtains published releases from the GitHub Releases API using
`BuildConfig.KIRINYT_UPDATE_REPOSITORY`, through its own dedicated repository.

The relevant flow is:

`ChangeLogFragment → ChangelogRepository → ChangelogRelease → ChangelogAdapter`

Main files:

- `app/src/main/java/com/kirinyt/app/ui/more/settings/updating/ChangeLogFragment.kt`
- `app/src/main/java/com/kirinyt/app/ui/adapter/ChangelogAdapter.kt`
- `app/src/main/java/com/kirinyt/app/ui/more/settings/updating/ChangelogRepository.kt`
- `app/src/main/java/com/kirinyt/app/ui/more/settings/updating/ChangelogRelease.kt`
- `app/src/main/res/layout/fragment_changelog.xml`
- `app/src/main/res/layout/changelog_item.xml`
- `app/src/main/res/xml/updating_preferences.xml`

### Findings

1. The screen loads releases on a background dispatcher, but the UI has no explicit loading state.
2. `UpdateUtil.getGithubReleases()` converts HTTP and parsing failures into an empty list. The screen therefore cannot distinguish a network/API error from a genuinely empty release history.
3. The releases request uses the API's default page size instead of explicitly requesting a larger page.
4. All release bodies are rendered as full Markdown blocks. Long histories become difficult to scan.
5. Stable and prerelease entries were mixed without a visible release-type marker.
6. The adapter creates a Markwon renderer for every bound row and its DiffUtil content comparison only checks the tag name.
7. Asset names are shown as raw filenames, which makes the download area unnecessarily wide and noisy.
8. The existing no-results layout does not distinguish an empty release list from an API/network failure.

The repository currently exposes both stable and prerelease releases through GitHub Releases. The changelog screen should continue to use this source so newly published releases appear without manually maintaining a second in-app list.

## Rework plan

### 1. Release data and request handling

- Keep GitHub Releases as the source of truth.
- Request up to 100 published releases per API page.
- Expose request success and failure separately to the screen.
- Keep the updater's `UpdateUtil.kt` outside this feature. Changelog uses `ChangelogRepository.kt` so its release request cannot alter the update popup or version-selection flow.
- Carry the GitHub prerelease flag in the release model.
- Sort releases by publication date so the newest published release is first.

### 2. Changelog screen

- Keep the existing Settings navigation and toolbar title behavior.
- Provide Stable and Pre-release channel filters.
- Provide a version dropdown populated from every release in the selected channel, newest first.
- Select the newest version by default and show only that version's release card.
- Show a loading state, an empty state, or an API/network error state as appropriate.
- Do not add filter, retry, expand/collapse, or separate external-release action buttons.

### 3. Release cards

- Use Material 3 cards that match the existing KirinYT theme.
- Show the version, published date, and release type clearly.
- Mark the newest release as **Latest**.
- Render Stable release notes with Markdown support and readable spacing.
- Never render a release-notes body for Pre-release entries; show version, date, channel and assets only.
- Keep links in the Markdown body usable.

### 4. Release assets

- Replace raw long APK filenames with concise architecture labels (for example ARM64, ARMv7, Universal, x86, and x86_64).
- Keep checksums identifiable.
- Preserve the original GitHub asset URLs and open the selected asset externally, matching current behavior.
- Avoid changing app self-update APK selection or installation behavior.

### 5. Quality checks

- Verify Stable/Pre-release filtering, version dropdown ordering and selected-version behavior.
- Verify Pre-release entries never display release-note bodies.
- Verify loading, empty, and error states.
- Verify Markdown links and existing APK asset links.
- Verify Stable release notes, hidden Pre-release bodies and RecyclerView recycling.
- Verify light theme, dark theme, and the available accent themes.
- Run the applicable Android unit tests and build before preparing any APK.

## Explicitly out of scope

- Do not redesign the wider Settings screens.
- Do not change yt-dlp update channels or package update logic.
- Do not change app self-update checks, skipped-version preferences, APK selection, or install method.
- Do not replace GitHub Releases with `CHANGELOG.md` or Fastlane metadata.


## Implementation record

### Implemented

- [x] Recorded this audit and rework plan before touching the Changelog implementation.
- [x] Added the GitHub `prerelease` and `draft` fields to the release model.
- [x] Added a dedicated Changelog repository that returns network/API failures separately from an empty result.
- [x] Increased the Changelog-only GitHub Releases request page size to 100 and sorts returned releases by publish date.
- [x] Restored `UpdateUtil.kt` and `database/models/GithubRelease.kt` to their original versions; Changelog uses its own `ChangelogRelease` model and no longer depends on updater code.
- [x] Rebuilt the Changelog page as a direct release list with loading, empty, and error states only.
- [x] Rebuilt release entries as Material cards with date, release-type label, latest marker, and full Markdown notes.
- [x] Kept the Changelog free of retry, expand/collapse, and separate GitHub action buttons; the pre-existing APK asset links remain available.
- [x] Replaced long raw APK filenames with short architecture labels and retained the original asset URLs.
- [x] Reused one Markwon renderer per adapter and corrected DiffUtil content comparison.

### Scope correction

The initial Changelog implementation was a simple unfiltered release list. The later requirement supersedes that layout: the screen now has Stable/Pre-release filters and a version dropdown. The original updater lookup remains separate and unchanged. The update popup UI and its settings/navigation files were not changed.

### Verification

- The `KirinYT Changelog Tracker` successfully generated the changelog content, but two later automatic pushes were rejected because concurrent commits moved `main` forward (non-fast-forward). The latest failed run was queued for a retry after the code changes stopped.
- Source and resource references were reviewed against the current repository tree. The Changelog layouts and adapter were checked to confirm that no extra filter, retry, expand/collapse, or separate GitHub action buttons remain. `UpdateSettingsModule.kt`, `UpdateSettingsFragment.kt`, `UpdateUtil.kt`, and the shared `GithubRelease.kt` model are restored to their original versions. Changelog reads history only through `ChangelogRepository.kt` and its independent `ChangelogRelease.kt` model.
- Android unit tests and APK builds have **not** been run in this task. The unified KirinDL-style release workflow is manual-only and includes a build-only option, but it was not triggered during this documentation/code change.
- Replaced the discarded custom release workflow with one **KirinYT Release** menu adapted from the actual forked repo `Lanzkila/KirinDL`. The first run publishes one release as Pre-release; after testing, selecting Stable promotes that exact release ID/tag and keeps the same APK assets without rebuilding or creating a duplicate release. The source fork workflow was not modified. APKs are distributed through GitHub Releases, not Actions Artifacts. See `docs/release-workflow.md`.
- Added one curated release note at `release-notes/v1.9.6.md`. The same file supplies the initial Pre-release description and the final Stable description; no separate `-beta` release-note file or tag is used.
- Aligned `app/build.gradle` to `1.9.6` with build component `0` and base Android `versionCode` `1090699`.
- Replaced the discarded custom release logic with the flow from the actual forked repository `Lanzkila/KirinDL`: publish the built APKs once as a GitHub Pre-release, test that APK, then run the same menu with Stable selected. If the configured version matches the existing Pre-release, the workflow promotes that exact release in place and skips APK rebuilding, signing and asset upload. No second tag or duplicate Stable release is created.
- The release menu remains a single workflow with Publish Release, Release Channel (Pre-release/Stable), and optional Run Title. GitHub Releases are the only APK distribution location; there is no Actions Artifact duplicate.

### Remaining checks

- [ ] Run `./gradlew testGithubDebugUnitTest --warning-mode all` in a non-publishing build environment.
- [ ] Build and inspect the Changelog screen on device in light/dark and accent themes.
- [ ] Verify release ordering, Markdown links, and existing APK asset links on device.

The earlier release-workflow notes above describe the planned `v1.9.6` pre-release-to-stable promotion process at the time they were written. A fresh GitHub Releases API check on 28 December 2026 confirms that `v1.9.6` is now published as Stable (published 30 November 2026) and includes ABI APKs plus `SHA256SUMS.txt`. The latest published prerelease in the same response is `v1.9.5.9-beta` (published 14 November 2026). The current branch still builds as `1.9.6`; therefore, an up-to-date `1.9.6` installation should not display an app-update popup until a newer applicable release exists. This release-state check is separate from the changelog screen's UI build and device verification.


## Follow-up refresh — 28 December 2026

### Changelog screen and data hardening

- Added a compact release-history header with a live published-release count.
- Refreshed release cards with a clearer version/date hierarchy and themed Latest, Stable and Pre-release badges.
- Kept Stable release bodies fully visible as Markdown and retained the original GitHub APK/checksum asset links. The later update adds Stable/Pre-release filtering and version selection; no expand/collapse, retry or extra GitHub action buttons were added.
- Changed the release-type label from the narrower BETA wording to PRE-RELEASE, matching GitHub's release flag.
- Made release body, publication date and assets tolerant of nullable GitHub API fields. The display date falls back from `published_at` to `created_at`.
- Kept the request independent from `UpdateUtil`, added the GitHub API User-Agent/API version headers, kept the 100-release page size and sort by the effective publication date.
- The error state now displays a short API/network detail; an empty release history remains distinct from a failed request.
- Markdown and asset links are restricted to valid HTTP/HTTPS URLs before opening an external app.

### Original app-update popup audit

The popup and installer code was compared against the PR base commit `28196d8bebb77a655e10f0a5c6acd705b8d32102`. These files have identical Git blob hashes to the base version:

- `app/src/main/java/com/kirinyt/app/util/UiUtil.kt`
- `app/src/main/java/com/kirinyt/app/MainActivity.kt`
- `app/src/main/java/com/kirinyt/app/util/UpdateUtil.kt`
- `app/src/main/java/com/kirinyt/app/ui/more/settings/updating/UpdateSettingsModule.kt`
- `app/src/main/java/com/kirinyt/app/ui/more/settings/updating/UpdateSettingsFragment.kt`

The original route remains connected:

`MainActivity.callAutoUpdates() → UiUtil.showNewAppUpdateSnackBar() → UiUtil.showNewAppUpdateDialog()`

The dialog still uses the original release model, APK download method and `ApkInstallUtil.installApk()` path. The Settings → Updating → Version action still calls the same dialog. The popup remains gated by the GitHub flavour and the existing `update_app` preference; the selected Stable/Beta setting continues to be handled by the original `UpdateUtil`.

This source audit confirms that the changelog rework did not replace or detach the original popup code. It does not substitute for a real-device test of popup visibility, APK download and Android installer hand-off.

### Verification still required

- [ ] Android CI for the follow-up changelog commit.
- [ ] Device check of changelog layout in light/dark and accent themes.
- [ ] Confirm actual published-release ordering, Markdown rendering and asset downloads.
- [ ] Device check of the original update notification card, alert dialog, APK download and install hand-off.


## Follow-up — 31 December 2026

- Added Stable and Pre-release filters and a version dropdown. The dropdown is populated from all releases in the selected channel, newest first.
- The selected version is displayed as a three-component version (for example, `1.2.3`). Legacy numbered builds remain distinguishable in the dropdown as `1.2.3 · Build 3`, without creating a fourth version component.
- Stable entries show their release notes. Pre-release entries show version, date and APK/checksum assets only; the release body is hidden.
- Updated the release workflow to generate only three-component version tags. Legacy four-component and `-beta` tags are read only to calculate the next version; the workflow will no longer create them.
- Pre-release GitHub Releases are published with an empty body. Stable publication and promotion still require the curated `release-notes/vX.Y.Z.md` file.
- Legacy published release records remain available, but their Pre-release note bodies are not rendered in the app.
