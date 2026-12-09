# AppScaler — AOSP / Custom ROM Build Tree

This directory is a drop-in Soong module (`Android.bp`) + product makefile (`appscaler.mk`) for AOSP, LineageOS, PixelOS, crDroid, Evolution X, HyperOS ports, and other custom ROMs (Android 12–17, API 31–37, Snapdragon & MediaTek).

## Integration

1. Build the APK (`./gradlew :app:assembleRelease`) and run `./gradlew packageAospTree` (or copy `AppScaler.apk` into `packages/apps/AppScaler/AppScaler.apk`).
2. Copy the `aosp-tree` directory to `packages/apps/AppScaler/` inside your ROM source tree.
3. In your `device.mk` or `vendor/*.mk`:
   ```makefile
   $(call inherit-product, packages/apps/AppScaler/appscaler.mk)
   ```
4. If you prefer `/product/priv-app` instead of `/system/priv-app`, uncomment `product_specific: true` in **all three** targets (`AppScaler`, `privapp-permissions-io.github.gamehacra.appscaler.xml`, and `hiddenapi-package-whitelist-io.github.gamehacra.appscaler.xml`) inside `Android.bp`.

> **Important AOSP Rule:** The `privapp-permissions` XML and `sysconfig` XML must always live in the **same partition** as the APK (`system` ↔ `system`, `product` ↔ `product`, `system_ext` ↔ `system_ext`).
