# KirinYT Release Workflow

KirinYT uses one manual release workflow, following the menu-driven pattern in the forked KirinDL repository.

## GitHub Actions menu

Open **Actions → KirinYT Release → Run workflow**.

- **Publish Release**: enabled publishes a GitHub Release after tests, APK build, signature verification and checksum generation. Disabled still builds and uploads signed APKs as a workflow artifact, but does not publish a release.
- **Release Channel**: choose `Pre-release` for beta testing or `Stable` for the normal release channel.
- **Run Title**: optional text used only to label the workflow run in the Actions list.

The workflow is manual-only. Updating source files or release notes does not publish an APK or GitHub Release automatically.

## Stable-first version policy

The latest published **Stable** release is the only version baseline. Beta/pre-release tags are ignored when resolving the next version.

The workflow reads all published releases and selects the highest numeric Stable tag (a tag without the `-beta` suffix and with GitHub's `prerelease=false`). It then increments the patch component and resets the build component to zero.

Example:

- Latest Stable: `v1.9.3`
- Next release train: `1.9.4`
- Pre-release build: `1.9.4-beta`
- Stable build: `1.9.4`

A higher beta number such as `1.9.5.9-beta` must not move the next Stable version beyond `1.9.4`.

Both channels use the same base Android `versionCode` for the release train. The workflow stages only the selected version components and `isBeta` value inside the CI runner; it does not commit temporary version changes back to `main`.

## Existing tag protection

The workflow refuses to publish when the computed GitHub Release tag or Git tag already exists. This prevents a new run from moving an old tag or silently replacing historical APK assets.

When a pre-release tag for the next Stable version already exists, select **Publish Release = false** to build and test APK artifacts without replacing the old beta release. The corresponding new Stable tag can still be published once the Stable release notes are ready.

## Checks and artifacts

The workflow:

1. Prepares the existing Kirin signing keystore from GitHub Actions secrets.
2. Runs `./gradlew testGithubDebugUnitTest --warning-mode all`.
3. Builds all GitHub Release APK variants with `./gradlew assembleGithubRelease --warning-mode all`.
4. Checks that Universal, ARM64, ARMv7, x86 and x86_64 APKs exist and contain the expected package ID and version name.
5. Verifies each APK signature and generates `SHA256SUMS.txt`.
6. Uploads the signed APKs and checksums as a seven-day workflow artifact.
7. Publishes the GitHub Release only when **Publish Release** is enabled and the target tag does not already exist.

## Curated release notes

When publishing is enabled, the workflow requires a matching release-note file before it builds:

- Pre-release: `release-notes/vX.Y.Z-beta.md`, headed `# KirinYT X.Y.Z Beta`.
- Stable: `release-notes/vX.Y.Z.md`, headed `# KirinYT X.Y.Z`.

Prepare the notes before running a publishing build. A build-only run does not require release notes.

## Scope

This replaces the separate Stable and Pre-release publishing workflows with one menu-driven workflow. It does not change the in-app update popup, update selection logic, or Changelog screen behavior.
