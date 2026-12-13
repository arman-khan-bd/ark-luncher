package com.ak.launcher.feature.home

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.database.dao.CommandMacroDao
import com.ak.launcher.core.database.dao.CustomCommandDao
import com.ak.launcher.core.database.dao.HomeWidgetDao
import com.ak.launcher.core.database.dao.PinnedAppDao
import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.HomeTileKind
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.system.AppLayoutRepository
import com.ak.launcher.core.system.CallResult
import com.ak.launcher.core.system.DeviceActionController
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.core.system.DeviceTelemetryRepository
import com.ak.launcher.core.system.LocateResult
import com.ak.launcher.feature.contacts.ContactEntry
import com.ak.launcher.feature.contacts.ContactsRepository
import com.ak.launcher.feature.home.shared.HomeDropTarget
import com.ak.launcher.feature.keyboard.AkHaptics
import com.ak.launcher.feature.keyboard.KeyboardClipboardStore
import com.ak.launcher.feature.keyboard.KeyboardKeyAction
import com.ak.launcher.feature.keyboard.KeyboardLayer
import com.ak.launcher.feature.keyboard.KeyboardMode
import com.ak.launcher.feature.keyboard.KeyboardUiState
import com.ak.launcher.feature.keyboard.ShiftState
import com.ak.launcher.feature.notifications.AppNotificationGroup
import com.ak.launcher.feature.notifications.NotificationEntryModel
import com.ak.launcher.feature.notifications.NotificationRepository
import com.ak.launcher.feature.notifications.SystemControlsSnapshot
import com.ak.launcher.feature.notifications.SystemPanelController
import com.ak.launcher.feature.search.UniversalSearchEngine
import com.ak.launcher.feature.search.UniversalSearchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeNavigationEvent {
    data object OpenAppMenu : HomeNavigationEvent
    data object OpenWidgets : HomeNavigationEvent
    data object OpenContacts : HomeNavigationEvent
    data object OpenSettings : HomeNavigationEvent
    data object OpenKeyboardSetup : HomeNavigationEvent
    data object RequestDefaultHomeRole : HomeNavigationEvent
    data object RequestLocationPermission : HomeNavigationEvent
    data object RequestContactsPermission : HomeNavigationEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    pinnedAppDao: PinnedAppDao,
    private val customCommandDao: CustomCommandDao,
    private val commandMacroDao: CommandMacroDao,
    homeWidgetDao: HomeWidgetDao,
    private val appLayoutRepository: AppLayoutRepository,
    telemetryRepository: DeviceTelemetryRepository,
    private val actionController: DeviceActionController,
    private val notificationRepository: NotificationRepository,
    private val systemPanelController: SystemPanelController,
    private val contactsRepository: ContactsRepository,
    private val universalSearchEngine: UniversalSearchEngine,
    private val clipboardStore: KeyboardClipboardStore,
    private val haptics: AkHaptics,
) : ViewModel() {

    private val _navigationEvents = Channel<HomeNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private val isDefaultHome = MutableStateFlow(actionController.isDefaultHomeLauncher())
    private val appLockArmed = MutableStateFlow(false)
    private val accessibilityPromptMessage = MutableStateFlow<String?>(null)
    private val showSystemLogPanel = MutableStateFlow(false)
    private val manualControlsOverride = MutableStateFlow<SystemControlsSnapshot?>(null)
    private val keyboardVisible = MutableStateFlow(true)
    private val activeInputTarget = MutableStateFlow(ConsoleInputTarget.CONSOLE_COMMAND)
    private val searchQuery = MutableStateFlow("")
    private val consoleInput = MutableStateFlow("")
    private val currentPage = MutableStateFlow(0)
    private val openFolderId = MutableStateFlow<String?>(null)
    private val longPressedTile = MutableStateFlow<HomeTileEntity?>(null)

    private val bootCompletedThisSession = MutableStateFlow(false)
    private val showUniversalSearch = MutableStateFlow(false)
    private val universalSearchQuery = MutableStateFlow("")
    private val contactsSearchCache = MutableStateFlow<List<ContactEntry>>(emptyList())
    private val focusBlockedPromptTile = MutableStateFlow<HomeTileEntity?>(null)

    private val customCommandsCache = MutableStateFlow<List<CustomCommandEntity>>(emptyList())
    private val macrosCache = MutableStateFlow<List<CommandMacroEntity>>(emptyList())

    private val commandHistory = mutableListOf<String>()
    private var historyCursor = -1
    private var lineIdCounter = 1L
    private var pendingCallTarget: String? = null

    private val consoleLog = MutableStateFlow(
        listOf(
            ConsoleLogLine(id = 0L, text = "[${actionController.formatTimestamp()}] AK CONSOLE READY // 'help'"),
        ),
    )

    private val keyboardMeta = MutableStateFlow(
        KeyboardUiState(mode = KeyboardMode.HOME_CONSOLE),
    )

    private val staticCommands = listOf(
        "apps",
        "widgets",
        "log",
        "search",
        "focus",
        "boot",
        "settings",
        "wifi",
        "bluetooth",
        "torch",
        "lock",
        "clear",
        "locate me",
        "power",
        "contacts",
        "keyboard",
        "theme grid",
        "theme console",
        "set home",
        "status",
        "help",
    )

    init {
        viewModelScope.launch {
            customCommandDao.observeAll().collect { customCommandsCache.value = it }
        }
        viewModelScope.launch {
            commandMacroDao.observeAll().collect { macrosCache.value = it }
        }
    }

    private val suggestionsFlow = combine(
        consoleInput,
        searchQuery,
        activeInputTarget,
        appLayoutRepository.installedApps,
        combine(customCommandsCache, macrosCache) { cmds, macros -> cmds to macros },
    ) { cmdInput, filterInput, target, apps, (customCmds, macros) ->
        val raw = if (target == ConsoleInputTarget.SEARCH_FILTER) filterInput else cmdInput
        val clean = raw.trim()
        if (target == ConsoleInputTarget.CONSOLE_COMMAND && clean.startsWith("open ", ignoreCase = true)) {
            val appPrefix = clean.removePrefix("open ").trim()
            apps.filter { appPrefix.isEmpty() || it.label.contains(appPrefix, ignoreCase = true) }
                .take(5)
                .map { "open ${it.label.lowercase(Locale.US)}" }
        } else if (clean.isEmpty()) {
            (macros.map { it.name } + customCmds.map { it.trigger } + listOf("apps", "wifi", "torch", "focus"))
                .distinct()
                .take(5)
        } else {
            val macroMatches = macros.map { it.name }.filter { it.startsWith(clean, ignoreCase = true) }
            val customMatches = customCmds.map { it.trigger }.filter { it.startsWith(clean, ignoreCase = true) }
            val cmdMatches = staticCommands.filter { it.startsWith(clean, ignoreCase = true) }
            val appMatches = apps
                .filter { it.label.startsWith(clean, ignoreCase = true) }
                .map { "open ${it.label.lowercase(Locale.US)}" }
            (macroMatches + customMatches + cmdMatches + appMatches).distinct().take(5)
        }
    }

    private val universalResultsFlow = combine(
        universalSearchQuery,
        appLayoutRepository.installedApps,
        contactsSearchCache,
        combine(customCommandsCache, macrosCache) { c, m -> c to m },
        homeWidgetDao.observeQuickNote(),
    ) { query, apps, contacts, (customs, macros), note ->
        universalSearchEngine.search(
            query = query,
            apps = apps,
            contacts = contacts,
            customCommands = customs,
            macros = macros,
            quickNote = note?.content.orEmpty(),
        )
    }

    private data class SystemBundle(
        val telemetry: DeviceTelemetry,
        val defaultHome: Boolean,
        val torch: Boolean,
        val lockArmed: Boolean,
        val accessPromptMsg: String?,
    )

    private data class InputBundle(
        val kbVisible: Boolean,
        val target: ConsoleInputTarget,
        val query: String,
        val input: String,
        val log: List<ConsoleLogLine>,
    )

    private data class LayoutBundle(
        val tiles: List<HomeTileEntity>,
        val folders: List<HomeFolderEntity>,
        val page: Int,
        val folderId: String?,
        val longTile: HomeTileEntity?,
    )

    private data class PanelBundle(
        val showPanel: Boolean,
        val listenerEnabled: Boolean,
        val groups: List<AppNotificationGroup>,
        val controls: SystemControlsSnapshot,
    )

    private data class ExtrasBundle(
        val bootDone: Boolean,
        val showSearch: Boolean,
        val searchQ: String,
        val searchResults: List<UniversalSearchResult>,
        val focusPrompt: HomeTileEntity?,
    )

    private val systemBundleFlow = combine(
        telemetryRepository.telemetryFlow,
        isDefaultHome,
        actionController.torchEnabledFlow,
        appLockArmed,
        accessibilityPromptMessage,
    ) { telemetry, defaultHome, torch, lockArmed, accessPrompt ->
        SystemBundle(telemetry, defaultHome, torch, lockArmed, accessPrompt)
    }

    private val inputBundleFlow = combine(
        keyboardVisible,
        activeInputTarget,
        searchQuery,
        consoleInput,
        consoleLog,
    ) { kbVisible, target, query, input, log ->
        InputBundle(kbVisible, target, query, input, log)
    }

    private val layoutBundleFlow = combine(
        appLayoutRepository.tilesFlow,
        appLayoutRepository.foldersFlow,
        currentPage,
        openFolderId,
        longPressedTile,
    ) { tiles, folders, page, folderId, longTile ->
        LayoutBundle(tiles, folders, page, folderId, longTile)
    }

    private val panelBundleFlow = combine(
        showSystemLogPanel,
        notificationRepository.listenerAccessEnabled,
        notificationRepository.groups,
        systemPanelController.snapshotChangesFlow,
        manualControlsOverride,
    ) { showPanel, listenerEnabled, groups, sysSnap, manual ->
        PanelBundle(showPanel, listenerEnabled, groups, manual ?: sysSnap)
    }

    private val extrasBundleFlow = combine(
        bootCompletedThisSession,
        showUniversalSearch,
        universalSearchQuery,
        universalResultsFlow,
        focusBlockedPromptTile,
    ) { bootDone, showSearch, searchQ, results, focusPrompt ->
        ExtrasBundle(bootDone, showSearch, searchQ, results, focusPrompt)
    }

    private val prefsAndLayoutFlow = combine(
        preferencesManager.preferencesFlow,
        pinnedAppDao.observePinnedApps(),
        layoutBundleFlow,
        panelBundleFlow,
        extrasBundleFlow,
    ) { prefs, pinned, layout, panel, extras ->
        Five(prefs, pinned, layout, panel, extras)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        prefsAndLayoutFlow,
        systemBundleFlow,
        inputBundleFlow,
        combine(keyboardMeta, suggestionsFlow, clipboardStore.items) { meta, sug, clip ->
            Triple(meta, sug, clip)
        },
    ) { (prefs, pinned, layout, panel, extras), sys, inp, (meta, sug, clip) ->
        val rootTiles = layout.tiles.filter { !it.isDock && it.folderId == null }
        val maxPage = (rootTiles.maxOfOrNull { it.pageIndex } ?: 1).coerceAtLeast(1)
        val pages = (0..maxPage).map { idx ->
            rootTiles.filter { it.pageIndex == idx }.sortedBy { it.positionOrder }
        }
        val dockTiles = layout.tiles.filter { it.isDock }.sortedBy { it.positionOrder }

        HomeUiState(
            themeMode = prefs.themeMode,
            gridColumns = prefs.gridColumns,
            swipeDownAction = prefs.swipeDownAction,
            swipeUpAction = prefs.swipeUpAction,
            swipeLeftAction = prefs.swipeLeftAction,
            swipeRightAction = prefs.swipeRightAction,
            doubleTapAction = prefs.doubleTapAction,
            showBootOverlay = prefs.showBootAnimation && !extras.bootDone,
            showUniversalSearch = extras.showSearch,
            universalSearchQuery = extras.searchQ,
            universalSearchResults = extras.searchResults,
            focusModeEnabled = prefs.focusModeEnabled,
            focusStartedAtMs = prefs.focusModeStartedAtMs,
            focusBlockedPromptTile = extras.focusPrompt,
            notificationPanelEnabled = prefs.notificationPanelEnabled,
            notificationPanelShowSliders = prefs.notificationPanelShowSliders,
            telemetry = sys.telemetry,
            isDefaultHome = sys.defaultHome,
            torchEnabled = sys.torch,
            appLockArmed = sys.lockArmed,
            showAccessibilityPrompt = sys.accessPromptMsg != null,
            accessibilityPromptMessage = sys.accessPromptMsg.orEmpty(),
            showSystemLogPanel = panel.showPanel,
            notificationAccessEnabled = panel.listenerEnabled,
            notificationGroups = panel.groups,
            systemControls = panel.controls,
            pages = pages,
            currentPage = layout.page.coerceIn(0, pages.lastIndex),
            dockTiles = dockTiles,
            folders = layout.folders,
            allTiles = layout.tiles,
            openFolderId = layout.folderId,
            longPressedTile = layout.longTile,
            pinnedApps = pinned,
            customKeyboardEnabled = prefs.customKeyboardEnabled,
            keyboardVisible = inp.kbVisible,
            activeInputTarget = inp.target,
            searchQuery = inp.query,
            consoleInput = inp.input,
            consoleLog = inp.log,
            keyboardState = meta.copy(
                activeSecondLanguage = prefs.keyboardSecondLanguage,
                keyHeightDp = prefs.keyboardKeyHeightDp,
                vibrationEnabled = prefs.keyboardVibrationEnabled,
                circleKeys = prefs.themeMode == LauncherThemeMode.GRID || prefs.keyboardCircleKeys,
                suggestions = sug,
                clipboardItems = clip,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    private data class Five<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
    )

    fun refreshDefaultHomeAndApps() {
        isDefaultHome.value = actionController.isDefaultHomeLauncher()
        notificationRepository.refreshAccessStatus()
        manualControlsOverride.value = systemPanelController.readSnapshot()
        viewModelScope.launch {
            appLayoutRepository.reconcileWithInstalledApps()
        }
    }

    fun dismissBootOverlay() {
        bootCompletedThisSession.value = true
    }

    fun openUniversalSearch() {
        showUniversalSearch.value = true
        if (contactsRepository.hasReadPermission()) {
            viewModelScope.launch {
                contactsSearchCache.value = contactsRepository.loadContacts()
            }
        }
    }

    fun closeUniversalSearch() {
        showUniversalSearch.value = false
    }

    fun onUniversalSearchQueryChange(query: String) {
        universalSearchQuery.value = query
    }

    fun onUniversalSearchResultSelected(result: UniversalSearchResult) {
        showUniversalSearch.value = false
        universalSearchQuery.value = ""
        when (result) {
            is UniversalSearchResult.CalculatorResult -> {
                consoleInput.value = result.valueText
                appendLog("CALC = ${result.valueText}")
            }
            is UniversalSearchResult.AppResult -> {
                launchAppWithFocusGuard(
                    HomeTileEntity(
                        id = "search_${result.app.packageName}",
                        kind = HomeTileKind.APP,
                        label = result.app.label,
                        packageName = result.app.packageName,
                    ),
                )
            }
            is UniversalSearchResult.ContactResult -> {
                val number = result.contact.primaryNumber
                if (number != null) {
                    contactsRepository.openDialer(number)
                } else {
                    _navigationEvents.trySend(HomeNavigationEvent.OpenContacts)
                }
            }
            is UniversalSearchResult.CommandResult -> runCommand(result.commandText)
            is UniversalSearchResult.MacroResult -> executeMacro(result.macro)
            is UniversalSearchResult.NoteResult -> _navigationEvents.trySend(HomeNavigationEvent.OpenWidgets)
            is UniversalSearchResult.SettingResult -> _navigationEvents.trySend(HomeNavigationEvent.OpenSettings)
        }
    }

    fun toggleFocusMode(explicit: Boolean? = null) {
        viewModelScope.launch {
            val next = explicit ?: !uiState.value.focusModeEnabled
            preferencesManager.setFocusMode(next)
            appendLog("FOCUS MODE -> ${if (next) "ACTIVE" else "OFF"}")
        }
    }

    fun dismissFocusBlockedPrompt() {
        focusBlockedPromptTile.value = null
    }

    fun overrideFocusAndLaunch() {
        val tile = focusBlockedPromptTile.value ?: return
        focusBlockedPromptTile.value = null
        val pkg = tile.packageName ?: return
        if (actionController.launchPackage(pkg)) {
            viewModelScope.launch { appLayoutRepository.recordAppLaunch(pkg) }
            appendLog("FOCUS OVERRIDE -> ${tile.label}")
        }
    }

    fun endFocusAndLaunch() {
        val tile = focusBlockedPromptTile.value
        focusBlockedPromptTile.value = null
        viewModelScope.launch {
            preferencesManager.setFocusMode(false)
            appendLog("FOCUS MODE -> OFF")
            tile?.packageName?.let { pkg ->
                if (actionController.launchPackage(pkg)) {
                    appLayoutRepository.recordAppLaunch(pkg)
                }
            }
        }
    }

    fun openSystemLogPanel() {
        if (!uiState.value.notificationPanelEnabled) return
        notificationRepository.refreshAccessStatus()
        manualControlsOverride.value = systemPanelController.readSnapshot()
        showSystemLogPanel.value = true
    }

    fun triggerGesture(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.SYSTEM_LOG -> openSystemLogPanel()
            GestureAction.APP_MENU -> _navigationEvents.trySend(HomeNavigationEvent.OpenAppMenu)
            GestureAction.WIDGETS -> _navigationEvents.trySend(HomeNavigationEvent.OpenWidgets)
            GestureAction.UNIVERSAL_SEARCH -> openUniversalSearch()
            GestureAction.TORCH -> runCommand("torch")
            GestureAction.LOCK_SCREEN -> {
                if (!actionController.isLockScreenSupported()) {
                    appendLog("LOCK SCREEN ACTION REQUIRES ANDROID 9 OR NEWER", isError = true)
                } else if (!actionController.lockScreen()) {
                    accessibilityPromptMessage.value = "LOCK SCREEN REQUIRES OPTIONAL ACCESSIBILITY"
                    appendLog("LOCK SCREEN NEEDS OPTIONAL ACCESSIBILITY SERVICE", isError = true)
                }
            }
            GestureAction.FOCUS_MODE -> toggleFocusMode()
            GestureAction.TOGGLE_THEME -> viewModelScope.launch {
                val next = if (uiState.value.themeMode == LauncherThemeMode.CONSOLE) {
                    LauncherThemeMode.GRID
                } else {
                    LauncherThemeMode.CONSOLE
                }
                preferencesManager.setThemeMode(next)
            }
        }
    }

    fun closeSystemLogPanel() {
        showSystemLogPanel.value = false
    }

    fun togglePanelTorch() {
        actionController.toggleTorch()
    }

    fun togglePanelDnd() {
        systemPanelController.toggleDnd()
        manualControlsOverride.value = systemPanelController.readSnapshot()
    }

    fun togglePanelRotation() {
        systemPanelController.toggleAutoRotate()
        manualControlsOverride.value = systemPanelController.readSnapshot()
    }

    fun openPanelWifi() {
        actionController.openWifiPanel()
    }

    fun openPanelBluetooth() {
        actionController.openBluetoothPanel()
    }

    fun setPanelBrightness(fraction: Float) {
        systemPanelController.setSystemBrightness(fraction)
        val current = manualControlsOverride.value ?: systemPanelController.readSnapshot()
        manualControlsOverride.value = current.copy(brightnessFraction = fraction.coerceIn(0.02f, 1f))
    }

    fun openWriteSettingsPermission() {
        systemPanelController.openWriteSettingsPermission()
    }

    fun setPanelVolume(fraction: Float) {
        systemPanelController.setMusicVolume(fraction)
        val current = manualControlsOverride.value ?: systemPanelController.readSnapshot()
        manualControlsOverride.value = current.copy(volumeFraction = fraction.coerceIn(0f, 1f))
    }

    fun openNotificationListenerSettings() {
        notificationRepository.openNotificationListenerSettings()
    }

    fun openNotification(entry: NotificationEntryModel) {
        if (notificationRepository.openNotification(entry)) {
            showSystemLogPanel.value = false
        }
    }

    fun dismissNotification(key: String) {
        notificationRepository.dismissNotification(key)
    }

    fun clearAllNotifications() {
        notificationRepository.clearAllNotifications()
    }

    fun sendInlineReply(entry: NotificationEntryModel, message: String) {
        notificationRepository.sendInlineReply(entry, message)
    }

    fun createRequestHomeRoleIntent() = actionController.createRequestHomeRoleIntent()

    fun requestDefaultHomeRole() {
        _navigationEvents.trySend(HomeNavigationEvent.RequestDefaultHomeRole)
    }

    fun onPageChanged(page: Int) {
        currentPage.value = page
    }

    fun setKeyboardVisible(visible: Boolean) {
        keyboardVisible.value = visible
    }

    fun selectInputTarget(target: ConsoleInputTarget) {
        activeInputTarget.value = target
        keyboardVisible.value = true
    }

    fun clearSearchFilter() {
        searchQuery.value = ""
    }

    fun dismissAccessibilityPrompt() {
        accessibilityPromptMessage.value = null
    }

    fun openAccessibilitySettings() {
        accessibilityPromptMessage.value = null
        actionController.openAccessibilitySettings()
    }

    fun onTapFeedback(isLongPress: Boolean) {
        val enabled = uiState.value.keyboardState.vibrationEnabled
        if (isLongPress) haptics.longPress(enabled) else haptics.tap(enabled)
    }

    fun onKeyboardHeightChange(heightDp: Int) {
        viewModelScope.launch { preferencesManager.setKeyboardHeightDp(heightDp) }
    }

    fun onVibrationToggle(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setKeyboardVibrationEnabled(enabled) }
    }

    fun onTileTap(tile: HomeTileEntity) {
        if (tile.isLocked && appLockArmed.value) {
            appendLog("ITEM LOCKED: ${tile.label} (LONG-PRESS TO UNLOCK)", isError = true)
            return
        }
        when (tile.kind) {
            HomeTileKind.FOLDER -> openFolderId.value = tile.folderId
            HomeTileKind.COMMAND -> onQuickCommandClick(tile.commandId ?: tile.label)
            HomeTileKind.APP -> launchAppWithFocusGuard(tile)
        }
    }

    private fun launchAppWithFocusGuard(tile: HomeTileEntity) {
        val pkg = tile.packageName ?: return
        viewModelScope.launch {
            val prefs = preferencesManager.preferencesFlow.first()
            if (FocusPolicy.isPackageBlocked(prefs.focusModeEnabled, pkg, prefs.focusBlockedPackages)) {
                focusBlockedPromptTile.value = tile
                return@launch
            }
            if (actionController.launchPackage(pkg)) {
                appLayoutRepository.recordAppLaunch(pkg)
                appendLog("OPENED: ${tile.label}")
            } else {
                appendLog("APP UNAVAILABLE: ${tile.label}", isError = true)
            }
        }
    }

    fun onTileLongPress(tile: HomeTileEntity) {
        onTapFeedback(isLongPress = true)
        longPressedTile.value = tile
    }

    fun dismissLongPressMenu() {
        longPressedTile.value = null
    }

    fun dismissFolderModal() {
        openFolderId.value = null
    }

    fun onTileDrop(source: HomeTileEntity, target: HomeDropTarget?) {
        if (target == null) return
        viewModelScope.launch {
            when (target) {
                HomeDropTarget.Dock -> {
                    appLayoutRepository.moveTileToDock(source.id)
                    appendLog("DOCKED: ${source.label}")
                }
                is HomeDropTarget.Tile -> {
                    if (source.id == target.tileId) return@launch
                    val dst = uiState.value.allTiles.firstOrNull { it.id == target.tileId }
                    if (dst?.kind == HomeTileKind.FOLDER) {
                        appLayoutRepository.groupTilesIntoFolder(source.id, dst.id)
                        appendLog("ADDED ${source.label} -> ${dst.label}")
                    } else {
                        appLayoutRepository.swapOrReorderTiles(source.id, target.tileId)
                    }
                }
            }
        }
    }

    fun moveTileToDock(tile: HomeTileEntity) {
        longPressedTile.value = null
        viewModelScope.launch { appLayoutRepository.moveTileToDock(tile.id) }
    }

    fun moveTileToPage(tile: HomeTileEntity, page: Int) {
        longPressedTile.value = null
        viewModelScope.launch { appLayoutRepository.moveTileToPage(tile.id, page) }
    }

    fun createFolderForTile(tile: HomeTileEntity) {
        longPressedTile.value = null
        viewModelScope.launch {
            appLayoutRepository.createFolderWithTile(tile.id, title = "DIR // ${tile.label.uppercase(Locale.US).take(6)}")
        }
    }

    fun moveTileOutOfFolder(tile: HomeTileEntity) {
        longPressedTile.value = null
        viewModelScope.launch { appLayoutRepository.moveTileOutOfFolder(tile.id) }
    }

    fun toggleTileLock(tile: HomeTileEntity) {
        longPressedTile.value = null
        viewModelScope.launch { appLayoutRepository.toggleTileLock(tile.id) }
    }

    fun openTileAppInfo(tile: HomeTileEntity) {
        longPressedTile.value = null
        tile.packageName?.let { actionController.openAppInfo(it) }
    }

    fun removeTileFromHome(tile: HomeTileEntity) {
        longPressedTile.value = null
        viewModelScope.launch { appLayoutRepository.removeTile(tile.id) }
    }

    fun requestTileUninstall(tile: HomeTileEntity) {
        longPressedTile.value = null
        tile.packageName?.let { actionController.requestUninstall(it) }
    }

    fun renameOpenFolder(newTitle: String) {
        val id = openFolderId.value ?: return
        viewModelScope.launch { appLayoutRepository.renameFolder(id, newTitle) }
    }

    fun dissolveOpenFolder() {
        val id = openFolderId.value ?: return
        openFolderId.value = null
        viewModelScope.launch { appLayoutRepository.deleteFolderAndRestoreChildren(id) }
    }

    fun onQuickCommandClick(commandId: String) {
        when (commandId) {
            "apps" -> _navigationEvents.trySend(HomeNavigationEvent.OpenAppMenu)
            "widgets" -> _navigationEvents.trySend(HomeNavigationEvent.OpenWidgets)
            "settings" -> _navigationEvents.trySend(HomeNavigationEvent.OpenSettings)
            "log" -> openSystemLogPanel()
            "wifi" -> runCommand("wifi")
            "bluetooth" -> runCommand("bluetooth")
            "torch" -> runCommand("torch")
            "lock_apps" -> runCommand("lock apps")
            "clear" -> runCommand("clear")
            "locate me" -> runCommand("locate me")
            "power" -> runCommand("power")
            else -> runCommand(commandId)
        }
    }

    fun launchPinnedApp(app: PinnedAppEntity) {
        launchAppWithFocusGuard(
            HomeTileEntity(
                id = "pin_${app.packageName}",
                kind = HomeTileKind.APP,
                label = app.label,
                packageName = app.packageName,
            ),
        )
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            executeLocateMe()
        } else {
            appendLog("LOCATION DENIED // LAUNCHER CONTINUES NORMALLY", isError = true)
        }
    }

    fun onContactsPermissionResult(granted: Boolean) {
        val target = pendingCallTarget
        pendingCallTarget = null
        if (granted && !target.isNullOrBlank()) {
            viewModelScope.launch { executeCall(target) }
        } else {
            appendLog("CONTACTS DENIED // TRY 'call <number>' DIRECTLY", isError = true)
        }
    }

    fun onKeyboardAction(action: KeyboardKeyAction) {
        val target = activeInputTarget.value
        when (action) {
            is KeyboardKeyAction.TextInput -> {
                if (target == ConsoleInputTarget.SEARCH_FILTER) {
                    searchQuery.value += action.text
                } else {
                    consoleInput.value += action.text
                }
                if (keyboardMeta.value.shiftState == ShiftState.ONCE) {
                    keyboardMeta.value = keyboardMeta.value.copy(shiftState = ShiftState.OFF)
                }
            }
            KeyboardKeyAction.Backspace -> {
                if (target == ConsoleInputTarget.SEARCH_FILTER) {
                    if (searchQuery.value.isNotEmpty()) searchQuery.value = searchQuery.value.dropLast(1)
                } else {
                    if (consoleInput.value.isNotEmpty()) consoleInput.value = consoleInput.value.dropLast(1)
                }
            }
            KeyboardKeyAction.Space -> {
                if (target == ConsoleInputTarget.SEARCH_FILTER) {
                    searchQuery.value += " "
                } else {
                    consoleInput.value += " "
                }
            }
            KeyboardKeyAction.Up -> navigateHistory(older = true)
            KeyboardKeyAction.Down -> navigateHistory(older = false)
            KeyboardKeyAction.Right -> autocompleteCurrent()
            KeyboardKeyAction.Go -> {
                if (target == ConsoleInputTarget.SEARCH_FILTER) {
                    val query = searchQuery.value.trim()
                    if (query.isNotEmpty()) {
                        runCommand(query)
                    }
                } else {
                    val raw = consoleInput.value.trim()
                    if (raw.isNotEmpty()) {
                        commandHistory.add(raw)
                        historyCursor = -1
                        consoleInput.value = ""
                        runCommand(raw)
                    }
                }
            }
            KeyboardKeyAction.ToggleShift -> {
                val next = when (keyboardMeta.value.shiftState) {
                    ShiftState.OFF -> ShiftState.ONCE
                    ShiftState.ONCE, ShiftState.CAPS_LOCK -> ShiftState.OFF
                }
                keyboardMeta.value = keyboardMeta.value.copy(shiftState = next)
            }
            KeyboardKeyAction.ToggleCapsLock -> {
                val next = if (keyboardMeta.value.shiftState == ShiftState.CAPS_LOCK) {
                    ShiftState.OFF
                } else {
                    ShiftState.CAPS_LOCK
                }
                keyboardMeta.value = keyboardMeta.value.copy(shiftState = next)
            }
            KeyboardKeyAction.ToggleSymbols -> {
                val nextLayer = if (keyboardMeta.value.layer == KeyboardLayer.SYMBOLS) {
                    KeyboardLayer.ALPHA
                } else {
                    KeyboardLayer.SYMBOLS
                }
                keyboardMeta.value = keyboardMeta.value.copy(layer = nextLayer)
            }
            KeyboardKeyAction.ToggleTools -> {
                val nextTools = !keyboardMeta.value.toolsExpanded
                if (nextTools) clipboardStore.refreshFromSystem(isSensitiveSession = false)
                keyboardMeta.value = keyboardMeta.value.copy(toolsExpanded = nextTools)
            }
            KeyboardKeyAction.ToggleLanguage -> {
                keyboardMeta.value = keyboardMeta.value.copy(
                    usingSecondLanguage = !keyboardMeta.value.usingSecondLanguage,
                )
            }
            is KeyboardKeyAction.SwitchLayer -> {
                if (action.layer == KeyboardLayer.CLIPBOARD) {
                    clipboardStore.refreshFromSystem(isSensitiveSession = false)
                }
                keyboardMeta.value = keyboardMeta.value.copy(layer = action.layer)
            }
            is KeyboardKeyAction.PickSuggestion -> {
                if (target == ConsoleInputTarget.SEARCH_FILTER) {
                    searchQuery.value = action.suggestion
                } else {
                    consoleInput.value = action.suggestion
                }
            }
            is KeyboardKeyAction.PasteClipboard -> {
                if (target == ConsoleInputTarget.SEARCH_FILTER) {
                    searchQuery.value += action.text
                } else {
                    consoleInput.value += action.text
                }
                keyboardMeta.value = keyboardMeta.value.copy(layer = KeyboardLayer.ALPHA)
            }
            KeyboardKeyAction.ClearClipboard -> clipboardStore.clearAll()
            KeyboardKeyAction.OpenSetup -> _navigationEvents.trySend(HomeNavigationEvent.OpenKeyboardSetup)
        }
    }

    private fun navigateHistory(older: Boolean) {
        if (commandHistory.isEmpty()) return
        if (older) {
            historyCursor = if (historyCursor == -1) commandHistory.lastIndex else (historyCursor - 1).coerceAtLeast(0)
            consoleInput.value = commandHistory[historyCursor]
        } else {
            if (historyCursor == -1) return
            if (historyCursor < commandHistory.lastIndex) {
                historyCursor += 1
                consoleInput.value = commandHistory[historyCursor]
            } else {
                historyCursor = -1
                consoleInput.value = ""
            }
        }
    }

    private fun autocompleteCurrent() {
        val candidate = uiState.value.keyboardState.suggestions.firstOrNull() ?: return
        if (activeInputTarget.value == ConsoleInputTarget.SEARCH_FILTER) {
            searchQuery.value = candidate
        } else {
            consoleInput.value = candidate
        }
    }

    private fun executeMacro(macro: CommandMacroEntity) {
        val rawSteps = MacroParser.parseSteps(macro.stepsSerialized)
        val safeSteps = MacroParser.filterNonRecursiveSteps(macro.name, rawSteps)
        appendLog("MACRO [${macro.name}] -> ${safeSteps.size} STEPS")
        viewModelScope.launch {
            for (step in safeSteps) {
                runCommand(step, allowLookup = false)
                delay(160L)
            }
        }
    }

    private fun runCommand(rawCommand: String, allowLookup: Boolean = true) {
        val clean = rawCommand.trim()
        if (clean.isEmpty()) return
        val lower = clean.lowercase(Locale.US)

        if (allowLookup) {
            val macroTarget = if (lower.startsWith("macro ")) {
                clean.substring(6).trim().lowercase(Locale.US)
            } else {
                lower
            }
            val macro = macrosCache.value.firstOrNull { it.name.equals(macroTarget, ignoreCase = true) }
            if (macro != null) {
                appendLog("ak> $clean", isCommand = true)
                executeMacro(macro)
                return
            }

            val custom = customCommandsCache.value.firstOrNull { it.trigger.equals(lower, ignoreCase = true) }
            if (custom != null) {
                appendLog("ak> $clean -> ${custom.actionCommand}", isCommand = true)
                runCommand(custom.actionCommand, allowLookup = false)
                return
            }
        }

        appendLog("ak> $clean", isCommand = true)

        when {
            lower == "help" -> appendLog(
                "CMDS: apps | widgets | log | search | focus | boot | settings | wifi | bluetooth | torch | lock | clear | locate me | power | open <app> | call <name/num>",
            )
            lower == "clear" -> consoleLog.value = emptyList()
            lower == "apps" -> _navigationEvents.trySend(HomeNavigationEvent.OpenAppMenu)
            lower == "widgets" -> _navigationEvents.trySend(HomeNavigationEvent.OpenWidgets)
            lower == "log" || lower == "notifications" || lower == "system log" -> openSystemLogPanel()
            lower == "search" -> openUniversalSearch()
            lower == "boot" -> bootCompletedThisSession.value = false
            lower == "focus" -> toggleFocusMode()
            lower == "focus on" -> toggleFocusMode(true)
            lower == "focus off" -> toggleFocusMode(false)
            lower == "contacts" -> _navigationEvents.trySend(HomeNavigationEvent.OpenContacts)
            lower == "settings" -> _navigationEvents.trySend(HomeNavigationEvent.OpenSettings)
            lower == "keyboard" -> _navigationEvents.trySend(HomeNavigationEvent.OpenKeyboardSetup)
            lower == "set home" || lower == "default home" -> requestDefaultHomeRole()
            lower == "lock" -> triggerGesture(GestureAction.LOCK_SCREEN)
            lower == "wifi" || lower == "wi-fi" -> {
                if (actionController.openWifiPanel()) {
                    appendLog("OPENED WI-FI SYSTEM PANEL")
                } else {
                    appendLog("WI-FI PANEL UNAVAILABLE", isError = true)
                }
            }
            lower == "bluetooth" || lower == "bt" -> {
                if (actionController.openBluetoothPanel()) {
                    appendLog("OPENED BLUETOOTH PANEL")
                } else {
                    appendLog("BLUETOOTH SETTINGS UNAVAILABLE", isError = true)
                }
            }
            lower == "torch" || lower == "torch on" || lower == "torch off" -> {
                val explicit = when (lower) {
                    "torch on" -> true
                    "torch off" -> false
                    else -> null
                }
                actionController.toggleTorch(explicit)
                    .onSuccess { enabled -> appendLog("TORCH -> ${if (enabled) "ON" else "OFF"}") }
                    .onFailure { err -> appendLog("TORCH ERROR: ${err.message ?: "UNAVAILABLE"}", isError = true) }
            }
            lower == "lock apps" -> {
                val next = !appLockArmed.value
                appLockArmed.value = next
                appendLog("APP LOCK GUARD -> ${if (next) "ARMED" else "DISARMED"}")
            }
            lower == "locate me" || lower == "locate" -> executeLocateMe()
            lower == "power" -> {
                if (actionController.openPowerMenu()) {
                    appendLog("OPENED SYSTEM POWER MENU")
                } else {
                    accessibilityPromptMessage.value = "POWER DIALOG REQUIRES OPTIONAL ACCESSIBILITY"
                    appendLog("POWER MENU NEEDS OPTIONAL ACCESSIBILITY SERVICE", isError = true)
                }
            }
            lower == "enable power" -> openAccessibilitySettings()
            lower == "theme console" -> viewModelScope.launch {
                preferencesManager.setThemeMode(LauncherThemeMode.CONSOLE)
                appendLog("THEME -> CONSOLE")
            }
            lower == "theme grid" -> viewModelScope.launch {
                preferencesManager.setThemeMode(LauncherThemeMode.GRID)
                appendLog("THEME -> GRID")
            }
            lower == "status" -> {
                val t = uiState.value.telemetry
                appendLog("${t.deviceModel} | ${t.androidVersion} (API ${Build.VERSION.SDK_INT}) | BAT ${t.batteryPercent}% | NET ${t.networkLabel}")
            }
            lower.startsWith("open ") -> {
                val appQuery = clean.substring(5).trim()
                viewModelScope.launch {
                    val app = appLayoutRepository.installedApps.value.firstOrNull {
                        it.label.equals(appQuery, ignoreCase = true)
                    } ?: appLayoutRepository.installedApps.value.firstOrNull {
                        it.label.startsWith(appQuery, ignoreCase = true)
                    } ?: appLayoutRepository.installedApps.value.firstOrNull {
                        it.label.contains(appQuery, ignoreCase = true)
                    }
                    if (app != null) {
                        launchAppWithFocusGuard(
                            HomeTileEntity(
                                id = "cmd_open_${app.packageName}",
                                kind = HomeTileKind.APP,
                                label = app.label,
                                packageName = app.packageName,
                            ),
                        )
                    } else {
                        appendLog("APP NOT FOUND: '$appQuery'", isError = true)
                    }
                }
            }
            lower.startsWith("call ") -> {
                val target = clean.substring(5).trim()
                viewModelScope.launch { executeCall(target) }
            }
            else -> {
                viewModelScope.launch {
                    val app = appLayoutRepository.installedApps.value.firstOrNull {
                        it.label.equals(clean, ignoreCase = true)
                    } ?: appLayoutRepository.installedApps.value.firstOrNull {
                        it.label.startsWith(clean, ignoreCase = true)
                    }
                    if (app != null) {
                        launchAppWithFocusGuard(
                            HomeTileEntity(
                                id = "cmd_direct_${app.packageName}",
                                kind = HomeTileKind.APP,
                                label = app.label,
                                packageName = app.packageName,
                            ),
                        )
                    } else {
                        appendLog("UNKNOWN CMD '$clean'. TYPE 'help'.", isError = true)
                    }
                }
            }
        }
    }

    private fun executeLocateMe() {
        when (val result = actionController.readLastKnownLocation()) {
            is LocateResult.Coordinates -> appendLog(
                String.format(
                    Locale.US,
                    "FIX [%s]: %.5f, %.5f (±%.0fm)",
                    result.provider.uppercase(Locale.US),
                    result.lat,
                    result.lon,
                    result.accuracyM,
                ),
            )
            LocateResult.PermissionRequired -> _navigationEvents.trySend(HomeNavigationEvent.RequestLocationPermission)
            LocateResult.Unavailable -> appendLog("NO CACHED LOCATION FIX AVAILABLE", isError = true)
        }
    }

    private suspend fun executeCall(target: String) {
        when (val result = actionController.callByQuery(target)) {
            is CallResult.Dialing -> appendLog("DIALING ${result.displayName} (${result.number})")
            CallResult.PermissionRequired -> {
                pendingCallTarget = target
                _navigationEvents.trySend(HomeNavigationEvent.RequestContactsPermission)
            }
            is CallResult.NotFound -> appendLog("CONTACT NOT FOUND: '${result.query}'", isError = true)
        }
    }

    private fun appendLog(text: String, isCommand: Boolean = false, isError: Boolean = false) {
        val prefix = if (isCommand) "" else "[${actionController.formatTimestamp()}] "
        val entry = ConsoleLogLine(
            id = lineIdCounter++,
            text = "$prefix$text",
            isCommand = isCommand,
            isError = isError,
        )
        consoleLog.value = (consoleLog.value + entry).takeLast(80)
    }
}
