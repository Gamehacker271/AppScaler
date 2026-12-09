# AppScaler (`io.github.gamehacra.appscaler`)

100% open-source (**Apache-2.0**) **Material 3** privileged Android app (`priv-app`) for **Android 12 to Android 17** (API 31–37), compatible with **Snapdragon, MediaTek**, and any other SoC.

AppScaler changes the rendering resolution **per application or game** without modifying global display resolution (`wm size`), without altering system DPI, and **without root (`su`), ADB, shell commands, or Xposed hooks**.

---

## How It Works

Unlike tools relying on `cmd game` (which in Android 15–17 reject non-game apps and require `su` + Xposed hooks inside `system_server`), **AppScaler** operates as a privileged system app (`priv-app`) communicating directly via Binder with standard AOSP framework APIs:

1. **`PlatformCompat` (`CompatChanges` / `IPlatformCompat`)**:
   - Enables the `DOWNSCALED` gatekeeper (`168419799L`) and the chosen scaling factor (`DOWNSCALE_30` through `DOWNSCALE_90`).
   - WindowManager (`CompatModePackages.getCompatScale()`) evaluates these Change IDs for **any package** (user apps, system apps, and games), regardless of OEM or SoC.
   - Only Change IDs reported as `@Overridable` on the target Android version are included, ensuring clean compatibility across Android 12–17.
2. **`ActivityManager.forceStopPackage()`**:
   - Restarts the modified package immediately after applying a scale and prompts whether to launch it directly.
3. **`GameManager` (Android 14+ for games)**:
   - Best-effort coordination with `GAME_MODE_CUSTOM` on `CATEGORY_GAME` packages so OEM game services do not overwrite the chosen scale.
4. **Reboot Persistence (`Direct Boot`)**:
   - Because `PlatformCompat` overrides are stored in memory inside `system_server`, `ScalePreferencesStore` persists user choices in *Device Protected Storage* and `BootCompletedReceiver` (`directBootAware="true"`) automatically re-applies them on `LOCKED_BOOT_COMPLETED` / `BOOT_COMPLETED`.

---

## Features

- **Material 3 + Dynamic Color** (Jetpack Compose).
- **4 Category Filters**:
  1. **User** (user-installed apps)
  2. **System** (system apps)
  3. **Games** (`CATEGORY_GAME` / `FLAG_IS_GAME`)
  4. **All** (all installed apps)
- Additional **Modified** filter chip, live search by app name or package ID, and native screen resolution badge.
- Scale selector from **30% to 90%** (native AOSP 5% increments) and **100% native**, showing target pixel dimensions and estimated GPU pixel reduction.
- Automatic app restart on **Apply** with an instant **Open app** prompt.
- **Settings** bottom sheet with:
  - In-app **Language picker** supporting **19 languages** (English default, plus Spanish, Russian, Simplified Chinese, Indonesian, Portuguese Brazil, Turkish, Vietnamese, Thai, Arabic, Traditional Chinese, German, French, Italian, Polish, Ukrainian, Japanese, Korean, and Hindi).
  - Toggle to show non-launchable/background packages.
  - Re-apply saved scales, privilege diagnostics, and Reset all resolutions.

---

## Supported Languages

| Code | Language | Directory |
| :--- | :--- | :--- |
| `en` | English (Default) | `values/` |
| `es` | Spanish | `values-es/` |
| `ru` | Russian | `values-ru/` |
| `zh-CN` | Chinese (Simplified) | `values-zh-rCN/` |
| `id` | Indonesian | `values-in/` |
| `pt-BR` | Portuguese (Brazil) | `values-pt-rBR/` |
| `tr` | Turkish | `values-tr/` |
| `vi` | Vietnamese | `values-vi/` |
| `th` | Thai | `values-th/` |
| `ar` | Arabic | `values-ar/` |
| `zh-TW` | Chinese (Traditional) | `values-zh-rTW/` |
| `de` | German | `values-de/` |
| `fr` | French | `values-fr/` |
| `it` | Italian | `values-it/` |
| `pl` | Polish | `values-pl/` |
| `uk` | Ukrainian | `values-uk/` |
| `ja` | Japanese | `values-ja/` |
| `ko` | Korean | `values-ko/` |
| `hi` | Hindi | `values-hi/` |

---

## Building from Source

Requirements: **JDK 17** and **Android SDK** (API 35).

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build Debug and Release APKs
./gradlew :app:assembleDebug :app:assembleRelease

# Generate all distribution packages in dist/
./gradlew packageAll
```

Standalone packaging scripts (pass a compiled APK path if needed):
- Linux / macOS: `./packaging/scripts/package_all.sh path/to/app-release.apk`
- Windows PowerShell: `.\packaging\scripts\package_all.ps1 -ApkPath path\to\app-release.apk`

---

## Distribution Deliverables

Every build via `./gradlew packageAll` or [GitHub Actions](.github/workflows/build.yml) produces:

1. **Release APK**: `AppScaler-vX.Y.Z-release.apk`
2. **AOSP / Custom ROM Build Tree** ([`packaging/aosp-tree/`](packaging/aosp-tree/README.md) & `AppScaler-aosp-tree.zip`):
   - Contains `Android.bp`, `appscaler.mk`, `AppScaler.apk`, `etc/permissions/privapp-permissions-io.github.gamehacra.appscaler.xml`, and `etc/sysconfig/hiddenapi-package-whitelist-io.github.gamehacra.appscaler.xml`.
3. **Android Kitchen Partition Overlays** ([`packaging/kitchen/`](packaging/kitchen/README.md)):
   - `AppScaler-kitchen-system.zip` (`system/priv-app/AppScaler/` with extracted `lib/<arch>/*.so` + `system/etc/permissions/` + `system/etc/sysconfig/`)
   - `AppScaler-kitchen-product.zip` (`product/priv-app/AppScaler/` with extracted `lib/<arch>/*.so` + `product/etc/permissions/` + `product/etc/sysconfig/`)
4. **Magisk / KernelSU / APatch Flashable Module** ([`packaging/magisk-module/`](packaging/magisk-module/)):
   - `AppScaler-magisk-ksu.zip`: flash in Magisk, KernelSU, KernelSU Next, or APatch and reboot.
   - Includes `service.sh` to automatically register AppScaler as an `UPDATED_SYSTEM_APP` in `/data/app` on boot while keeping full `priv-app` privileges, preventing `Resources == null` (`GraphicsEnvironment.queryAngleChoice`) crashes and missing launcher icons when KernelSU `umount` or Magisk DenyList is active.

---

## Privileged Permissions

Declared in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) and allowlisted in `privapp-permissions-io.github.gamehacra.appscaler.xml`:
- `android.permission.OVERRIDE_COMPAT_CHANGE_CONFIG_ON_RELEASE_BUILD`
- `android.permission.OVERRIDE_COMPAT_CHANGE_CONFIG`
- `android.permission.INTERACT_ACROSS_USERS`
- `android.permission.READ_COMPAT_CHANGE_CONFIG`
- `android.permission.LOG_COMPAT_CHANGE`
- `android.permission.FORCE_STOP_PACKAGES`
- `android.permission.MANAGE_GAME_MODE`

Also includes `hiddenapi-package-whitelist-io.github.gamehacra.appscaler.xml` in `etc/sysconfig/` so ART permits internal framework calls without requiring ROM platform-key signing.
