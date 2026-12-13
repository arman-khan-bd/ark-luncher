package com.ak.launcher.core.system

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import com.ak.launcher.feature.notifications.overlay.GlobalShadeOverlayHost
import java.lang.ref.WeakReference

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
        if (shadeOverlayHost == null) {
            shadeOverlayHost = GlobalShadeOverlayHost(this).also { it.start() }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        shadeOverlayHost?.destroy()
        shadeOverlayHost = null
        if (instanceRef.get() === this) {
            instanceRef.clear()
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<AkAccessibilityService> = WeakReference(null)

        fun isConnected(): Boolean = instanceRef.get() != null

        fun isGlobalOverlaySupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1

        fun isGlobalOverlayReady(): Boolean = isConnected() && isGlobalOverlaySupported()

        fun openGlobalPanel(): Boolean {
            return instanceRef.get()?.shadeOverlayHost?.openProgrammatically() == true
        }

        fun openSystemNotifications(): Boolean {
            val service = instanceRef.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        }

        fun openSystemQuickSettings(): Boolean {
            val service = instanceRef.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        }

        fun openPowerMenu(): Boolean {
            val service = instanceRef.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        }

        fun isLockScreenSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        fun lockScreen(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val service = instanceRef.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }

        fun isScreenshotSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        fun takeScreenshot(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val service = instanceRef.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        }
    }
}
