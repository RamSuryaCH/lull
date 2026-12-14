---
name: privacy-audit
description: Audit a Lull change for privacy - what personal data is collected, why, where it is stored, how long it is kept, whether it can leave the phone, and how the user sees, exports and deletes it - and keep docs/security/DATA_PRIVACY.md truthful. Use when a feature stores new data, reads new system data (usage, installed apps), adds a dependency, or changes export, deletion or permissions.
metadata:
  owner: lull
---

# Privacy audit (Lull)

Lull's promise (`PRODUCT.md`, `docs/security/DATA_PRIVACY.md`): everything stays on the phone, nothing is collected for anyone else, and the user can see, export and delete their data. Screen-time history, app names and focus behaviour are sensitive personal data.

## Questions for every change

1. **What data?** List every new field, including derived data (for example "most used app").
2. **Purpose:** which visible feature uses it? Data with no feature is not stored. (Retired fields are erased: `SettingsStore.dropRetiredFields`.)
3. **Minimum:** can the feature work with less (a daily total instead of events, top 30 apps instead of all, no timestamps)?
4. **Retention:** when is it pruned? Add a rule like `UsageHistoryRules.KEEP_DAYS`.
5. **Leaving the phone:** network (must stay impossible: no INTERNET), backup (off), export (user-initiated only), logs (none), notifications and the lock screen (private visibility, nothing shown over the keyguard).
6. **Visibility and control:** is it included in the export and erased by "Delete all data"? Is the disclosure in Settings > Privacy (`PrivacyScreen` in `SettingsScreen.kt`) still accurate?
7. **Third parties:** no analytics, ads, crash reporting or tracking SDKs. A library that phones home or adds `INTERNET` is rejected (`dependency-security`).
8. **Other apps' data:** read only what the feature needs from `UsageStatsManager` and `PackageManager`; no `QUERY_ALL_PACKAGES`.

## Output

Update `docs/security/DATA_PRIVACY.md` (the table "What is stored, and why") in the same change. Report gaps as findings in `SECURITY_AUDIT.md` with MASVS-PRIVACY references. The vendored `privacy-by-design` skill has general guidance; Lull's stricter rules above win.
