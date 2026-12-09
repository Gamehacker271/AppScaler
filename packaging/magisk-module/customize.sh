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
ui_print "- Installing privileged APK & permission XMLs..."

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm_recursive "$MODPATH/system/priv-app" 0 0 0755 0644
set_perm "$MODPATH/system/priv-app/AppScaler/AppScaler.apk" 0 0 0644

ui_print "- Done! Reboot your device to activate priv-app permissions."
