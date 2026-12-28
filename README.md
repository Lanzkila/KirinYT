<div align="center">

<img src="app/src/main/res/drawable/kirinyt_readme_logo.webp" width="142" alt="KirinYT Logo">

# KirinYT

**A powerful Android video and audio downloader powered by yt-dlp.**

**Maintained by [Lanzkila](https://github.com/Lanzkila).**

[English](README.md) · [العربية](translation/README-ar.md) · [Azərbaycanca](translation/README-az.md) · [Español](translation/README-es.md) · [Indonesia](translation/README-id.md) · [日本語](translation/README-ja.md) · [Português](translation/README-pt.md) · [Română](translation/README-ro.md) · [Shqip](translation/README-sq.md) · [Türkçe](translation/README-tr.md) · [简体中文](translation/README-zh_CN.md)

[![KirinYT Release](https://github.com/Lanzkila/KirinYT/actions/workflows/release.yml/badge.svg?branch=main)](https://github.com/Lanzkila/KirinYT/actions/workflows/release.yml)
[![Latest Release](https://img.shields.io/github/v/release/Lanzkila/KirinYT?include_prereleases&label=release)](https://github.com/Lanzkila/KirinYT/releases)
[![License](https://img.shields.io/github/license/Lanzkila/KirinYT)](LICENSE)
[![GitHub Stars](https://img.shields.io/github/stars/Lanzkila/KirinYT?style=flat&label=stars)](https://github.com/Lanzkila/KirinYT/stargazers)
[![GitHub Forks](https://img.shields.io/github/forks/Lanzkila/KirinYT?style=flat&label=forks)](https://github.com/Lanzkila/KirinYT/network/members)
[![Total Downloads](https://img.shields.io/github/downloads/Lanzkila/KirinYT/total?style=flat&label=downloads)](https://github.com/Lanzkila/KirinYT/releases)

</div>

<details>
<summary><strong>✦ About</strong></summary>

KirinYT is a customized fork of [YTDLnis](https://github.com/deniscerri/ytdlnis) by [deniscerri](https://github.com/deniscerri), built around **yt-dlp** with support for video, audio, playlists, custom commands, download queues, scheduling, format selection, cookies, subtitles, metadata processing and more.

The project is maintained as a customized fork with its own Android application identity:

```text
Application ID: com.kirinyt.app
Minimum Android: Android 7.0 / API 24
Target SDK: 36
```

The source tree uses the KirinYT-owned package layout `com/kirinyt/app`. The Android namespace and application ID remain `com.kirinyt.app` so existing KirinYT installations retain the same app identity.

</details>

<details>
<summary><strong>✦ Features</strong></summary>

- Download video and audio from websites supported by yt-dlp
- Process playlists and configure individual playlist items
- Choose video, audio and custom download formats
- Queue multiple downloads
- Schedule downloads by date and time
- Run multiple downloads concurrently
- Quick Download mode
- Incognito downloads
- Custom yt-dlp commands and reusable command templates
- Built-in terminal for advanced yt-dlp usage
- Cookie support for authenticated content
- Subtitle download and embedding
- Thumbnail download and embedding
- Chapter support
- SponsorBlock processing
- Video cutting by timestamp or chapter
- Audio/video metadata editing
- Split media by chapters
- Built-in local audio/video player with background playback and picture-in-picture
- Reusable audio/video download profiles
- Download history and logs
- Re-download cancelled or failed items
- Search and URL input inside the app
- Share links directly to KirinYT from other Android apps
- Backup and restore
- Material You interface and theme options
- yt-dlp, FFmpeg, aria2c and runtime package integration

</details>

<details>
<summary><strong>✦ Downloads</strong></summary>

Official KirinYT builds are published through this repository:

**[GitHub Releases](https://github.com/Lanzkila/KirinYT/releases)**

APK filenames follow this format:

```text
KirinYT-<version>-<abi>-release.apk
```

Available builds may include architecture-specific APKs and a universal APK.

</details>

<details>
<summary><strong>✦ Build</strong></summary>

### Requirements

- JDK 17
- Android SDK
- Git
- A supported Gradle environment

Clone the repository:

```bash
git clone https://github.com/Lanzkila/KirinYT.git
cd KirinYT
```

Build a GitHub-flavor debug APK:

```bash
./gradlew assembleGithubDebug
```

Build a GitHub-flavor release APK:

```bash
./gradlew assembleGithubRelease
```

Release builds use the signing configuration defined by the project. A valid signing setup is required when producing signed release APKs.

</details>

<details>
<summary><strong>✦ Build Variants</strong></summary>

KirinYT currently contains these Android product flavors:

| Flavor | Purpose |
| --- | --- |
| `github` | Main GitHub distribution |
| `foss` | FOSS-oriented build |
| `izzy` | IzzyOnDroid-oriented build |

The default flavor is `github`.

</details>

<details>
<summary><strong>✦ Releases</strong></summary>

The repository contains separate GitHub Actions workflows for:

- **KirinYT Release** — stable releases
- **KirinYT Pre-release** — beta/pre-release builds
- **KirinYT Telegram Release Notification** — release notifications

Stable and beta release workflows build KirinYT APKs and can publish them to GitHub Releases.

</details>

<details>
<summary><strong>✦ Project Structure</strong></summary>

The Android app module is located at:

```text
app/
```

Project planning and development tracking: [Roadmap](docs/roadmap.txt).

Main source code:

```text
app/src/main/java/com/kirinyt/app/
```

Main, unit-test and instrumentation-test source files use the KirinYT-owned folder layout and package namespace:

```kotlin
package com.kirinyt.app
```

Android application identity:

```text
namespace:     com.kirinyt.app
applicationId: com.kirinyt.app
```

</details>

<details>
<summary><strong>✦ Updating Components</strong></summary>

KirinYT uses yt-dlp and additional runtime components for downloading and media processing. Some runtime packages retain their original external package identifiers because they are dependencies rather than the KirinYT application package.

Do not rename external runtime package identifiers unless the corresponding dependency is also replaced.

</details>

<details>
<summary><strong>✦ Contributing</strong></summary>

Bug fixes, improvements and new KirinYT-specific features are welcome. See the [Contribution Guide](docs/CONTRIBUTING.md) for reporting and pull-request guidelines.

Before submitting changes:

1. Make sure the project builds successfully.
2. Keep the KirinYT application ID and namespace intact.
3. Avoid changing external runtime package IDs unless required.
4. Test downloader-related changes with multiple supported sites.
5. Keep new features compatible with the existing download queue and worker architecture.

</details>

<details>
<summary><strong>✦ License</strong></summary>

KirinYT is distributed under the **GNU General Public License v3.0**.

See [LICENSE](LICENSE) for the full license text.

</details>

<details>
<summary><strong>✦ Related Projects</strong></summary>

KirinYT is based on and relies on open-source projects including:

- [YTDLnis](https://github.com/deniscerri/ytdlnis) — original upstream project by [deniscerri](https://github.com/deniscerri)
- [yt-dlp](https://github.com/yt-dlp/yt-dlp)
- [youtubedl-android](https://github.com/yausername/youtubedl-android)
- [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor)

</details>

---

<div align="center">

**KirinYT**

Android video & audio downloader powered by yt-dlp.

</div>
