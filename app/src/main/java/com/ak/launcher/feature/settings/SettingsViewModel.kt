package com.ak.launcher.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.database.dao.CommandMacroDao
import com.ak.launcher.core.database.dao.CustomCommandDao
import com.ak.launcher.core.database.dao.LearnedWordDao
import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.model.AnimationSpeed
import com.ak.launcher.core.model.FontPreset
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.SecondLanguage
import com.ak.launcher.core.model.WallpaperStyle
import com.ak.launcher.core.system.AppLayoutRepository
import com.ak.launcher.core.system.DeviceActionController
import com.ak.launcher.core.system.SimTelemetryRepository
import com.ak.launcher.feature.appmenu.IconPackInfo
import com.ak.launcher.feature.appmenu.IconPackRepository
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.contacts.ContactsRepository
import com.ak.launcher.feature.home.MacroParser
import com.ak.launcher.feature.notifications.NotificationRepository
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import com.ak.launcher.feature.notifications.SystemPanelController
import com.ak.launcher.feature.notifications.overlay.GlobalStatusOverlayCoordinator
import com.ak.launcher.feature.widgets.data.AppUsageRepository
import com.ak.launcher.feature.widgets.data.CalendarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionStatusSummary(
    val isDefaultHome: Boolean = false,
    val notificationListener: Boolean = false,
    val accessibilityPower: Boolean = false,
    val contactsRead: Boolean = false,
    val contactsWrite: Boolean = false,
    val location: Boolean = false,
    val calendar: Boolean = false,
    val writeSystemSettings: Boolean = false,
    val dndPolicy: Boolean = false,
    val usageStats: Boolean = false,
    val phoneState: Boolean = false,
    val drawOverApps: Boolean = false,
)

