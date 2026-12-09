package io.github.gamehacra.appscaler.compat

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.os.UserHandle
import android.util.Log

/**
 * Direct Binder/framework bridge to AOSP's PlatformCompat, ActivityManager, and GameManager.
 *
 * Operates exclusively via privileged priv-app permissions on Android 12–17 (API 31–37),
 * with zero root (`su`), zero shell commands, zero ADB, and zero Xposed hooks.
 */
class PrivilegedCompatBridge(private val context: Context) {

    fun applyDownscale(
        packageName: String,
        scalePercent: Int,
        isGame: Boolean
    ): Result<Unit> {
        val normalizedPercent = DownscaleChangeIds.snapToSupportedPercent(scalePercent)

        // Step 1: On Android 14+ for games, align GameManager custom mode so OEM/system
        // game services do not silently overwrite our scale later. Best-effort only.
        if (isGame && Build.VERSION.SDK_INT >= 34 &&
            PrivilegeChecker.inspect(context).canManageGameMode
        ) {
            coordinateGameManager(packageName, normalizedPercent)
        }

        // Step 2: Apply authoritative per-package override directly in PlatformCompat.
        return if (normalizedPercent >= 100) {
            clearPlatformCompatDownscale(packageName)
        } else {
            putPlatformCompatDownscale(packageName, normalizedPercent)
        }
    }

    fun readActiveScalePercent(packageName: String): Int? {
        val status = PrivilegeChecker.inspect(context)
        if (!status.canReadCompat || !status.canLogCompat) return null

        return runCatching {
            if (!isChangeEnabled(DownscaleChangeIds.DOWNSCALED, packageName)) {
                return@runCatching 100
            }
            for ((percent, changeId) in DownscaleChangeIds.DESCENDING_SCALE_ENTRIES) {
                if (isChangeEnabled(changeId, packageName)) {
                    return@runCatching percent
                }
            }
            100
        }.onFailure { err ->
            Log.w(TAG, "Unable to read active compat scale for $packageName", err)
        }.getOrNull()
    }

    fun forceStopPackage(packageName: String): Result<Unit> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return Result.failure(IllegalStateException("ActivityManager unavailable"))

        val directResult = runCatching {
            val method = ActivityManager::class.java.getMethod("forceStopPackage", String::class.java)
            method.invoke(am, packageName)
            Unit
        }
        if (directResult.isSuccess) return directResult

