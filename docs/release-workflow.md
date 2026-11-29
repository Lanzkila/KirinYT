# KirinYT Release Workflow

KirinYT follows the menu-driven release workflow from the forked KirinDL repository.

## GitHub Actions menu

Open **Actions → KirinYT Release → Run workflow**.

- **Publish Release**: enabled publishes the signed APKs and checksums directly to GitHub Releases after tests and verification. Disabled runs the test, build, signature and checksum validation only; no APK is uploaded to Actions Artifacts or stored as a downloadable workflow artifact.
- **Release Channel**: choose `Pre-release` for beta testing or `Stable` for normal users.
- **Run Title**: optional text used only in the GitHub Actions run list.

The workflow is manual-only. A normal push to `main` does not build or publish APKs.

## Stable-first version policy

The latest published **Stable** release is the only version baseline. Beta/pre-release tags never advance the next Stable version.

The workflow finds the highest published Stable tag and increments its patch number.

Example:

- Latest Stable: `v1.9.3`
- Next Stable release train: `1.9.4`
- First beta: `1.9.4-beta`
- Later beta builds: `1.9.4.1-beta`, `1.9.4.2-beta`, and so on
- Stable release: `1.9.4`

This means a higher beta such as `1.9.5.9-beta` cannot make the next Stable version jump beyond `1.9.4`.

### Version code ordering

For each release train, beta builds use version-code suffixes `0` through `98`. Stable reserves suffix `99`.

For example, with the current `1.9.4` release train:

- `1.9.4-beta`: base versionCode `1090400`
- `1.9.4.1-beta`: base versionCode `1090401`
- `1.9.4.2-beta`: base versionCode `1090402`
- `1.9.4` Stable: base versionCode `1090499`

This allows the Stable APK to install over any beta build of the same release train without Android treating it as a downgrade. ABI-specific version codes continue to use the existing per-ABI offset.

The workflow stages the selected version and `isBeta` only inside the CI runner. It does not commit temporary version changes back to `main`.

## Existing tag protection

The workflow refuses to publish if the computed GitHub Release tag or Git tag already exists. It never moves an old tag or replaces historical APK assets.

Beta builds are numbered from the existing beta tags for the next Stable release train. The first existing `v1.9.4-beta` therefore leads to `v1.9.4.1-beta` for the next beta publication, while the next Stable remains `v1.9.4`.

## Checks and release assets

The workflow:

1. Prepares the existing Kirin signing keystore from GitHub Actions secrets.
2. Runs `./gradlew testGithubDebugUnitTest --warning-mode all`.
3. Builds the GitHub Release APK variants with `./gradlew assembleGithubRelease --warning-mode all`.
4. Checks that Universal, ARM64, ARMv7, x86 and x86_64 APKs exist and contain the expected package ID and version name.
5. Verifies each APK signature and generates `SHA256SUMS.txt`.
6. When **Publish Release** is enabled, publishes the five signed APKs and checksums directly to GitHub Releases.

There is no Actions Artifact upload step. GitHub Releases are the download location; build-only runs retain no APK download copy.

## Curated release notes

When publishing is enabled, the workflow requires a matching release-note file before building:

- Pre-release: `release-notes/vX.Y.Z[.N]-beta.md`, headed `# KirinYT X.Y.Z[.N] Beta`.
- Stable: `release-notes/vX.Y.Z.md`, headed `# KirinYT X.Y.Z`.

Release notes must be prepared before running a publishing build. A build-only run does not require release notes.

## Scope

This replaces the separate Stable and Pre-release publishing workflows with one KirinDL-style menu. It does not change the in-app update popup, update selection logic, or Changelog screen behavior.
