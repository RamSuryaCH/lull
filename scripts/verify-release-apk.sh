#!/usr/bin/env bash
# Checks a built release APK against RELEASE_SECURITY_CHECKLIST.md.
# Usage: scripts/verify-release-apk.sh path/to/app-release.apk [--allow-unsigned]
set -euo pipefail

APK="${1:?usage: verify-release-apk.sh <apk> [--allow-unsigned]}"
ALLOW_UNSIGNED="${2:-}"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
BT="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
fail=0
check() { if eval "$2"; then echo "PASS  $1"; else echo "FAIL  $1"; fail=1; fi; }

badging="$("$BT/aapt2" dump badging "$APK")"
tree="$("$BT/aapt2" dump xmltree --file AndroidManifest.xml "$APK")"
perms="$(printf '%s\n' "$badging" | sed -n "s/^uses-permission: name='\([^']*\)'.*/\1/p" | sort)"

check "package is app.lull" "printf '%s' \"\$badging\" | grep -q \"^package: name='app.lull'\""
check "not debuggable" "! printf '%s' \"\$badging\" | grep -q 'application-debuggable'"
check "no INTERNET permission" "! printf '%s\n' \"\$perms\" | grep -qx 'android.permission.INTERNET'"
check "no QUERY_ALL_PACKAGES" "! printf '%s\n' \"\$perms\" | grep -qx 'android.permission.QUERY_ALL_PACKAGES'"
check "allowBackup=false" "printf '%s' \"\$tree\" | grep -q 'allowBackup.*=false'"
check "no cleartext traffic flag" "! printf '%s' \"\$tree\" | grep -q 'usesCleartextTraffic.*=true'"

# Permissions: the app's own list plus what AndroidX libraries merge in (see PERMISSION_INVENTORY.md).
expected="$(printf '%s\n' \
  android.permission.ACCESS_NETWORK_STATE \
  android.permission.FOREGROUND_SERVICE \
  android.permission.FOREGROUND_SERVICE_SPECIAL_USE \
  android.permission.PACKAGE_USAGE_STATS \
  android.permission.POST_NOTIFICATIONS \
  android.permission.RECEIVE_BOOT_COMPLETED \
  android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS \
  android.permission.SCHEDULE_EXACT_ALARM \
  android.permission.SYSTEM_ALERT_WINDOW \
  android.permission.USE_BIOMETRIC \
  android.permission.USE_FINGERPRINT \
  android.permission.WAKE_LOCK \
  app.lull.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | sort)"
check "permissions match the inventory" "[ \"\$perms\" = \"\$expected\" ]"
if [ "$perms" != "$expected" ]; then diff <(printf '%s\n' "$expected") <(printf '%s\n' "$perms") || true; fi

# Every exported component must be the launcher activity or carry a protecting permission.
unprotected="$(printf '%s\n' "$tree" | awk '
  /E: (activity|service|receiver|provider) / { if (name != "" && isexp == "true" && perm == "" && name !~ /MainActivity$/) print name; name=""; isexp=""; perm="" }
  /A: .*android:name\(/ && name == "" { n=$0; sub(/.*name\([^)]*\)=\"?/, "", n); sub(/\".*/, "", n); name=n }
  /A: .*android:exported\(/ { isexp = ($0 ~ /=true|0xffffffff/) ? "true" : "false" }
  /A: .*android:permission\(/ { perm="set" }
  END { if (name != "" && isexp == "true" && perm == "" && name !~ /MainActivity$/) print name }')"
check "exported components are protected" "[ -z \"\$unprotected\" ]"
[ -n "$unprotected" ] && echo "      unprotected: $unprotected"

if [ "$ALLOW_UNSIGNED" = "--allow-unsigned" ]; then
  echo "SKIP  signature (unsigned CI build)"
else
  check "APK signature verifies (v2+)" "\"\$BT/apksigner\" verify --min-sdk-version 26 \"\$APK\" >/dev/null"
  "$BT/apksigner" verify --print-certs "$APK" | grep -E 'certificate (DN|SHA-256)' || true
fi
echo "SHA-256  $(shasum -a 256 "$APK" | cut -d' ' -f1)"
exit $fail
