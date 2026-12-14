package com.ak.launcher.feature.home

import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.contacts.ContactEntry
import com.ak.launcher.feature.keyboard.KeyboardMode
import com.ak.launcher.feature.keyboard.KeyboardUiState
import com.ak.launcher.feature.notifications.AppNotificationGroup
import com.ak.launcher.feature.notifications.NotificationFilterTab
import com.ak.launcher.feature.notifications.NotificationShadeSummary
import com.ak.launcher.feature.notifications.SnoozedNotificationModel
import com.ak.launcher.feature.notifications.SystemControlsSnapshot
import com.ak.launcher.feature.search.UniversalSearchResult
import com.ak.launcher.feature.widgets.data.MediaControlState

sealed interface CommandQuickPicker {
    data class AppPicker(val apps: List<InstalledApp>) : CommandQuickPicker
    data class ContactPicker(val contacts: List<ContactEntry>) : CommandQuickPicker
}

enum class ConsoleInputTarget {
    CONSOLE_COMMAND,
    SEARCH_FILTER,
}

data class ConsoleLogLine(
    val id: Long,
    val text: String,
    val isCommand: Boolean = false,
    val isError: Boolean = false,
)

data class HomeUiState(
    val themeMode: LauncherThemeMode = LauncherThemeMode.CONSOLE,
    val gridColumns: Int = 3,
    val swipeDownAction: GestureAction = GestureAction.SYSTEM_LOG,
    val swipeUpAction: GestureAction = GestureAction.APP_MENU,
    val swipeLeftAction: GestureAction = GestureAction.WIDGETS,
    val swipeRightAction: GestureAction = GestureAction.UNIVERSAL_SEARCH,
    val doubleTapAction: GestureAction = GestureAction.LOCK_SCREEN,
    val showBootOverlay: Boolean = false,
    val showUniversalSearch: Boolean = false,
    val universalSearchQuery: String = "",
    val universalSearchResults: List<UniversalSearchResult> = emptyList(),
    val focusModeEnabled: Boolean = false,
    val focusStartedAtMs: Long = 0L,
    val focusBlockedPromptTile: HomeTileEntity? = null,
    val quickPicker: CommandQuickPicker? = null,
    val notificationPanelEnabled: Boolean = true,
    val notificationPanelShowSliders: Boolean = true,
    val shadeTransparencyPercent: Int = 6,
    val shadeAccentPreset: com.ak.launcher.core.model.AccentPreset? = null,
    val shadeQsColumns: Int = 4,
    val shadeVibrationEnabled: Boolean = true,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val isDefaultHome: Boolean = false,
    val torchEnabled: Boolean = false,
    val appLockArmed: Boolean = false,
    val showAccessibilityPrompt: Boolean = false,
    val accessibilityPromptMessage: String = "POWER DIALOG REQUIRES OPTIONAL ACCESSIBILITY",
    val showSystemLogPanel: Boolean = false,
    val globalShadeConnected: Boolean = false,
    val showGlobalBarPermissionHint: Boolean = false,
    val notificationAccessEnabled: Boolean = false,
    val notificationGroups: List<AppNotificationGroup> = emptyList(),
    val silentNotificationGroups: List<AppNotificationGroup> = emptyList(),
    val snoozedNotificationEntries: List<SnoozedNotificationModel> = emptyList(),
    val notificationHistoryEntries: List<NotificationHistoryEntity> = emptyList(),
    val notificationAppRules: List<AppNotificationRuleEntity> = emptyList(),
    val notificationFilterTab: NotificationFilterTab = NotificationFilterTab.ALL,
    val mutedNotificationPackages: Set<String> = emptySet(),
    val notificationSummary: NotificationShadeSummary = NotificationShadeSummary(0, 0, 0, 0),
    val systemControls: SystemControlsSnapshot = SystemControlsSnapshot(),
    val activeQsTiles: List<com.ak.launcher.feature.notifications.QsTileId> =
        com.ak.launcher.feature.notifications.QsTileSpecRegistry.DEFAULT_ACTIVE_TILES,
    val activePanelActions: List<com.ak.launcher.feature.notifications.PanelActionId> =
        com.ak.launcher.feature.notifications.PanelActionSpecRegistry.DEFAULT_ACTIVE_ACTIONS,
    val panelActionBarPosition: com.ak.launcher.feature.notifications.PanelActionBarPosition =
        com.ak.launcher.feature.notifications.PanelActionBarPosition.TOP,
    val shadeQuickNoteText: String = "",
    val panelMediaState: MediaControlState = MediaControlState(),
    val pages: List<List<HomeTileEntity>> = listOf(emptyList(), emptyList()),
    val currentPage: Int = 0,
    val dockTiles: List<HomeTileEntity> = emptyList(),
    val folders: List<HomeFolderEntity> = emptyList(),
    val allTiles: List<HomeTileEntity> = emptyList(),
    val openFolderId: String? = null,
    val longPressedTile: HomeTileEntity? = null,
    val pinnedApps: List<PinnedAppEntity> = emptyList(),
    val customKeyboardEnabled: Boolean = true,
    val keyboardVisible: Boolean = true,
    val activeInputTarget: ConsoleInputTarget = ConsoleInputTarget.CONSOLE_COMMAND,
    val searchQuery: String = "",
    val consoleInput: String = "",
    val consoleLog: List<ConsoleLogLine> = emptyList(),
    val keyboardState: KeyboardUiState = KeyboardUiState(mode = KeyboardMode.HOME_CONSOLE),
)
