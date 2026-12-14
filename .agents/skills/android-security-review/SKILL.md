---
name: android-security-review
description: Run a security review of Lull code, configuration or a release candidate - automated checks first, then a manual OWASP MASVS v2 review using the vendored mobile-code-review data - and record evidence-based findings in docs/security/SECURITY_AUDIT.md. Use when asked for a security review, before a release, or when a change touches permissions, the manifest, storage, crypto, IPC, dependencies or build signing.
metadata:
  owner: lull
---

# Android security review (Lull)

The project-level record is `docs/security/SECURITY_AUDIT.md`; the context is `THREAT_MODEL.md`, `PERMISSION_INVENTORY.md` and `DATA_PRIVACY.md` in the same folder. This skill adapts the procedure in the vendored OWASP skill `mobile-code-review` (`.agents/skills/mobile-code-review/`) to Lull.

## 1. Automated checks (always run; quote the output)

```bash
./gradlew :app:testDebugUnitTest          # ManifestSecurityTest + SourceSecurityTest + the rest
./gradlew :app:lintRelease                # then count Security-category issues in app/build/reports/lint-results-release.xml
./gradlew :app:assembleRelease && scripts/verify-release-apk.sh app/build/outputs/apk/release/app-release.apk
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > /tmp/deps.txt && python3 scripts/osv-check.py /tmp/deps.txt
```

Use `--allow-unsigned` and `app-release-unsigned.apk` when no signing key is present.

## 2. Manual review by MASVS group

For each group the scope touches, read `.agents/skills/mobile-code-review/data/masvs/MASVS-<GROUP>.md` and the Android MASTG tests it lists in `data/mastg/`, then check the code:

| Group | Lull focus | Specialist skill |
|---|---|---|
| STORAGE | Room, DataStore, export, backup rules, logs | `secure-storage-audit` |
| CRYPTO | None today; anything new | `crypto-review` |
| AUTH | None today; an app lock would be new | `crypto-review` (Keystore-bound BiometricPrompt) |
| NETWORK | No INTERNET permission; keep it that way | `network-security-check` |
| PLATFORM | Exported components, intents, PendingIntents, overlay, lock screen | `platform-interaction-review`, `permission-management` |
| CODE | Dependencies, R8, debuggable flag, SDK levels | `dependency-security`, `release-check` |
| RESILIENCE | Not a goal for an open-source app with no secrets; note only | none |
| PRIVACY | Data minimisation, retention, deletion, disclosures | `privacy-audit` |

Skip groups the scope doesn't touch, and say which ones you skipped.

## 3. Findings

Use the next free `LULL-SEC-NNN` ID. Each finding needs: severity (Critical, High, Medium, Low, Info as defined in `docs/security/SECURITY_AUDIT.md`), file and line, explanation, impact, evidence or reproduction, fix, status, and retest result. Use the vendored `templates/finding.md` layout if a standalone report is wanted.

- No finding without evidence (code reference, command output or a reproduction).
- No "fixed" without a retest. A guard test is the best retest.
- Never weaken a security test to make a build pass.
- Never write that Lull is "secure" or "MASVS compliant". Write what was checked and what was not.

## 4. Dynamic checks (emulator you control)

From `SECURITY_AUDIT.md`, D1 to D10: start non-exported components with `adb shell am start/startservice/broadcast` (expect denial), `adb shell run-as app.lull` (expect "not debuggable" on release), `adb shell bmgr backupnow app.lull` (expect "Backup is not allowed"), revoke permissions with `appops` and check the UI, read `adb logcat --pid` for leaks.
