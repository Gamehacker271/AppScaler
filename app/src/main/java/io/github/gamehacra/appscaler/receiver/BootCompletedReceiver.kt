package io.github.gamehacra.appscaler.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.gamehacra.appscaler.compat.PrivilegedCompatBridge
import io.github.gamehacra.appscaler.data.ScalePreferencesStore
import io.github.gamehacra.appscaler.domain.AppScaleController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Re-applies all saved per-app PlatformCompat overrides upon boot / direct boot
 * and after AppScaler updates, ensuring resolutions persist across reboots.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val store = ScalePreferencesStore(appContext)
                val bridge = PrivilegedCompatBridge(appContext)
                val controller = AppScaleController(appContext, store, bridge)
                val summary = controller.reapplyAllSaved()
                Log.i(
                    TAG,
                    "Boot/package restore ($action): applied ${summary.succeeded}/${summary.total} scales"
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to re-apply scales on $action", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "AppScalerBoot"
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
