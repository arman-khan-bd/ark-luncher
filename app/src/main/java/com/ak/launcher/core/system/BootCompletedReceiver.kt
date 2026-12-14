package com.ak.launcher.core.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.feature.notifications.overlay.GlobalStatusOverlayCoordinator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BootReceiverEntryPoint {
    fun appLayoutRepository(): AppLayoutRepository
    fun preferencesManager(): PreferencesManager
}

/**
 * Reconciles Room's home layout with installed packages after device restart or app update.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val entryPoint = EntryPointAccessors.fromApplication(
                        context.applicationContext,
                        BootReceiverEntryPoint::class.java,
                    )
                    entryPoint.appLayoutRepository().reconcileWithInstalledApps()
                    val prefs = entryPoint.preferencesManager().preferencesFlow.first()
                    val wantOverlay = prefs.statusBarEnabled ||
                        (prefs.globalShadeOverlayEnabled && prefs.notificationPanelEnabled)
                    GlobalStatusOverlayCoordinator.syncOverlayHosts(context.applicationContext, wantOverlay)
                } catch (_: Throwable) {
                    // Never crash broadcast receiver on locked/booting storage
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
