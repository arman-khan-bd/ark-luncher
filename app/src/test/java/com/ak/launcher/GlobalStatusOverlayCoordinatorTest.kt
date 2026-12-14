package com.ak.launcher

import com.ak.launcher.feature.notifications.overlay.GlobalStatusOverlayCoordinator
import org.junit.Assert.assertFalse
import org.junit.Test

class GlobalStatusOverlayCoordinatorTest {

    @Test
    fun visibilityFlowStartsFalseWhenNoOverlayServiceAttached() {
        GlobalStatusOverlayCoordinator.updateAccessibilityOverlayVisible(false)
        GlobalStatusOverlayCoordinator.updateAppOverlayVisible(false)
        GlobalStatusOverlayCoordinator.registerAppOverlayHost(null)
        assertFalse(GlobalStatusOverlayCoordinator.globalBarVisibleFlow.value)
    }

    @Test
    fun openBestGlobalPanelReturnsFalseSafelyWithoutAttachedServices() {
        GlobalStatusOverlayCoordinator.registerAppOverlayHost(null)
        assertFalse(GlobalStatusOverlayCoordinator.openBestGlobalPanel())
    }
}
