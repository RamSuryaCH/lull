---
name: permission-management
description: Decide, add, request and handle Android permissions in Lull - justification, least-privileged alternative, request timing, denial and revocation handling - and keep the manifest, PERMISSION_INVENTORY.md, ManifestSecurityTest and verify-release-apk.sh in step. Use before adding or removing any uses-permission, special access (usage access, overlay, exact alarms, battery) or runtime request.
metadata:
  owner: lull
---

# Permission management (Lull)

Start from `docs/security/PERMISSION_INVENTORY.md`. Lull's promise is that it asks for little and explains every request.

## Before adding a permission

Answer all six in the PR description and in the inventory table:

1. Which feature needs it, and what breaks without it?
2. Is there a less privileged alternative? (For example: a `<queries>` intent instead of `QUERY_ALL_PACKAGES`; the system file picker instead of storage permissions; inexact alarms instead of exact ones.)
3. When is it requested? In context, at the moment the feature needs it, never as a batch in onboarding (onboarding asks only for usage access and overlay, each with "Not now").
4. What happens when the user denies it?
5. How is revocation detected? Lull re-reads `PermissionState` (`system/Permissions.kt`) on every resume via `MainViewModel.onResume()`, so add the new check there.
6. What does the UI show while it's missing? Reuse the Home warning card and the Settings Permissions rows.

## Then change, in one commit

- `app/src/main/AndroidManifest.xml` with a comment stating the reason.
- `docs/security/PERMISSION_INVENTORY.md` (row, request timing, denial behaviour).
- `app/src/test/kotlin/app/stillwater/security/ManifestSecurityTest.kt`, `permissionsMatchTheInventory` allow-list.
- `scripts/verify-release-apk.sh` expected list (merged permissions, including anything a library adds).
- Run `platform-interaction-review` and `android-security-review` on the change.

## Lull-specific notes

| Permission | Rule |
|---|---|
| `PACKAGE_USAGE_STATS` | Special access via `Settings.ACTION_USAGE_ACCESS_SETTINGS`; explain before sending the user there; detect with AppOps on resume |
| `SYSTEM_ALERT_WINDOW` | Used only to start the block screen from the background; never draw overlay windows |
| `POST_NOTIFICATIONS` | Android 13+; requested after the first session starts; blocking must work without it |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` text accurate |
| `RECEIVE_BOOT_COMPLETED` | Receiver stays non-exported and checks the action |
| `SCHEDULE_EXACT_ALARM` | Optional; behaviour must be correct, just later, without it |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Only from an explicit tap in Settings; Google Play restricts it (LULL-SEC-009) |
| `QUERY_ALL_PACKAGES`, `INTERNET`, accessibility service | Not allowed. The security tests fail if they appear. Changing this needs an owner decision and an ADR |
| Biometric (`USE_BIOMETRIC`) | Only with a real feature (an app lock), via `BiometricPrompt` bound to a Keystore key (`crypto-review`) |

Never work around a denial (no repeated prompts, no hidden retries, no misleading copy).
