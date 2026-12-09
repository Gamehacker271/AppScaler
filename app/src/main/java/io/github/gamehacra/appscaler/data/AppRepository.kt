package io.github.gamehacra.appscaler.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.view.WindowManager
import io.github.gamehacra.appscaler.compat.PrivilegedCompatBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class AppFilter {
    USER,
    SYSTEM,
    GAMES,
    ALL
}

data class ManagedApp(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val isGame: Boolean,
    val isLaunchable: Boolean,
    val scalePercent: Int,
    val liveScalePercent: Int?
)

class AppRepository(
    private val context: Context,
    private val store: ScalePreferencesStore,
    private val bridge: PrivilegedCompatBridge
) {
    private val pm: PackageManager = context.packageManager
    private val iconCache = LruCache<String, Drawable>(160)

    suspend fun loadApps(): List<ManagedApp> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val launchablePackages = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .mapNotNull { it.activityInfo?.packageName }
            .toHashSet()

        val installed = pm.getInstalledApplications(PackageManager.MATCH_ALL)
        val installedPkgNames = installed.map { it.packageName }.toHashSet()
        store.pruneUninstalled(installedPkgNames)

        val savedScales = store.getAllModified()
        val selfPkg = context.packageName

        installed
            .asSequence()
            .filter { it.packageName != selfPkg }
            .map { appInfo ->
                val pkg = appInfo.packageName
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                @Suppress("DEPRECATION")
                val isGame = (appInfo.category == ApplicationInfo.CATEGORY_GAME) ||
                    ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0)
                val isLaunchable = pkg in launchablePackages
                val saved = savedScales[pkg] ?: 100
                val live = bridge.readActiveScalePercent(pkg)
                val effective = if (saved != 100) saved else (live ?: 100)
                val label = runCatching {
                    pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
                }.getOrDefault(pkg)

                ManagedApp(
                    packageName = pkg,
                    label = label,
                    isSystem = isSystem,
                    isGame = isGame,
                    isLaunchable = isLaunchable,
                    scalePercent = effective,
                    liveScalePercent = live
                )
            }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
            .toList()
    }

    suspend fun loadAppIcon(packageName: String): Drawable? = withContext(Dispatchers.IO) {
        iconCache.get(packageName)?.let { return@withContext it }
        val loaded = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
        if (loaded != null) {
            iconCache.put(packageName, loaded)
        }
        loaded
    }

    fun getNativeResolution(): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        if (wm != null) {
            val bounds = wm.maximumWindowMetrics.bounds
            val w = bounds.width()
            val h = bounds.height()
            if (w > 0 && h > 0) return w to h
        }
        val metrics = context.resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }
}
