package com.ak.launcher.feature.home

import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.feature.keyboard.KeyboardMode
import com.ak.launcher.feature.keyboard.KeyboardUiState
import com.ak.launcher.feature.notifications.AppNotificationGroup
import com.ak.launcher.feature.notifications.SystemControlsSnapshot
import com.ak.launcher.feature.search.UniversalSearchResult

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
    val notificationPanelEnabled: Boolean = true,
    val notificationPanelShowSliders: Boolean = true,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val isDefaultHome: Boolean = false,
    val torchEnabled: Boolean = false,
    val appLockArmed: Boolean = false,
    val showAccessibilityPrompt: Boolean = false,
    val accessibilityPromptMessage: String = "POWER DIALOG REQUIRES OPTIONAL ACCESSIBILITY",
    val showSystemLogPanel: Boolean = false,
    val notificationAccessEnabled: Boolean = false,
    val notificationGroups: List<AppNotificationGroup> = emptyList(),
    val systemControls: SystemControlsSnapshot = SystemControlsSnapshot(),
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
