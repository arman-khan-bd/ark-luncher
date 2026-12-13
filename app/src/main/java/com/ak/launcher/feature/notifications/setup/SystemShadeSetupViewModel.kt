package com.ak.launcher.feature.notifications.setup

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.system.AkAccessibilityService
import com.ak.launcher.core.system.DeviceActionController
import com.ak.launcher.feature.notifications.NotificationRepository
import com.ak.launcher.feature.notifications.SystemPanelController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShadePermissionState(
    val overlaySupported: Boolean = AkAccessibilityService.isGlobalOverlaySupported(),
    val accessibilityConnected: Boolean = false,
    val notificationAccessGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val dndPolicyGranted: Boolean = false,
    val needsRestrictedSettingsStep: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
)

data class SystemShadeSetupUiState(
    val preferences: LauncherPreferences = LauncherPreferences(),
    val permissions: ShadePermissionState = ShadePermissionState(),
)

@HiltViewModel
class SystemShadeSetupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val actionController: DeviceActionController,
    private val notificationRepository: NotificationRepository,
    private val systemPanelController: SystemPanelController,
) : ViewModel() {

    private val permissionState = MutableStateFlow(readPermissions())

    val uiState: StateFlow<SystemShadeSetupUiState> = combine(
        preferencesManager.preferencesFlow,
        permissionState,
    ) { prefs, perms ->
        SystemShadeSetupUiState(preferences = prefs, permissions = perms)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SystemShadeSetupUiState(permissions = readPermissions()),
    )

    fun refreshPermissions() {
        notificationRepository.refreshAccessStatus()
        permissionState.value = readPermissions()
    }

    private fun readPermissions(): ShadePermissionState {
        val sys = systemPanelController.readSnapshot()
        return ShadePermissionState(
            overlaySupported = AkAccessibilityService.isGlobalOverlaySupported(),
            accessibilityConnected = AkAccessibilityService.isConnected(),
            notificationAccessGranted = notificationRepository.listenerAccessEnabled.value,
            writeSettingsGranted = sys.canWriteSystemSettings,
            dndPolicyGranted = sys.dndAccessGranted,
            needsRestrictedSettingsStep = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
    }

    fun setGlobalShadeOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setGlobalShadeOverlayEnabled(enabled) }
    }

    fun setTriggerHeightDp(dp: Int) {
        viewModelScope.launch { preferencesManager.setShadeTriggerHeightDp(dp) }
    }

    fun previewGlobalPanel(): Boolean {
        return AkAccessibilityService.openGlobalPanel()
    }

    fun openAppInfoForRestrictedSettings() {
        actionController.openAppInfo(context.packageName)
    }

    fun openAccessibilitySettings() {
        actionController.openAccessibilitySettings()
    }

    fun openNotificationListenerSettings() {
        notificationRepository.openNotificationListenerSettings()
    }

    fun openWriteSettingsPermission() {
        systemPanelController.openWriteSettingsPermission()
    }

    fun openDndPolicySettings() {
        systemPanelController.openDndPolicySettings()
    }
}
