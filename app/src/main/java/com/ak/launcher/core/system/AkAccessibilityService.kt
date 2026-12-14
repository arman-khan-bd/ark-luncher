package com.ak.launcher.core.system

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import com.ak.launcher.feature.notifications.overlay.GlobalShadeOverlayHost
import com.ak.launcher.feature.notifications.overlay.GlobalStatusOverlayCoordinator
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Minimal optional accessibility service used for:
 * 1) Placing a thin overlay trigger over the status bar via TYPE_ACCESSIBILITY_OVERLAY
 *    to pull down the custom System Log panel in any app, and
 * 2) Triggering optional global actions (System Notifications, Quick Settings, Power Dialog, Lock Screen).
 *
 * Strictly does NOT read screen content (canRetrieveWindowContent = false) and does NOT declare
 * itself as an accessibility tool.
 */
class AkAccessibilityService : AccessibilityService() {

    private var shadeOverlayHost: GlobalShadeOverlayHost? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        val existing = shadeOverlayHost
        if (existing == null) {
            shadeOverlayHost = GlobalShadeOverlayHost(this, useAccessibilityOverlay = true).also { it.start() }
        } else {
            existing.ensureTriggerAttached()
        }
        GlobalStatusOverlayCoordinator.syncOverlayHosts(this, wantGlobalOverlay = true)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        shadeOverlayHost?.onConfigurationChanged(newConfig)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        shadeOverlayHost?.destroy()
        shadeOverlayHost = null
        setGlobalStatusBarShowing(false)
        GlobalStatusOverlayCoordinator.updateAccessibilityOverlayVisible(false)
        if (instanceRef.get() === this) {
            instanceRef.clear()
        }
        GlobalStatusOverlayCoordinator.syncOverlayHosts(applicationContext, wantGlobalOverlay = true)
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<AkAccessibilityService> = WeakReference(null)

        @Volatile
        var isLauncherInForeground: Boolean = false
            private set

        private val _globalStatusBarShowing = MutableStateFlow(false)
        val globalStatusBarShowingFlow: StateFlow<Boolean> = _globalStatusBarShowing.asStateFlow()

        fun isConnected(): Boolean = instanceRef.get() != null

        fun isGlobalOverlaySupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1

        fun isGlobalOverlayReady(): Boolean = isConnected() && isGlobalOverlaySupported()

        fun isGlobalStatusBarShowing(): Boolean = _globalStatusBarShowing.value && isConnected()

        internal fun setGlobalStatusBarShowing(showing: Boolean) {
            _globalStatusBarShowing.value = showing
        }

        fun onLauncherForegroundChanged(inForeground: Boolean) {
            isLauncherInForeground = inForeground
            instanceRef.get()?.shadeOverlayHost?.onLauncherForegroundChanged(inForeground)
        }

        fun ensureOverlayTriggerAttached() {
            instanceRef.get()?.shadeOverlayHost?.ensureTriggerAttached()
        }

        fun openGlobalPanel(): Boolean {
            return instanceRef.get()?.shadeOverlayHost?.openProgrammatically() == true
        }

        fun openSystemNotifications(): Boolean {
            val service = instanceRef.get() ?: return false
            return runCatching { service.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) }.getOrDefault(false)
        }

        fun openSystemQuickSettings(): Boolean {
            val service = instanceRef.get() ?: return false
            return runCatching { service.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) }.getOrDefault(false)
        }

        fun openPowerMenu(): Boolean {
            val service = instanceRef.get() ?: return false
            return runCatching { service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG) }.getOrDefault(false)
        }

        fun isLockScreenSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        fun lockScreen(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val service = instanceRef.get() ?: return false
            return runCatching { service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }.getOrDefault(false)
        }

        fun isScreenshotSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        fun takeScreenshot(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val service = instanceRef.get() ?: return false
            return runCatching { service.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }.getOrDefault(false)
        }
    }
}
