---
name: release-check
description: Prepare and verify a Lull release - version bump, tests, Lint, signed release build, APK security checks, install-over-previous test, checksums, tag and GitHub release notes - following docs/security/RELEASE_SECURITY_CHECKLIST.md. Use when asked to prepare, verify or ship a release. Never uploads, tags or publishes without an explicit request from the owner.
metadata:
  owner: lull
---

# Release check (Lull)

The checklist is `docs/security/RELEASE_SECURITY_CHECKLIST.md`; this skill is how to run it. It covers both release readiness and the release security gate.

## 1. Prepare

- Raise `versionCode` (must increase) and `versionName` in `app/build.gradle.kts`.
- Read the commits since the last tag (`git log --oneline $(git describe --tags --abbrev=0)..HEAD`) and draft notes in plain language.
- Permission, data or component changes since the last release need `permission-management`, `privacy-audit` or `platform-interaction-review` results before shipping.

## 2. Verify (all must pass; quote the results)

```bash
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
scripts/verify-release-apk.sh app/build/outputs/apk/release/app-release.apk
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > /tmp/deps.txt && python3 scripts/osv-check.py /tmp/deps.txt
./gradlew :app:connectedDebugAndroidTest   # emulator required
```

- The signer certificate SHA-256 must be `0f6fa27022248c7278d0c11e7f4e9bdf467e632a8596f07899b6f0210f8c2c7f`.
- Lint: 0 issues in the Security category.
- R8: keep `app/build/outputs/mapping/release/mapping.txt` privately for crash decoding. Never attach it to a release.

## 3. Install and use it

On the emulator, `adb install -r` over the previous release (proves the same key and that the upgrade keeps data). Then go through onboarding (fresh install too), every tab, start a session, open a blocked app, lock and unlock, and end the session. Check `adb logcat` for `FATAL EXCEPTION`.

## 4. Publish (only when the owner asks)

```bash
cp app/build/outputs/apk/release/app-release.apk /tmp/Lull-X.Y.Z.apk
shasum -a 256 /tmp/Lull-X.Y.Z.apk
git tag -a vX.Y.Z -m "Lull X.Y.Z" && git push origin vX.Y.Z
gh release create vX.Y.Z /tmp/Lull-X.Y.Z.apk --title "Lull X.Y.Z" --notes-file notes.md
```

Download the asset back and compare its SHA-256. CI never signs or publishes.

An AAB for Google Play (`./gradlew :app:bundleRelease`) needs Play App Signing set up by the owner first, plus the Play policy items in `SECURITY_AUDIT.md` (LULL-SEC-009).
