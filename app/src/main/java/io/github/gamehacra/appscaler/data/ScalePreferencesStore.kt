package io.github.gamehacra.appscaler.data

import android.content.Context
import android.content.SharedPreferences
import io.github.gamehacra.appscaler.compat.DownscaleChangeIds

/**
 * Persists per-package downscale percentages in Device Protected Storage so
 * BootCompletedReceiver can re-apply them during Direct Boot (before user unlock).
 *
 * AOSP PlatformCompat package overrides live in memory inside system_server and are
 * cleared on reboot, making this store essential for reboot persistence.
 */
class ScalePreferencesStore(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val storageContext = context.createDeviceProtectedStorageContext()
        storageContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getScalePercent(packageName: String): Int {
        val stored = prefs.getInt(packageName, 100)
        return DownscaleChangeIds.snapToSupportedPercent(stored)
    }

    fun setScalePercent(packageName: String, scalePercent: Int) {
        val normalized = DownscaleChangeIds.snapToSupportedPercent(scalePercent)
        prefs.edit().apply {
            if (normalized >= 100) {
                remove(packageName)
            } else {
                putInt(packageName, normalized)
            }
        }.apply()
    }

    fun getAllModified(): Map<String, Int> {
        val result = linkedMapOf<String, Int>()
        for ((key, value) in prefs.all) {
            val percent = (value as? Int) ?: continue
            val snapped = DownscaleChangeIds.snapToSupportedPercent(percent)
            if (snapped in 30..90) {
                result[key] = snapped
            }
        }
        return result
    }

    fun pruneUninstalled(installedPackages: Set<String>) {
        val staleKeys = prefs.all.keys.filterNot { it in installedPackages }
        if (staleKeys.isEmpty()) return
        prefs.edit().apply {
            staleKeys.forEach { remove(it) }
        }.apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "appscaler_scales"
    }
}
