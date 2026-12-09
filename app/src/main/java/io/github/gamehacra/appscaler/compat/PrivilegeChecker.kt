package io.github.gamehacra.appscaler.compat

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build

data class PrivilegeStatus(
    val isSystemApp: Boolean,
    val isPrivilegedApp: Boolean,
    val canOverrideCompat: Boolean,
    val canOverrideCompatAll: Boolean,
    val canInteractAcrossUsers: Boolean,
    val canReadCompat: Boolean,
    val canLogCompat: Boolean,
    val canForceStop: Boolean,
    val canManageGameMode: Boolean,
    val androidRelease: String,
    val sdkInt: Int,
    val socInfo: String,
    val installPath: String
) {
    val isReady: Boolean
        get() = canOverrideCompat && canForceStop && canInteractAcrossUsers
}

object PrivilegeChecker {
    const val PERM_OVERRIDE_COMPAT =
        "android.permission.OVERRIDE_COMPAT_CHANGE_CONFIG_ON_RELEASE_BUILD"
    const val PERM_OVERRIDE_COMPAT_ALL =
        "android.permission.OVERRIDE_COMPAT_CHANGE_CONFIG"
    const val PERM_INTERACT_ACROSS_USERS =
        "android.permission.INTERACT_ACROSS_USERS"
    const val PERM_READ_COMPAT = "android.permission.READ_COMPAT_CHANGE_CONFIG"
    const val PERM_LOG_COMPAT = "android.permission.LOG_COMPAT_CHANGE"
    const val PERM_FORCE_STOP = "android.permission.FORCE_STOP_PACKAGES"
    const val PERM_MANAGE_GAME_MODE = "android.permission.MANAGE_GAME_MODE"

    private const val PRIVATE_FLAG_PRIVILEGED = 1 shl 3

    fun inspect(context: Context): PrivilegeStatus {
        val appInfo = context.applicationInfo
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val installPath = appInfo.sourceDir.orEmpty()
        val isPrivileged = checkPrivilegedFlag(appInfo) || installPath.contains("/priv-app/")

        return PrivilegeStatus(
            isSystemApp = isSystem,
            isPrivilegedApp = isPrivileged,
            canOverrideCompat = hasPermission(context, PERM_OVERRIDE_COMPAT),
            canOverrideCompatAll = hasPermission(context, PERM_OVERRIDE_COMPAT_ALL),
            canInteractAcrossUsers = hasPermission(context, PERM_INTERACT_ACROSS_USERS),
            canReadCompat = hasPermission(context, PERM_READ_COMPAT),
            canLogCompat = hasPermission(context, PERM_LOG_COMPAT),
            canForceStop = hasPermission(context, PERM_FORCE_STOP),
            canManageGameMode = hasPermission(context, PERM_MANAGE_GAME_MODE),
            androidRelease = Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString(),
            sdkInt = Build.VERSION.SDK_INT,
            socInfo = resolveSocInfo(),
            installPath = installPath
        )
    }

    private fun hasPermission(context: Context, permission: String): Boolean {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkPrivilegedFlag(appInfo: ApplicationInfo): Boolean {
        return runCatching {
            val field = ApplicationInfo::class.java.getDeclaredField("privateFlags")
            field.isAccessible = true
            val privateFlags = field.getInt(appInfo)
            (privateFlags and PRIVATE_FLAG_PRIVILEGED) != 0
        }.getOrDefault(false)
    }

    private fun resolveSocInfo(): String {
        val parts = linkedSetOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val socModel = Build.SOC_MODEL
            if (!socModel.isNullOrBlank() && socModel != Build.UNKNOWN) {
                val manufacturer = Build.SOC_MANUFACTURER
                if (!manufacturer.isNullOrBlank() && manufacturer != Build.UNKNOWN) {
                    parts.add("$manufacturer $socModel")
                } else {
                    parts.add(socModel)
                }
            }
        }
        val hardware = Build.HARDWARE
        if (!hardware.isNullOrBlank() && hardware != Build.UNKNOWN) {
            parts.add(hardware)
        }
        val board = Build.BOARD
        if (!board.isNullOrBlank() && board != Build.UNKNOWN && parts.isEmpty()) {
            parts.add(board)
        }
        return if (parts.isEmpty()) Build.MODEL ?: "Unknown" else parts.joinToString(" • ")
    }
}
