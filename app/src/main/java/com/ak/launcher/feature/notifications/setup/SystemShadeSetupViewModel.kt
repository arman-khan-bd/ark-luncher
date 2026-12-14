package com.ak.launcher.feature.notifications.setup

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.system.AkAccessibilityService
import com.ak.launcher.core.system.DeviceActionController
import com.ak.launcher.core.system.SimTelemetryRepository
import com.ak.launcher.feature.notifications.NotificationRepository
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import com.ak.launcher.feature.notifications.ShizukuBridge
import com.ak.launcher.feature.notifications.ShizukuStatus
import com.ak.launcher.feature.notifications.SystemPanelController
import com.ak.launcher.feature.notifications.overlay.GlobalStatusOverlayCoordinator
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
    val drawOverAppsGranted: Boolean = false,
    val notificationAccessGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val dndPolicyGranted: Boolean = false,
    val phoneStateGranted: Boolean = false,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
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
    private val shizukuBridge: ShizukuBridge,
    private val simTelemetryRepository: SimTelemetryRepository,
) : ViewModel() {

    private val permissionState = MutableStateFlow(readPermissions())

    val uiState: StateFlow<SystemShadeSetupUiState> = combine(
        preferencesManager.preferencesFlow,
        permissionState,
        shizukuBridge.status,
    ) { prefs, perms, shz ->
        SystemShadeSetupUiState(
            preferences = prefs,
            permissions = perms.copy(shizukuStatus = shz),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SystemShadeSetupUiState(permissions = readPermissions()),
    )

    fun refreshPermissions() {
        notificationRepository.refreshAccessStatus()
        shizukuBridge.refreshStatus()
        permissionState.value = readPermissions()
        val p = uiState.value.preferences
        GlobalStatusOverlayCoordinator.syncOverlayHosts(
            context = context,
            wantGlobalOverlay = p.statusBarEnabled || (p.globalShadeOverlayEnabled && p.notificationPanelEnabled),
        )
    }

    private fun readPermissions(): ShadePermissionState {
        val sys = systemPanelController.readSnapshot()
        return ShadePermissionState(
            overlaySupported = AkAccessibilityService.isGlobalOverlaySupported(),
            accessibilityConnected = AkAccessibilityService.isConnected(),
            drawOverAppsGranted = GlobalStatusOverlayCoordinator.canDrawOverlays(context),
            notificationAccessGranted = notificationRepository.listenerAccessEnabled.value,
            writeSettingsGranted = sys.canWriteSystemSettings,
            dndPolicyGranted = sys.dndAccessGranted,
            phoneStateGranted = simTelemetryRepository.hasPhoneStatePermission(),
            shizukuStatus = shizukuBridge.refreshStatus(),
            needsRestrictedSettingsStep = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
    }

    fun setGlobalShadeOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setGlobalShadeOverlayEnabled(enabled) }
    }

    fun setTriggerHeightDp(dp: Int) {
        viewModelScope.launch { preferencesManager.setShadeTriggerHeightDp(dp) }
    }

    fun setShadeTransparencyPercent(percent: Int) {
        viewModelScope.launch { preferencesManager.setShadeTransparencyPercent(percent) }
    }

    fun setShadeAccentPreset(preset: AccentPreset?) {
        viewModelScope.launch { preferencesManager.setShadeAccentPreset(preset) }
    }

    fun setShadeQsColumns(columns: Int) {
        viewModelScope.launch { preferencesManager.setShadeQsColumns(columns) }
    }

    fun setShadeVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setShadeVibrationEnabled(enabled) }
    }

    fun setShadeAllowOnLockScreen(allow: Boolean) {
        viewModelScope.launch { preferencesManager.setShadeAllowOnLockScreen(allow) }
    }

    fun setShadeCompactInFullscreen(compact: Boolean) {
        viewModelScope.launch { preferencesManager.setShadeCompactInFullscreen(compact) }
    }

    fun setStatusBarEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setStatusBarEnabled(enabled) }
    }

    fun setHideSystemStatusBar(hide: Boolean) {
        viewModelScope.launch { preferencesManager.setHideSystemStatusBar(hide) }
    }

    fun setStatusBarShowNotifIcons(show: Boolean) {
        viewModelScope.launch { preferencesManager.setStatusBarShowNotifIcons(show) }
    }

    fun setPanelActionBarPosition(pos: PanelActionBarPosition) {
        viewModelScope.launch { preferencesManager.setPanelActionBarPosition(pos) }
    }

    fun previewGlobalPanel(): Boolean {
        return GlobalStatusOverlayCoordinator.openBestGlobalPanel()
    }

    fun openOverlayPermissionSettings() {
        GlobalStatusOverlayCoordinator.openOverlayPermissionSettings(context)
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

    fun requestOrOpenShizuku() {
        systemPanelController.requestOrOpenShizuku()
        shizukuBridge.refreshStatus()
        permissionState.value = readPermissions()
    }
}
