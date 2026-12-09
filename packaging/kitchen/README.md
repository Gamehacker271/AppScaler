# AppScaler — Android Kitchen (`system/` & `product/`) Package

Ready-to-merge partition overlays for ROM kitchens (SuperR's Kitchen, CRB, Android Kitchen, etc.).

## Generated ZIPs

Running `./gradlew packageKitchenZips` (or `package_all.ps1` / `package_all.sh`) generates two ZIP files inside `dist/`:

1. **`AppScaler-kitchen-system.zip`** (for `/system` or `/system/system` SAR layouts):
   ```text
   system/
   ├── etc/
   │   ├── permissions/privapp-permissions-io.github.gamehacra.appscaler.xml
   │   └── sysconfig/hiddenapi-package-whitelist-io.github.gamehacra.appscaler.xml
   └── priv-app/
       └── AppScaler/
           └── AppScaler.apk
   ```

2. **`AppScaler-kitchen-product.zip`** (for `/product` partition layouts):
   ```text
   product/
   ├── etc/
   │   ├── permissions/privapp-permissions-io.github.gamehacra.appscaler.xml
   │   └── sysconfig/hiddenapi-package-whitelist-io.github.gamehacra.appscaler.xml
   └── priv-app/
       └── AppScaler/
           └── AppScaler.apk
   ```

> **Note:** Always extract the chosen archive into the matching partition of your ROM project. Never place the APK in `product/priv-app` while putting the XMLs in `system/etc` (Android's `PrivAppPermissions` check enforces matching partitions).
