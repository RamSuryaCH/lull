# Data and privacy

This page describes what the code actually does (reviewed 2026-12-14, updated 2026-12-15). It is also the basis for a
public privacy policy.

## The short version

Lull keeps everything on your phone. It has no internet permission, so it cannot send anything
anywhere. There is no account, no analytics, no ads, no crash reporting and no third-party SDK
that collects data. Lull does not sell, share or monetise any data, because it never has any to give.

## What is stored, and why

| Data | Why it's needed | Where | Kept for |
|---|---|---|---|
| Daily screen-time total and pickups | Screen time charts (7 / 30 / 90 days), weekly insights | Room `usage_days` | 730 days, then pruned automatically |
| The 30 most-used apps per day (package name and milliseconds) | Per-app breakdown for past days | Room `usage_day_apps` | 730 days, then pruned automatically |
| Opens per limited app per day | Enforcing open-count limits | Room `intention_days` | 35 days, then pruned automatically |
| App limits, schedules, focus groups (package names, times, names you typed) | The rules you set | Room | Until you delete them |
| Focus sessions and focused-minute events | Progress, the garden, history | Room | Until you delete all data |
| Streak, goal, commitment lock, emergency-exit time, theme and notification choices, "Instead of scrolling" ideas | Settings and the self-control features | DataStore (`files/datastore/settings.preferences_pb`) | Until you delete all data |

**Not stored:** what you do inside other apps, screen content, keystrokes, location, contacts,
device identifiers, advertising ID or account details. Today's per-app figures are read from
Android's own usage statistics when a screen needs them. Only the daily summaries above are saved.

**Retired fields:** older builds could store an age bracket and a guess of your daily screen time.
Nothing uses them now, so Lull erases any saved value when it starts (LULL-SEC-005).

## Installed apps

Lull lists apps that have a launcher icon so you can pick which to limit. It uses a narrow package
visibility query (launcher, home and camera intents), not `QUERY_ALL_PACKAGES`. The list is read
when needed and never saved, except for the packages you chose.

## Protection at rest

- All files are in Lull's private app storage. Other apps can't read them, and Android's file-based
  encryption protects them while the phone is locked and powered off.
- There is no extra app-level encryption (SQLCipher or Keystore-wrapped keys). The key would have
  to live on the same phone, so it would add little against an attacker who already defeats the
  sandbox, and it would add maintenance and a new failure mode. This is a deliberate, documented
  decision (SECURITY_AUDIT.md, LULL-SEC-008) and is revisited if Lull ever stores secrets.
- **No backup:** `allowBackup=false`, and the data extraction rules exclude every domain, so
  nothing goes to Google Drive backup or device-to-device transfer.

## Your controls

- **App lock (optional):** Settings > Privacy > App lock asks for your fingerprint, face or screen lock
  before Lull opens (and again after a minute away), before exporting and before deleting data. While it's
  on, Lull's screens are hidden in Recents and can't be screenshotted. Lull never sees or stores your
  biometrics or PIN; Android checks them. App lock protects the screens, not the files: data is stored the
  same way either way.
- **Export:** Settings > Data > Export data writes a JSON file through the system file picker. It
  contains your limits, schedules, focus groups, sessions, screen-time totals and progress. It isn't
  encrypted, and the row says so. Lull never exports without your action.
- **Delete:** Settings > Data > Delete all data clears every Room table and every setting, then stops
  blocking. While the commitment lock is on, deletion waits until the lock ends. That is the purpose
  of the lock. Uninstalling Lull also removes everything.
- **Permissions:** every permission can be revoked in Android settings. Lull detects it and explains
  what stops working (PERMISSION_INVENTORY.md).

## Logs and crash data

The app code doesn't log. A unit test fails the build if logging is added. There is no crash
reporter. If Android records a crash, it stays on the phone.

## Children

Lull collects nothing, so it collects nothing from children either. It doesn't ask for age. (An
older build had an optional age bracket. It is erased as described above.)
