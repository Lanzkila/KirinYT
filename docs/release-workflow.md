# KirinYT Release Workflow

KirinYT uses one manual release workflow, following the menu-driven pattern in the forked KirinDL repository.

## GitHub Actions menu

Open **Actions → KirinYT Release → Run workflow**.

- **Publish Release**: enabled publishes a GitHub Release after tests, APK build, signature verification and checksum generation. Disabled still builds and uploads signed APKs as a workflow artifact, but does not publish a release.
- **Release Channel**: choose `Pre-release` for beta testing or `Stable` for the normal release channel. Pre-release uses the `-beta` version suffix and a `-beta` tag; Stable has neither.
- **Run Title**: optional text used only to label the workflow run in the Actions list.

The workflow is manual-only. Updating source files or release notes does not publish an APK or GitHub Release automatically.

## Version handling

The workflow reads the source version components from `app/build.gradle`:

- `versionMajor`
- `versionMinor`
- `versionPatch`
- `versionBuild`

It checks published GitHub releases in the selected channel. If the source version is newer than the latest release in that channel, it uses the source version. Otherwise it increments the build component after that channel's latest published version.

Stable and Pre-release versions are tracked independently. This lets a beta and its stable counterpart use the same numeric base version while retaining separate `-beta` and non-beta tags and APK version names.

The selected version and `isBeta` value are staged only in the workflow runner. The workflow does not commit temporary version changes back to `main`.

## Checks and artifacts

The workflow:

1. Prepares the existing Kirin signing keystore from GitHub Actions secrets.
2. Runs `./gradlew testGithubDebugUnitTest --warning-mode all`.
3. Builds all GitHub Release APK variants with `./gradlew assembleGithubRelease --warning-mode all`.
4. Checks that Universal, ARM64, ARMv7, x86 and x86_64 APKs exist and contain the expected package ID and version name.
5. Verifies each APK signature and generates `SHA256SUMS.txt`.
6. Uploads the signed APKs and checksums as a seven-day workflow artifact.
7. Publishes the GitHub Release only when **Publish Release** is enabled.

## Curated release notes

When publishing is enabled, the workflow requires a matching release-note file before it builds:

- Pre-release: `release-notes/vX.Y.Z.N-beta.md`, headed `# KirinYT X.Y.Z.N Beta`.
- Stable: `release-notes/vX.Y.Z.N.md`, headed `# KirinYT X.Y.Z.N`.

Prepare the notes before running a publishing build. A build-only run does not require release notes.

## Scope

This replaces the separate stable and beta publishing workflows with a single menu-driven workflow. It does not change the in-app update popup, update selection logic, or Changelog screen behavior.
