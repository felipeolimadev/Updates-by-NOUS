# Updates by NOUS

Single-screen Android updater for public NOUS GitHub releases across channels. Pull down to refresh; compare installed Android versionCode and verified release metadata, then download and install via Android's confirmation UI. No GitHub login or backend at runtime.

Monitors Lens, Orbit, Folio, Design System, Updates and Components. Discovers public non-draft releases containing APKs, including experimental channels and legacy releases. Groups channels by tag prefix or explicit target branch; SHA-only targets cannot identify a branch reliably. Shows the latest release per asset family/channel, with GitHub details for history. Queries up to 300 releases per repository. The private nous-android repository is not accessible anonymously.

## Build
JDK 21, Gradle 9.6.0, Android API 37. Configure the same NOUS Bitwarden package credentials and unified signing credentials as the other consumers. Set repository Actions secret BWS_ACCESS_TOKEN with access to those existing items. Run the **Android APK** workflow on main (manual until secrets are configured). The workflow publishes a prerelease and update.json. Locally: `gradle :app:assembleDebug` with NOUS_PACKAGES_USER/TOKEN and NOUS_SIGNING_* env variables. The Design System lock is pinned and verified.

## Distribution contract
CI code = run number * 1000 + attempt, one publishing workflow per package. Exact asset name and package ID are allowlisted. update.json contains schemaVersion, packageName, versionName, versionCode, minSdk, apkName, sha256, signingSha256 and channel. Verify manifest, APK hash, pinned signer and installed signer before requesting installation. Legacy APKs without metadata display the release tag, and the actual package/version/certificate are checked on download before explicit confirmation. Experimental channels may use independent signatures: an existing installation must match its signer, and the Android installer must approve every install. No automatic downgrade or uninstall. Unknown packages are shown without assuming installed status. No root, downgrade, silent install or embedded token.

## Validation
Run unit tests and lint in CI; device acceptance remains required (refresh, offline/rate-limit errors, update, cancellation, self-update, wrong signer, downgrade and different package).

## Keyless preview (temporary)
The separate **Keyless preview** workflow checks out the exact public source revision recorded in the design-system lock and builds with Android's temporary debug key, without Bitwarden or GitHub Packages credentials. It publishes only `Updates-preview.apk` under a `preview-*` prerelease. The preview has application ID `com.nous.updates.preview` and can coexist with the future official app. It is shown as a separate experimental channel, never as an official update. The normal Android APK workflow continues to require unified signing and verified remote AAR credentials. Preview keys may change between runs; uninstall only the preview if a future preview is incompatible.
