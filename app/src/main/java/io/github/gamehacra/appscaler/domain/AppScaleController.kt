package io.github.gamehacra.appscaler.domain

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import io.github.gamehacra.appscaler.compat.DownscaleChangeIds
import io.github.gamehacra.appscaler.compat.PrivilegedCompatBridge
import io.github.gamehacra.appscaler.data.ManagedApp
import io.github.gamehacra.appscaler.data.ScalePreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ApplyResult {
    data class Success(
        val packageName: String,
        val appLabel: String,
        val scalePercent: Int,
        val restarted: Boolean,
        val canLaunch: Boolean
    ) : ApplyResult

    data class Failure(val errorMessage: String) : ApplyResult
}

data class ReapplySummary(
    val total: Int,
    val succeeded: Int
)

data class ResetSummary(
    val total: Int,
    val succeeded: Int
)

class AppScaleController(
    private val context: Context,
    private val store: ScalePreferencesStore,
    private val bridge: PrivilegedCompatBridge
) {
    suspend fun applyScaleAndRestart(app: ManagedApp, scalePercent: Int): ApplyResult =
        withContext(Dispatchers.IO) {
            val snapped = DownscaleChangeIds.snapToSupportedPercent(scalePercent)
            val applyResult = bridge.applyDownscale(app.packageName, snapped, app.isGame)
            if (applyResult.isFailure) {
                val msg = applyResult.exceptionOrNull()?.let {
                    it.cause?.message ?: it.message ?: it.javaClass.simpleName
                } ?: "Unknown error"
                return@withContext ApplyResult.Failure(msg)
            }

            store.setScalePercent(app.packageName, snapped)
            val stopResult = bridge.forceStopPackage(app.packageName)

            ApplyResult.Success(
                packageName = app.packageName,
                appLabel = app.label,
                scalePercent = snapped,
                restarted = stopResult.isSuccess,
                canLaunch = app.isLaunchable
            )
        }

    suspend fun reapplyAllSaved(): ReapplySummary = withContext(Dispatchers.IO) {
        val saved = store.getAllModified()
        if (saved.isEmpty()) return@withContext ReapplySummary(total = 0, succeeded = 0)

        val pm = context.packageManager
        var total = 0
        var succeeded = 0
        val stalePackages = mutableListOf<String>()

        for ((pkg, percent) in saved) {
            val appInfo = runCatching {
                pm.getApplicationInfo(pkg, PackageManager.MATCH_ALL)
            }.getOrNull()

            if (appInfo == null) {
                stalePackages.add(pkg)
                continue
            }

            total++
            @Suppress("DEPRECATION")
            val isGame = (appInfo.category == ApplicationInfo.CATEGORY_GAME) ||
                ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0)

            val res = bridge.applyDownscale(pkg, percent, isGame)
            if (res.isSuccess) {
                succeeded++
            }
        }

        stalePackages.forEach { store.setScalePercent(it, 100) }
        ReapplySummary(total = total, succeeded = succeeded)
    }

    suspend fun resetAll(): ResetSummary = withContext(Dispatchers.IO) {
        val saved = store.getAllModified()
        if (saved.isEmpty()) return@withContext ResetSummary(total = 0, succeeded = 0)

        var succeeded = 0
        for (pkg in saved.keys) {
            val res = bridge.applyDownscale(pkg, 100, isGame = false)
            if (res.isSuccess) {
                succeeded++
            }
            bridge.forceStopPackage(pkg)
        }
        store.clearAll()
        ResetSummary(total = saved.size, succeeded = succeeded)
    }
}
