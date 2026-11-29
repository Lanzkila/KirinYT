# KirinYT Release Workflow

KirinYT uses one release workflow, adapted from the **forked** repository `Lanzkila/KirinDL` (`android.yml`). The source repository is read-only for this work; its workflow was not modified.

## Run menu

Open **Actions → KirinYT Release → Run workflow**.

- **Publish Release**: ON to publish APKs directly to GitHub Releases after tests and verification. OFF runs tests and builds only; it does not publish or save APKs as Actions Artifacts.
- **Release Channel**: choose `Pre-release` first for testing, then choose `Stable` after the same build has passed testing.
- **Run Title**: optional label for the Actions run.

The default channel is **Pre-release**.

## One release, then promote it

For the prepared version `1.9.6`:

1. Run the workflow with **Publish Release = ON** and **Release Channel = Pre-release**.
2. The workflow tests and builds the signed KirinYT APKs, verifies the package ID, version name, signatures and SHA-256 checksums, then attaches the APKs directly to GitHub Release `v1.9.6` with its Pre-release flag enabled.
3. Install and test that APK.
4. After it passes, run the same workflow again with **Publish Release = ON** and **Release Channel = Stable**, without changing the version in `app/build.gradle`.
5. The workflow finds the existing Pre-release with the exact same numeric version and promotes that same GitHub Release to Stable by updating its metadata and notes. It does **not** build another APK, upload another set of assets, create another tag, or create a second release.

The APK installed during testing is therefore the same APK that becomes the Stable release. The release tag remains `v1.9.6`; the channel is GitHub Release metadata, not a separate `-beta` version tag.

The workflow can also move that same release back to Pre-release by selecting Pre-release again while the configured version still matches it. This is a metadata-only change.

## Version policy

The workflow reads the configured version from the four version values in `app/build.gradle` and compares it with published numeric GitHub Releases. The same numeric tag can be first published as Pre-release and later promoted to Stable.

- Current Stable baseline: `1.9.3`
- Prepared next release: `1.9.6` (the requested jump over unissued `1.9.4` and `1.9.5`)
- First release run: `v1.9.6` as Pre-release
- After testing: promote `v1.9.6` itself to Stable

For a later patch release, update `versionPatch` in `app/build.gradle` before the next new release train. The workflow can also create numbered follow-up builds (for example `1.9.6.1`) if another Pre-release build is needed before promotion. Their version codes increase without replacing an existing tag.

## Version code

KirinYT keeps the base Android version code in the existing version-code range:

- `1.9.6`: base versionCode `1090699`
- `1.9.6.1`: base versionCode `1090700`

ABI-specific APK codes continue to use the existing multiplier and ABI offsets. The Pre-release and Stable promotion of the same tag always uses the exact same APK and version code.

## Release assets

The five signed APK variants (Universal, ARM64-v8a, ARMv7, x86 and x86_64) plus `SHA256SUMS.txt` are attached directly to GitHub Releases. This workflow does not upload a duplicate APK bundle to GitHub Actions Artifacts.

## Safety checks

- Existing tags and release assets are never overwritten by a new build.
- Promotion is allowed only when the configured numeric version matches an existing Pre-release.
- Promotion and demotion skip signing, tests, APK assembly and asset upload.
- A normal push to `main` does not publish a release; use the Run workflow menu.
