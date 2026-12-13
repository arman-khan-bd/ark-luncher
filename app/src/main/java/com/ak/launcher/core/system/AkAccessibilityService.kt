package com.ak.launcher.core.system

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Minimal optional accessibility service used solely to open Android's system power dialog
 * when the user runs the "power" command. No screen content or events are read or stored.
 */
class AkAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instanceRef.get() === this) {
            instanceRef.clear()
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<AkAccessibilityService> = WeakReference(null)

        fun isConnected(): Boolean = instanceRef.get() != null

        fun openPowerMenu(): Boolean {
            val service = instanceRef.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        }

        fun lockScreen(): Boolean {
            val service = instanceRef.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
    }
}
