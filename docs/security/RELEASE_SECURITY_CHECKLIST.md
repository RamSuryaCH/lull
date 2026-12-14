# Release security checklist

Run every step for each release. Steps marked **auto** also run in CI. Record the results in the
release notes or the pull request.

## Before building

- [ ] **auto** Unit and security tests pass: `./gradlew :app:testDebugUnitTest` (`ManifestSecurityTest`, `SourceSecurityTest`, domain tests).
- [ ] Instrumented tests pass on an emulator: `./gradlew :app:connectedDebugAndroidTest`.
- [ ] **auto** Android Lint has no Security-category issues: `./gradlew :app:lintRelease`.
- [ ] **auto** No known advisories: `scripts/osv-check.py` (see DEPENDENCY_AUDIT.md).
- [ ] **auto** No secrets in the history (Gitleaks in CI). Locally: `git ls-files | grep -E '\.(jks|keystore|p12|pem|env)$'` prints nothing.
- [ ] Permission changes? Update PERMISSION_INVENTORY.md, `ManifestSecurityTest` and `verify-release-apk.sh` together, with a reason.
- [ ] New data stored? Update DATA_PRIVACY.md (purpose, location, retention) and the export and delete paths.
- [ ] New component, dependency or data flow? Update THREAT_MODEL.md.
- [ ] `versionCode` and `versionName` raised in `app/build.gradle.kts`.

## Build and verify

```bash
./gradlew :app:assembleRelease
scripts/verify-release-apk.sh app/build/outputs/apk/release/app-release.apk
```

- [ ] All checks print PASS: package, not debuggable, no INTERNET, no QUERY_ALL_PACKAGES, backup off, no cleartext flag, permissions match the inventory, exported components protected, signature verifies.
- [ ] The signer certificate SHA-256 is `0f6fa27022248c7278d0c11e7f4e9bdf467e632a8596f07899b6f0210f8c2c7f`. A different value means the wrong key, and existing users can't update.
- [ ] Install over the previous release on an emulator (`adb install -r`), go through onboarding and every tab, start a session, open a blocked app, lock and unlock. No crash in logcat.
- [ ] `adb shell run-as app.lull ls` says "not debuggable". `adb shell bmgr backupnow app.lull` says "Backup is not allowed".

## Publish

- [ ] Tag `vX.Y.Z` on the commit that was built.
- [ ] Attach the APK as `Lull-X.Y.Z.apk` and put its SHA-256 in the release notes.
- [ ] Download the asset back and compare the SHA-256.
- [ ] Never attach debug builds, mapping files, keystores or `keystore.properties`.

## Signing key

- [ ] The keystore and its passwords are backed up offline, outside this machine and outside git.
- [ ] Nobody else has a copy unless they're meant to sign releases.
