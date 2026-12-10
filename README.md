# Updates by NOUS

Single-screen Android updater for official NOUS CI prereleases. Pull down to refresh; compare installed Android versionCode and verified release metadata, then download and install via Android's confirmation UI. No GitHub login or backend at runtime.

Monitors Lens (production package only), Orbit, Folio, the NOUS Catalog and Updates itself. Experimental branches, drafts and unrelated APKs are intentionally excluded. The private nous-android repository is not accessible anonymously.

## Build
JDK 21, Gradle 9.6.0, Android API 37. Configure the same NOUS Bitwarden package credentials and unified signing credentials as the other consumers. Set repository Actions secret BWS_ACCESS_TOKEN with access to those existing items. Run the **Android APK** workflow on main (manual until secrets are configured). The workflow publishes a prerelease and update.json. Locally: `gradle :app:assembleDebug` with NOUS_PACKAGES_USER/TOKEN and NOUS_SIGNING_* env variables. The Design System lock is pinned and verified.

## Distribution contract
CI code = run number * 1000 + attempt, one publishing workflow per package. Exact asset name and package ID are allowlisted. update.json contains schemaVersion, packageName, versionName, versionCode, minSdk, apkName, sha256, signingSha256 and channel. Verify manifest, APK hash, pinned signer and installed signer before requesting installation. Older releases without metadata are not assumed to be current. No root, downgrade, silent install or embedded token.

## Validation
Run unit tests and lint in CI; device acceptance remains required (refresh, offline/rate-limit errors, update, cancellation, self-update, wrong signer, downgrade and different package).

## Keyless preview (temporary)
The separate **Keyless preview** workflow checks out the exact public source revision recorded in the design-system lock and builds with Android's temporary debug key, without Bitwarden or GitHub Packages credentials. It publishes only `Updates-preview.apk` under a `preview-*` prerelease. The preview has application ID `com.nous.updates.preview` and can coexist with the future official app. It is not an official update and will never be selected by the updater. The normal Android APK workflow continues to require unified signing and verified remote AAR credentials. Preview keys may change between runs; uninstall only the preview if a future preview is incompatible.
