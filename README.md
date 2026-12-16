> [TODO oficial Updates](https://github.com/users/felipeolimadev/projects/1/views/8).

# Updates by NOUS

Canonical catalog: Hub (public main channel), Lens, Orbit, Folio, Updates and Design System Artefact catalog (tag artefact-catalog-main, logical channel main); Lens Next (lens-next/raw-first). Only active release channels are listed. Historical Orbit Lab, temporary Updates Preview, retired CI branches and the legacy NOUS Components repository are not distribution targets. No releases or historical artifacts are deleted.

The updater reads public non-draft GitHub Releases including CI prereleases, matches repository/channel/asset, compares Android longVersionCode with update.json, and requires the pinned unified NOUS signer for every install. Legacy releases lacking metadata display the tag and verify actual APK manifest, hash and signer on download; they never claim a known update before verification. Hub is public: use the official rolling main channel without embedded credentials; historical releases are not update candidates. If main is absent, show the unpublished-channel state.

Official builds use the Bitwarden key, exact remote Design System pin, tests, lint and verified publication. No keyless workflow or debug-signed public fallback. Never create branches without explicit owner authorization.

CI versionCode = run number * 1000 + attempt. Do not silently rotate the signing key or change applicationId. Device installation still requires Android approval.

## APK filename convention
Published APKs: `<App>.apk` on main, `<App>-<branch-with-slashes-replaced-by-hyphens>.apk` for active experimental channels. The build number stays in the release tag and APK manifest, not the asset filename. Lens-lens-next-raw-first.apk is canonical. The updater accepts exact historical names only for the same active channel, prefers canonical names when both exist on the same release, and never creates additional catalog rows for old aliases. Historic release assets are preserved.

## Permanent releases
The canonical tag is the normalized branch name: main, lens-next-raw-first, or the special artefact-catalog-main tag. Updates queries the exact tag, verifies metadata and digest, and only falls back to numbered CI releases for eligible channels when the permanent tag is absent; the Artefact catalog rejects legacy fallback. Existing releases remain historical. A rolling publication is not an atomic multi-asset transaction; a refresh/download during replacement may need retrying. No downgrade is offered.

## Changelog
Each permanent release publishes CHANGELOG.md and embeds the same text plus its SHA-256 in update.json. Updates shows the version-specific text in a scrollable Changelog dialog; older releases without it show their technical notes. Use descriptive commits and never invent changes or validation. The shared NOUS distribution contract defines the generator. Do not create branches without explicit owner approval.
