#!/system/bin/sh
MODDIR=${0%/*}
PKG="io.github.gamehacra.appscaler"
APK="$MODDIR/system/priv-app/AppScaler/AppScaler.apk"

# Wait for Android boot and PackageManager readiness
WAIT_COUNT=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$WAIT_COUNT" -lt 90 ]; do
  sleep 2
  WAIT_COUNT=$((WAIT_COUNT + 1))
done

WAIT_PM=0
while ! pm path android >/dev/null 2>&1 && [ "$WAIT_PM" -lt 30 ]; do
  sleep 2
  WAIT_PM=$((WAIT_PM + 1))
done

[ -f "$APK" ] || exit 0

MOD_VC="$(grep -m1 '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | cut -d= -f2 | tr -d '\r\n')"
CUR_PATH="$(pm path "$PKG" 2>/dev/null | head -n1)"
CUR_VC="$(dumpsys package "$PKG" 2>/dev/null | grep -m1 'versionCode=' | sed -E 's/.*versionCode=([0-9]+).*/\1/')"

# Ensure AppScaler is registered as UPDATED_SYSTEM_APP in /data/app so Launcher
# and app namespaces (including KernelSU umount / Magisk DenyList) can always
# read resources.arsc and icons without GraphicsEnvironment Resources == null crashes.
NEEDS_INSTALL=0
case "$CUR_PATH" in
  *"/data/app/"*) ;;
  *) NEEDS_INSTALL=1 ;;
esac

if [ -n "$MOD_VC" ] && [ "$CUR_VC" != "$MOD_VC" ]; then
  NEEDS_INSTALL=1
fi

if [ "$NEEDS_INSTALL" -eq 1 ]; then
  TMP_APK="/data/local/tmp/AppScaler.apk"
  cp -f "$APK" "$TMP_APK"
  chmod 0644 "$TMP_APK"
  pm install -r -g --user 0 "$TMP_APK" >/dev/null 2>&1 || pm install -r "$TMP_APK" >/dev/null 2>&1
  rm -f "$TMP_APK"
fi