        return runCatching {
            val userId = resolveCurrentUserId()
            val iActivityManager = resolveIActivityManager()
            val method = iActivityManager.javaClass.getMethod(
                "forceStopPackage",
                String::class.java,
                Int::class.javaPrimitiveType
            )
            method.invoke(iActivityManager, packageName, userId)
            Unit
        }.onFailure { err ->
            Log.e(TAG, "forceStopPackage failed for $packageName", err)
        }
    }

    private fun putPlatformCompatDownscale(packageName: String, scalePercent: Int): Result<Unit> {
        val targetChangeId = DownscaleChangeIds.percentToChangeId(scalePercent)
            ?: return Result.failure(IllegalArgumentException("Unsupported scale: $scalePercent%"))

        return runCatching {
            val overrides = HashMap<Long, Any>(DownscaleChangeIds.ALL_MANAGED_CHANGE_IDS.size + 1)
            overrides[DownscaleChangeIds.DOWNSCALED] = buildPackageOverride(enabled = true)
            overrides[DownscaleChangeIds.DOWNSCALED_INVERSE] = buildPackageOverride(enabled = false)

            // Explicitly disable all other DOWNSCALE_XX IDs because AOSP CompatModePackages
            // picks the highest enabled percentage if more than one is active.
            for ((percent, changeId) in DownscaleChangeIds.SCALE_PERCENT_TO_CHANGE_ID) {
                overrides[changeId] = buildPackageOverride(enabled = (percent == scalePercent))
            }

            // Ensure targetChangeId is set even if map iteration changes
            overrides[targetChangeId] = buildPackageOverride(enabled = true)

            invokePutOverrides(packageName, overrides)
        }.onFailure { err ->
            Log.e(TAG, "Failed to put PlatformCompat overrides for $packageName ($scalePercent%)", err)
        }
    }

    private fun clearPlatformCompatDownscale(packageName: String): Result<Unit> {
        val removeResult = runCatching {
            val compatChangesClass = Class.forName("android.app.compat.CompatChanges")
            val removeMethod = compatChangesClass.getMethod(
                "removePackageOverrides",
                String::class.java,
                Set::class.java
            )
            removeMethod.invoke(null, packageName, DownscaleChangeIds.ALL_MANAGED_CHANGE_IDS)
            Unit
        }
        if (removeResult.isSuccess) return removeResult

        // Fallback: explicitly disable DOWNSCALED + all DOWNSCALE_XX via IPlatformCompat
        return runCatching {
            val overrides = HashMap<Long, Any>(DownscaleChangeIds.ALL_MANAGED_CHANGE_IDS.size)
            for (changeId in DownscaleChangeIds.ALL_MANAGED_CHANGE_IDS) {
                overrides[changeId] = buildPackageOverride(enabled = false)
            }
            invokePutOverrides(packageName, overrides)
        }.onFailure { err ->
            Log.e(TAG, "Failed to clear PlatformCompat overrides for $packageName", err)
        }
    }

    private fun invokePutOverrides(packageName: String, overrides: Map<Long, Any>) {
        val compatChangesResult = runCatching {
            val compatChangesClass = Class.forName("android.app.compat.CompatChanges")
            val putMethod = compatChangesClass.getMethod(
                "putPackageOverrides",
                String::class.java,
                Map::class.java
            )
            putMethod.invoke(null, packageName, overrides)
        }
        if (compatChangesResult.isSuccess) return

        // Direct Binder fallback to IPlatformCompat.putOverridesOnReleaseBuilds
        val platformCompat = resolveIPlatformCompat()
        val configClass = Class.forName("com.android.internal.compat.CompatibilityOverrideConfig")
        val configCtor = configClass.getConstructor(Map::class.java)
        val configObj = configCtor.newInstance(overrides)
        val method = platformCompat.javaClass.getMethod(
            "putOverridesOnReleaseBuilds",
            configClass,
            String::class.java
        )
        method.invoke(platformCompat, configObj, packageName)
    }

    private fun buildPackageOverride(enabled: Boolean): Any {
        val builderClass = Class.forName("android.app.compat.PackageOverride\$Builder")
        val builder = builderClass.getDeclaredConstructor().newInstance()
        val setEnabledMethod = builderClass.getMethod("setEnabled", Boolean::class.javaPrimitiveType)
        setEnabledMethod.invoke(builder, enabled)
        val buildMethod = builderClass.getMethod("build")
        return buildMethod.invoke(builder)
            ?: throw IllegalStateException("PackageOverride.Builder.build() returned null")
    }

    private fun isChangeEnabled(changeId: Long, packageName: String): Boolean {
        val compatChangesResult = runCatching {
            val compatChangesClass = Class.forName("android.app.compat.CompatChanges")
            val method = compatChangesClass.getMethod(
                "isChangeEnabled",
                Long::class.javaPrimitiveType,
                String::class.java,
                UserHandle::class.java
            )
            method.invoke(null, changeId, packageName, Process.myUserHandle()) as Boolean
        }
        if (compatChangesResult.isSuccess) {
            return compatChangesResult.getOrThrow()
        }

        val platformCompat = resolveIPlatformCompat()
        val method = platformCompat.javaClass.getMethod(
            "isChangeEnabledByPackageName",
            Long::class.javaPrimitiveType,
            String::class.java,
            Int::class.javaPrimitiveType
        )
        return method.invoke(platformCompat, changeId, packageName, resolveCurrentUserId()) as Boolean
    }

    private fun coordinateGameManager(packageName: String, scalePercent: Int) {
        runCatching {
            val gmClass = Class.forName("android.app.GameManager")
            val gameManager = context.getSystemService(gmClass) ?: return
            val setGameModeMethod = gmClass.getMethod(
                "setGameMode",
                String::class.java,
                Int::class.javaPrimitiveType
            )

            if (scalePercent >= 100) {
                // GAME_MODE_STANDARD = 1
                setGameModeMethod.invoke(gameManager, packageName, GAME_MODE_STANDARD)
                return
            }

            val configBuilderClass = Class.forName("android.app.GameModeConfiguration\$Builder")
            val builder = configBuilderClass.getDeclaredConstructor().newInstance()
            val setScaleMethod = configBuilderClass.getMethod(
                "setScalingFactor",
                Float::class.javaPrimitiveType
            )
            setScaleMethod.invoke(builder, scalePercent / 100f)
            val config = configBuilderClass.getMethod("build").invoke(builder)

            val configClass = Class.forName("android.app.GameModeConfiguration")
            val updateMethod = gmClass.getMethod(
                "updateCustomGameModeConfiguration",
                String::class.java,
                configClass
            )
            updateMethod.invoke(gameManager, packageName, config)
            setGameModeMethod.invoke(gameManager, packageName, GAME_MODE_CUSTOM)
        }.onFailure { err ->
            Log.d(TAG, "GameManager coordination skipped for $packageName: ${err.message}")
        }
    }

    private fun resolveIPlatformCompat(): Any {
        val binder = getServiceBinder("platform_compat")
            ?: throw IllegalStateException("platform_compat service binder not found")
        val stubClass = Class.forName("com.android.internal.compat.IPlatformCompat\$Stub")
        val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
        return asInterface.invoke(null, binder)
            ?: throw IllegalStateException("IPlatformCompat.Stub.asInterface returned null")
    }

    private fun resolveIActivityManager(): Any {
        val amClass = ActivityManager::class.java
        val getServiceResult = runCatching {
            amClass.getMethod("getService").invoke(null)
        }.getOrNull()
        if (getServiceResult != null) return getServiceResult

        val binder = getServiceBinder("activity")
            ?: throw IllegalStateException("activity service binder not found")
        val stubClass = Class.forName("android.app.IActivityManager\$Stub")
        return stubClass.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
            ?: throw IllegalStateException("IActivityManager.Stub.asInterface returned null")
    }

    private fun getServiceBinder(name: String): IBinder? {
        val smClass = Class.forName("android.os.ServiceManager")
        val method = smClass.getMethod("getService", String::class.java)
        return method.invoke(null, name) as? IBinder
    }

    private fun resolveCurrentUserId(): Int {
        return runCatching {
            val method = UserHandle::class.java.getMethod("myUserId")
            method.invoke(null) as Int
        }.getOrDefault(0)
    }

    companion object {
        private const val TAG = "AppScalerBridge"
        private const val GAME_MODE_STANDARD = 1
        private const val GAME_MODE_CUSTOM = 4
    }
}
