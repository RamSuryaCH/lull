---
name: secure-storage-audit
description: Audit how Lull stores data - Room tables, DataStore keys, files, the JSON export, backup and device-transfer rules, retention pruning and "Delete all data" coverage - when a change adds or changes stored data, or for a periodic storage review. Applies the vendored secure-storage, encrypted-databases and keystore-keychain skills only when the threat model justifies encryption.
metadata:
  owner: lull
---

# Secure storage audit (Lull)

## Inventory (keep current in `docs/security/DATA_PRIVACY.md`)

| Store | Location | Contents |
|---|---|---|
| Room `stillwater.db` | app-private `databases/` | Limits, schedules, focus groups, sessions, progress, daily usage totals, top apps per day |
| DataStore `settings` | app-private `files/datastore/` | Settings, streak, lock and emergency timestamps, ideas |
| JSON export | Where the user picks, via `ActivityResultContracts.CreateDocument` | Copy of the above, plaintext |
| Nothing else | No external storage, caches of user data, temp files or shared files |

## Checks

1. **Location:** only app-private storage. `SourceSecurityTest.noInsecureFileModes` must pass. No `getExternal*`, no world-readable modes, no `FileProvider` unless reviewed with `platform-interaction-review`.
2. **Backup:** `allowBackup=false`, `fullBackupContent=false`, and `res/xml/data_extraction_rules.xml` excludes every domain for cloud backup and device transfer (`ManifestSecurityTest.backupIsOff`; dynamic: `adb shell bmgr backupnow app.lull` says "Backup is not allowed").
3. **Retention:** every growing table has a pruning rule (`UsageHistoryRules.KEEP_DAYS` = 730 days for usage history; 35 days for `intention_days` in `ProgressRepository`). A new growing table needs one, or a written reason.
4. **Deletion:** "Delete all data" (`SettingsViewModel.resetAll`) runs `clearAllTables()` and `SettingsStore.clearAll()`. A new store outside Room or DataStore must be cleared there too. Retired keys are erased (`SettingsStore.dropRetiredFields`).
5. **Export:** includes only what the user would expect; the UI says it's unencrypted; there is no import today. If import is added, validate it strictly (schema, sizes, package-name format) and treat the file as untrusted input.
6. **Logs:** no stored data appears in logs (`SourceSecurityTest.noLogging`).
7. **Secrets:** Lull stores no passwords or tokens. If that changes, they go in Keystore-protected storage, never in DataStore plaintext; see the vendored `secure-storage` and `keystore-keychain` skills, and run `crypto-review`.

## Encryption decision

App-level encryption is not used (accepted finding LULL-SEC-008: sandbox, file-based encryption, no backup, no secrets). Revisit it, using the vendored `encrypted-databases` skill, only if the threat model gains a scenario where it changes the outcome. Don't add SQLCipher or Tink without that justification and a `dependency-security` review.
