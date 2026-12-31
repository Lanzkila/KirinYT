# KirinYT Release Workflow

KirinYT uses one release workflow adapted from the **forked** repository `Lanzkila/KirinDL`. The source repository is read-only and is not modified.

## Run menu

Open **Actions → KirinYT Release → Run workflow**.

- **Publish Release**: ON publishes APKs directly to GitHub Releases after tests and verification. OFF runs tests and builds only.
- **Release Channel**: choose **Pre-release** first for device testing, then **Stable** to promote the same release.
- **Run Title**: optional label for the Actions run list only.

## One release, then promote it

Every new release uses one numeric version tag: `vMAJOR.MINOR.PATCH`.

1. Run the workflow with **Pre-release** selected.
2. The workflow tests and builds the signed APKs, verifies package ID, version name, signatures and SHA-256 checksums, then persists the generated three-part version to the selected branch and publishes the release with an **empty release body**. The release tag targets that version commit.
3. Install and test that APK.
4. After it passes, run the same workflow with **Stable** selected and the version unchanged.
5. The workflow promotes the exact same GitHub Release and fills in its Stable release notes from `release-notes/vX.Y.Z.md`. It does not rebuild the APKs, upload duplicate assets or create another tag.

The APK tested in Pre-release is therefore the same APK that becomes Stable. The channel is GitHub Release metadata, not a suffix in the app version.

Moving a Stable release back to Pre-release also clears its release body. The app's Changelog never renders bodies for Pre-release entries, including legacy releases that still have old descriptions.

## Version policy

- New tags and displayed versions use exactly three numeric components, such as `1.2.3`.
- `versionBuild` must remain `0`. The release workflow stops if a fourth build component is configured.
- Legacy four-part tags such as `v1.9.7.3` and older `-beta` tags are read only to calculate the next version. New releases never create them.
- To distinguish historical numbered builds in the Changelog dropdown, they appear as `1.9.7 · Build 3`; the displayed version itself remains `1.9.7`.
- Stable publication and Stable promotion require a curated `release-notes/vX.Y.Z.md` file with the matching version heading.
- Pre-release publishing does not read, generate or attach any release-notes file.

The GitHub Releases history checked on 31 December 2026 has Stable `v1.9.6` and later legacy Pre-release builds through `v1.9.7.3`. With the current source version at `1.9.7`, the new three-part workflow resolves the next release as `1.9.8`.

## Version code

The Android version code remains in the existing numeric range:

- `1.9.7`: `1090799`
- `1.9.8`: `1090899`

ABI-specific APK codes continue to use the existing multiplier and ABI offsets. Promoting the same version from Pre-release to Stable keeps the exact same APK and version code.

## Release assets

Five signed APK variants (Universal, ARM64-v8a, ARMv7, x86 and x86_64) plus `SHA256SUMS.txt` are attached directly to GitHub Releases. No duplicate APK bundle is uploaded as a GitHub Actions Artifact.

## Safety checks

- Existing tags and release assets are never overwritten by a new build.
- Promotion is allowed only when the configured three-part version matches the latest exact Pre-release tag.
- Promotion and demotion skip signing, tests, APK assembly and asset upload.
- A normal push to `main` does not publish a release. Push-based release triggers must change exactly one of `.github/trigger/.kirin-prerelease-trigger` or `.github/trigger/.kirin-stable-trigger`; the filename determines the channel.
