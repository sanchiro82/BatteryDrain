#!/usr/bin/env bash
# Grants BatteryDrain the developer permissions it needs, over ADB.
# Needs a phone connected with USB or wireless debugging enabled.
# Run it once; the permissions survive reboots. Without a computer you can use Shizuku instead:
# the app grants the same permissions itself from the Actions tab.
set -uo pipefail

PKG=io.github.sanchiro82.battery
ADB=${ADB:-$(command -v adb || echo "$HOME/Library/Android/sdk/platform-tools/adb")}

"$ADB" get-state >/dev/null || { echo "No ADB device found"; exit 1; }
"$ADB" shell pm path "$PKG" >/dev/null || { echo "Install the app first ($PKG)"; exit 1; }

failed=0
# PACKAGE_USAGE_STATS: Android 16 needs both the permission and the GET_USAGE_STATS app-op
# before batterystats can be dumped.
for perm in DUMP BATTERY_STATS WRITE_SECURE_SETTINGS PACKAGE_USAGE_STATS; do
  "$ADB" shell pm grant "$PKG" "android.permission.$perm" >/dev/null 2>&1
  if "$ADB" shell dumpsys package "$PKG" | grep -q "android.permission.$perm: granted=true"; then
    echo "OK   $perm"
  else
    echo "FAIL $perm"; failed=1
  fi
done
for op in GET_USAGE_STATS WRITE_SETTINGS; do
  "$ADB" shell appops set "$PKG" "$op" allow >/dev/null 2>&1
  if "$ADB" shell appops get "$PKG" "$op" | grep -q "$op: allow"; then
    echo "OK   $op"
  else
    echo "FAIL $op"; failed=1
  fi
done

# Charging monitor: notifications plus an exemption from battery optimisation, so the foreground
# service can start from the background when you plug in the charger (Android 12+).
"$ADB" shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 \
  && echo "OK   POST_NOTIFICATIONS" || echo "SKIP POST_NOTIFICATIONS (grant it in the app)"
if "$ADB" shell dumpsys deviceidle whitelist +"$PKG" 2>&1 | grep -q "Added\|already"; then
  echo "OK   battery optimisation exemption (charging monitor can start by itself)"
else
  echo "SKIP battery optimisation exemption: start the monitor from the notification"
fi

# App names from Private Space or a work profile (optional; without it Android 15+ shows UID numbers)
"$ADB" shell pm grant "$PKG" android.permission.INTERACT_ACROSS_USERS >/dev/null 2>&1
if "$ADB" shell dumpsys package "$PKG" | grep -q "android.permission.INTERACT_ACROSS_USERS: granted=true"; then
  echo "OK   INTERACT_ACROSS_USERS (app names from other profiles)"
else
  echo "SKIP INTERACT_ACROSS_USERS: apps from Private Space will show as UID numbers"
fi

# Floating overlay (optional): draw over other apps
"$ADB" shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow >/dev/null 2>&1
if "$ADB" shell appops get "$PKG" SYSTEM_ALERT_WINDOW | grep -q "allow"; then
  echo "OK   SYSTEM_ALERT_WINDOW (floating overlay)"
else
  echo "SKIP SYSTEM_ALERT_WINDOW: the app asks for it when you turn the overlay on"
fi

if [ "$failed" -ne 0 ]; then
  cat <<'MSG'

The phone rejected some commands (the ADB shell lacks GRANT_RUNTIME_PERMISSIONS / MANAGE_APP_OPS_MODES).
On OnePlus, OPPO and realme, enable "Disable permission monitoring" in Developer options and run this again.
Alternatively, start Shizuku and let the app grant the permissions itself.
MSG
fi

exit "$failed"
