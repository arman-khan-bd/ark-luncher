package com.ak.launcher.feature.notifications.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import com.ak.launcher.core.system.AkAccessibilityService
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates the global HUD status-bar & pull-down shade across BOTH:
 * 1) [AkAccessibilityService] (`TYPE_ACCESSIBILITY_OVERLAY` — highest system layer, over all bars), and
 * 2) [AkStatusOverlayService] (`TYPE_APPLICATION_OVERLAY` / `TYPE_PHONE` fallback via
 *    `SYSTEM_ALERT_WINDOW`) when Accessibility overlay is not connected yet.
 */
object GlobalStatusOverlayCoordinator {

    @Volatile
    private var accessibilityBarActive = false

    @Volatile
    private var appOverlayBarActive = false

    @Volatile
    private var appOverlayHostRef: WeakReference<GlobalShadeOverlayHost> = WeakReference(null)

    private val _globalBarVisibleFlow = MutableStateFlow(false)
    val globalBarVisibleFlow: StateFlow<Boolean> = _globalBarVisibleFlow.asStateFlow()

    fun updateAccessibilityOverlayVisible(visible: Boolean) {
        accessibilityBarActive = visible
        recomputeVisibility()
    }

    fun updateAppOverlayVisible(visible: Boolean) {
        appOverlayBarActive = visible
        recomputeVisibility()
    }

    private fun recomputeVisibility() {
        _globalBarVisibleFlow.value =
            (accessibilityBarActive && AkAccessibilityService.isConnected()) ||
            (appOverlayBarActive && appOverlayHostRef.get() != null)
    }

    fun registerAppOverlayHost(host: GlobalShadeOverlayHost?) {
        appOverlayHostRef = WeakReference(host)
        if (host == null) appOverlayBarActive = false
        recomputeVisibility()
    }

    fun openBestGlobalPanel(): Boolean {
        if (AkAccessibilityService.openGlobalPanel()) return true
        return appOverlayHostRef.get()?.openProgrammatically() == true
    }

    fun canDrawOverlays(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23OverlayPermission.canDraw(context)
        } else {
            true
        }
    }

    fun isAnyOverlayModeGranted(context: Context): Boolean {
        return AkAccessibilityService.isGlobalOverlayReady() || canDrawOverlays(context)
    }

    fun openOverlayPermissionSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Api23OverlayPermission.manageOverlayIntent(context).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return true
            }
        }
        val appDetails = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(appDetails)
            true
        }.getOrDefault(false)
    }

    fun syncOverlayHosts(context: Context, wantGlobalOverlay: Boolean) {
        if (AkAccessibilityService.isConnected()) {
            AkAccessibilityService.ensureOverlayTriggerAttached()
            AkStatusOverlayService.stopIfRunning(context)
            return
        }
        if (wantGlobalOverlay && canDrawOverlays(context)) {
            AkStatusOverlayService.startIfPermitted(context)
        } else {
            AkStatusOverlayService.stopIfRunning(context)
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private object Api23OverlayPermission {
        fun canDraw(context: Context): Boolean = runCatching {
            Settings.canDrawOverlays(context)
        }.getOrDefault(false)

        fun manageOverlayIntent(context: Context): Intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
    }
}