data class SettingsUiState(
    val searchQuery: String = "",
    val preferences: LauncherPreferences = LauncherPreferences(),
    val customCommands: List<CustomCommandEntity> = emptyList(),
    val commandMacros: List<CommandMacroEntity> = emptyList(),
    val installedIconPacks: List<IconPackInfo> = emptyList(),
    val installedApps: List<InstalledApp> = emptyList(),
    val permissions: PermissionStatusSummary = PermissionStatusSummary(),
    val statusMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val customCommandDao: CustomCommandDao,
    private val commandMacroDao: CommandMacroDao,
    private val learnedWordDao: LearnedWordDao,
    private val actionController: DeviceActionController,
    private val notificationRepository: NotificationRepository,
    private val systemPanelController: SystemPanelController,
    private val contactsRepository: ContactsRepository,
    private val calendarRepository: CalendarRepository,
    private val appUsageRepository: AppUsageRepository,
    private val iconPackRepository: IconPackRepository,
    private val appLayoutRepository: AppLayoutRepository,
    private val backupRestoreManager: BackupRestoreManager,
    private val simTelemetryRepository: SimTelemetryRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val permissionsSummary = MutableStateFlow(readPermissionsSnapshot())
    private val installedIconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    private val statusMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            installedIconPacks.value = iconPackRepository.getInstalledIconPacks()
        }
    }

    private val catalogsFlow = combine(
        customCommandDao.observeAll(),
        commandMacroDao.observeAll(),
        installedIconPacks,
        appLayoutRepository.installedApps,
    ) { customs, macros, packs, apps ->
        CatalogBundle(customs, macros, packs, apps)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        searchQuery,
        preferencesManager.preferencesFlow,
        catalogsFlow,
        permissionsSummary,
        statusMessage,
    ) { query, prefs, catalogs, perms, msg ->
        SettingsUiState(
            searchQuery = query,
            preferences = prefs,
            customCommands = catalogs.customs,
            commandMacros = catalogs.macros,
            installedIconPacks = catalogs.packs,
            installedApps = catalogs.apps,
            permissions = perms,
            statusMessage = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    private data class CatalogBundle(
        val customs: List<CustomCommandEntity>,
        val macros: List<CommandMacroEntity>,
        val packs: List<IconPackInfo>,
        val apps: List<InstalledApp>,
    )

    fun refreshPermissions() {
        notificationRepository.refreshAccessStatus()
        permissionsSummary.value = readPermissionsSnapshot()
        viewModelScope.launch {
            installedIconPacks.value = iconPackRepository.getInstalledIconPacks()
        }
    }

    private fun readPermissionsSnapshot(): PermissionStatusSummary {
        val sys = systemPanelController.readSnapshot()
        return PermissionStatusSummary(
            isDefaultHome = actionController.isDefaultHomeLauncher(),
            notificationListener = notificationRepository.listenerAccessEnabled.value,
            accessibilityPower = actionController.isPowerAccessibilityEnabled(),
            contactsRead = contactsRepository.hasReadPermission(),
            contactsWrite = contactsRepository.hasWritePermission(),
            location = actionController.hasLocationPermission(),
            calendar = calendarRepository.hasPermission(),
            writeSystemSettings = sys.canWriteSystemSettings,
            dndPolicy = sys.dndAccessGranted,
            usageStats = appUsageRepository.hasUsageAccess(),
            phoneState = simTelemetryRepository.hasPhoneStatePermission(),
            drawOverApps = GlobalStatusOverlayCoordinator.canDrawOverlays(context),
        )
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun setThemeMode(mode: LauncherThemeMode) = launch { preferencesManager.setThemeMode(mode) }
    fun setAccentPreset(preset: AccentPreset) = launch { preferencesManager.setAccentPreset(preset) }
    fun setWallpaperStyle(style: WallpaperStyle) = launch { preferencesManager.setWallpaperStyle(style) }
    fun setGlowEnabled(enabled: Boolean) = launch { preferencesManager.setGlowEnabled(enabled) }
    fun setFontPreset(preset: FontPreset) = launch { preferencesManager.setFontPreset(preset) }
    fun setTextScale(scale: Float) = launch { preferencesManager.setTextScale(scale) }
    fun setAnimationSpeed(speed: AnimationSpeed) = launch { preferencesManager.setAnimationSpeed(speed) }
    fun setGaugeStyle(style: GaugeStyle) = launch { preferencesManager.setGaugeStyle(style) }
    fun setShowSeconds(enabled: Boolean) = launch { preferencesManager.setShowSeconds(enabled) }
    fun setShowBootAnimation(enabled: Boolean) = launch { preferencesManager.setShowBootAnimation(enabled) }
    fun setCustomKeyboardEnabled(enabled: Boolean) = launch { preferencesManager.setCustomKeyboardEnabled(enabled) }
    fun setKeyboardCircleKeys(circle: Boolean) = launch { preferencesManager.setKeyboardCircleKeys(circle) }
    fun setKeyboardHeightDp(heightDp: Int) = launch { preferencesManager.setKeyboardHeightDp(heightDp) }
    fun setKeyboardVibration(enabled: Boolean) = launch { preferencesManager.setKeyboardVibrationEnabled(enabled) }
    fun setSecondLanguage(language: SecondLanguage) = launch { preferencesManager.setKeyboardSecondLanguage(language) }
    fun setGridColumns(columns: Int) = launch { preferencesManager.setGridColumns(columns) }
    fun setIconCyanTinted(cyan: Boolean) = launch { preferencesManager.setAppMenuCyanTintedIcons(cyan) }
    fun setAppMenuTileView(tile: Boolean) = launch { preferencesManager.setAppMenuTileView(tile) }
    fun setSelectedIconPack(pkg: String?) = launch { preferencesManager.setSelectedIconPack(pkg) }
    fun setSwipeDownAction(action: GestureAction) = launch { preferencesManager.setSwipeDownAction(action) }
    fun setSwipeUpAction(action: GestureAction) = launch { preferencesManager.setSwipeUpAction(action) }
    fun setSwipeLeftAction(action: GestureAction) = launch { preferencesManager.setSwipeLeftAction(action) }
    fun setSwipeRightAction(action: GestureAction) = launch { preferencesManager.setSwipeRightAction(action) }
    fun setDoubleTapAction(action: GestureAction) = launch { preferencesManager.setDoubleTapAction(action) }
    fun setFocusMode(enabled: Boolean) = launch { preferencesManager.setFocusMode(enabled) }
    fun toggleFocusBlockedPackage(pkg: String) = launch { preferencesManager.toggleFocusBlockedPackage(pkg) }
    fun setNotificationPanelEnabled(enabled: Boolean) = launch { preferencesManager.setNotificationPanelEnabled(enabled) }
    fun setNotificationPanelShowSliders(show: Boolean) = launch { preferencesManager.setNotificationPanelShowSliders(show) }
    fun setGlobalShadeOverlayEnabled(enabled: Boolean) = launch { preferencesManager.setGlobalShadeOverlayEnabled(enabled) }
    fun setShadeTriggerHeightDp(dp: Int) = launch { preferencesManager.setShadeTriggerHeightDp(dp) }
    fun setShadeTransparencyPercent(percent: Int) = launch { preferencesManager.setShadeTransparencyPercent(percent) }
    fun setShadeAccentPreset(preset: AccentPreset?) = launch { preferencesManager.setShadeAccentPreset(preset) }
    fun setShadeQsColumns(columns: Int) = launch { preferencesManager.setShadeQsColumns(columns) }
    fun setShadeVibrationEnabled(enabled: Boolean) = launch { preferencesManager.setShadeVibrationEnabled(enabled) }
    fun setShadeAllowOnLockScreen(allow: Boolean) = launch { preferencesManager.setShadeAllowOnLockScreen(allow) }
    fun setShadeCompactInFullscreen(compact: Boolean) = launch { preferencesManager.setShadeCompactInFullscreen(compact) }
    fun setStatusBarEnabled(enabled: Boolean) = launch { preferencesManager.setStatusBarEnabled(enabled) }
    fun setHideSystemStatusBar(hide: Boolean) = launch { preferencesManager.setHideSystemStatusBar(hide) }
    fun setStatusBarShowNotifIcons(show: Boolean) = launch { preferencesManager.setStatusBarShowNotifIcons(show) }
    fun setPanelActionBarPosition(pos: PanelActionBarPosition) = launch { preferencesManager.setPanelActionBarPosition(pos) }

    fun addCustomCommand(trigger: String, targetCommand: String) {
        val cleanTrigger = trigger.trim().lowercase(Locale.US)
        val cleanTarget = targetCommand.trim()
        if (cleanTrigger.isEmpty() || cleanTarget.isEmpty()) return
        launch {
            customCommandDao.upsert(
                CustomCommandEntity(
                    trigger = cleanTrigger,
                    actionCommand = cleanTarget,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
            statusMessage.value = "Saved command '$cleanTrigger' -> '$cleanTarget'"
        }
    }

    fun deleteCustomCommand(trigger: String) = launch { customCommandDao.delete(trigger) }

    fun addCommandMacro(name: String, rawSteps: String) {
        val cleanName = name.trim().lowercase(Locale.US)
        val steps = MacroParser.filterNonRecursiveSteps(cleanName, MacroParser.parseSteps(rawSteps))
        if (cleanName.isEmpty() || steps.isEmpty()) return
        launch {
            commandMacroDao.upsert(
                CommandMacroEntity(
                    name = cleanName,
                    stepsSerialized = MacroParser.formatSteps(steps),
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
            statusMessage.value = "Saved macro '$cleanName' (${steps.size} steps)"
        }
    }

    fun deleteCommandMacro(name: String) = launch { commandMacroDao.delete(name) }

    fun createHomeRoleIntent() = actionController.createRequestHomeRoleIntent()
    fun openNotificationListenerSettings() = notificationRepository.openNotificationListenerSettings()
    fun openAccessibilitySettings() = actionController.openAccessibilitySettings()
    fun openOverlayPermissionSettings() = GlobalStatusOverlayCoordinator.openOverlayPermissionSettings(context)
    fun openWriteSettings() = systemPanelController.openWriteSettingsPermission()
    fun openDndSettings() = systemPanelController.openDndPolicySettings()
    fun openUsageAccessSettings() = appUsageRepository.openUsageAccessSettings()

    fun exportTheme(uri: Uri) = launch {
        backupRestoreManager.exportThemeToUri(uri)
            .onSuccess { statusMessage.value = it }
            .onFailure { statusMessage.value = "Theme export failed: ${it.message}" }
    }

    fun importTheme(uri: Uri) = launch {
        backupRestoreManager.importThemeFromUri(uri)
            .onSuccess { statusMessage.value = it }
            .onFailure { statusMessage.value = "Theme import failed: ${it.message}" }
    }

    fun exportBackup(uri: Uri) = launch {
        backupRestoreManager.exportToUri(uri)
            .onSuccess { statusMessage.value = it }
            .onFailure { statusMessage.value = "Export failed: ${it.message}" }
    }

    fun importBackup(uri: Uri) = launch {
        backupRestoreManager.importFromUri(uri)
            .onSuccess { statusMessage.value = it }
            .onFailure { statusMessage.value = "Restore failed: ${it.message}" }
    }

    fun resetAllPreferences() = launch {
        preferencesManager.resetAllLocalPreferences()
        learnedWordDao.clearAll()
        customCommandDao.clearAll()
        commandMacroDao.clearAll()
        statusMessage.value = "All local preferences, commands & macros reset"
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
