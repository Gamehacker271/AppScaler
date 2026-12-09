#!/system/bin/sh
SKIPUNZIP=0

ui_print "========================================="
ui_print "               AppScaler                 "
ui_print "   Per-App Resolution Scaler (priv-app)  "
ui_print "========================================="

if [ "$API" -lt 31 ]; then
  abort "! Android 12 (API 31) or higher is required. Detected API: $API"
fi

ui_print "- Detected Android API: $API ($ARCH)"
ui_print "- Setting SELinux contexts and permissions..."

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm_recursive "$MODPATH/system" 0 0 0755 0644 u:object_r:system_file:s0
set_perm "$MODPATH/system/priv-app/AppScaler/AppScaler.apk" 0 0 0644 u:object_r:system_file:s0
if [ -d "$MODPATH/system/priv-app/AppScaler/lib" ]; then
  set_perm_recursive "$MODPATH/system/priv-app/AppScaler/lib" 0 0 0755 0755 u:object_r:system_lib_file:s0
fi
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755

ui_print "- Clearing package cache for clean priv-app scan..."
rm -rf /data/system/package_cache/* 2>/dev/null || true

ui_print "- Done! Reboot your device to activate AppScaler."
