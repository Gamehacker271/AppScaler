# AppScaler (`io.github.gamehacra.appscaler`)

Aplicación **100% de código abierto** (Licencia Apache 2.0) con diseño **Material 3** (incluyendo *Dynamic Color*) para **Android 12 a Android 17** (API 31–37), compatible con **Snapdragon, MediaTek** y cualquier otro SoC.

Permite reducir la resolución de renderizado **por aplicación o juego** sin modificar la resolución global de la pantalla (`wm size`), sin afectar el DPI del sistema, **sin root (`su`), sin ADB, sin comandos shell y sin Xposed**.

---

## Cómo funciona internamente

A diferencia de soluciones basadas en `cmd game` (que en Android 15–17 rechazan apps que no son juegos y exigen `su` + hooks Xposed en `system_server`), **AppScaler** funciona como una aplicación privilegiada (`priv-app`) que invoca directamente por Binder las APIs internas estándar de AOSP:

1. **`PlatformCompat` (`CompatChanges` / `IPlatformCompat`)**:
   - Activa `DOWNSCALED` (`168419799L`) y el factor seleccionado (`DOWNSCALE_30` … `DOWNSCALE_90`).
   - WindowManager (`CompatModePackages.getCompatScale()`) evalúa estos *Change IDs* para **cualquier paquete** (apps de usuario, apps del sistema o juegos), independientemente del fabricante o SoC.
2. **`ActivityManager.forceStopPackage()`**:
   - Reinicia la app modificada tras aplicar la escala y pregunta al usuario si desea abrirla directamente.
3. **`GameManager` (Android 14+ en juegos)**:
   - Sincroniza `GAME_MODE_CUSTOM` de forma opcional cuando la app es un juego (`CATEGORY_GAME`) para evitar conflictos con modos de juego del sistema.
4. **Persistencia tras reinicio (`Direct Boot`)**:
   - Dado que los overrides de `PlatformCompat` viven en memoria en `system_server`, `ScalePreferencesStore` guarda la configuración en *Device Protected Storage* y `BootCompletedReceiver` la reaplica automáticamente en cada arranque (`LOCKED_BOOT_COMPLETED` / `BOOT_COMPLETED`).

---

## Características principales

- **Material 3 + Dynamic Color** (Jetpack Compose).
- **4 filtros de aplicaciones**:
  1. **Usuario** (apps instaladas por el usuario)
  2. **Sistema** (apps del sistema)
  3. **Juegos** (`CATEGORY_GAME` / `FLAG_IS_GAME`)
  4. **Todas** (todas las aplicaciones)
- Filtro adicional para ver solo apps **Modificadas** y búsqueda en tiempo real por nombre o paquete.
- Selector de escala de **30% a 90%** (pasos de 5% soportados nativamente por AOSP) y **100% nativa**, con vista previa de resolución objetivo y ahorro estimado de píxeles en GPU.
- Reinicio automático de la app modificada al pulsar **Aplicar** con diálogo para **abrirla directamente**.
- Panel de **Diagnóstico de privilegios** para verificar estado `priv-app`, SoC, versión de Android y permisos concedidos.

---

## Compilación desde el código fuente

Requisitos: **JDK 17** y **Android SDK** (API 35).

```bash
# Ejecutar pruebas unitarias
./gradlew testDebugUnitTest

# Compilar APKs (debug y release)
./gradlew :app:assembleDebug :app:assembleRelease

# Generar todos los paquetes de distribución en dist/
./gradlew packageAll
```

También puedes usar los scripts independientes pasando la ruta de un APK ya compilado:
- Linux / macOS: `./packaging/scripts/package_all.sh path/to/app-release.apk`
- Windows PowerShell: `.\packaging\scripts\package_all.ps1 -ApkPath path\to\app-release.apk`

---

## Entregables generados en `dist/`

Al ejecutar `./gradlew packageAll` (o el workflow de GitHub Actions en `.github/workflows/build.yml`), se generan los 4 formatos solicitados:

1. **Proyecto Android completo** (este repositorio).
2. **Árbol para ROM / AOSP** (`dist/aosp-tree/` y plantilla en [`packaging/aosp-tree/`](packaging/aosp-tree/README.md)):
   - Incluye `Android.bp`, `appscaler.mk`, `AppScaler.apk` y los XML en `etc/permissions/` y `etc/sysconfig/`.
3. **ZIPs para Android Kitchen** ([`packaging/kitchen/`](packaging/kitchen/README.md)):
   - `dist/AppScaler-kitchen-system.zip` (`system/priv-app/AppScaler/AppScaler.apk` + `system/etc/permissions/...` + `system/etc/sysconfig/...`)
   - `dist/AppScaler-kitchen-product.zip` (`product/priv-app/AppScaler/AppScaler.apk` + `product/etc/permissions/...` + `product/etc/sysconfig/...`)
4. **Módulo flashable Magisk / KernelSU / APatch** ([`packaging/magisk-module/`](packaging/magisk-module/)):
   - `dist/AppScaler-magisk-ksu.zip`: instalar desde Magisk, KernelSU, KernelSU Next o APatch y reiniciar.

---

## Permisos privilegiados utilizados

Declarados en [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) y permitidos en `privapp-permissions-io.github.gamehacra.appscaler.xml`:
- `android.permission.OVERRIDE_COMPAT_CHANGE_CONFIG_ON_RELEASE_BUILD`
- `android.permission.OVERRIDE_COMPAT_CHANGE_CONFIG`
- `android.permission.INTERACT_ACROSS_USERS`
- `android.permission.READ_COMPAT_CHANGE_CONFIG`
- `android.permission.LOG_COMPAT_CHANGE`
- `android.permission.FORCE_STOP_PACKAGES`
- `android.permission.MANAGE_GAME_MODE`

Además se incluye `hiddenapi-package-whitelist-io.github.gamehacra.appscaler.xml` en `etc/sysconfig/` para permitir el acceso a las APIs internas de Android sin necesidad de firmar con la *platform key* de la ROM (ideal para módulos Magisk/KernelSU).
