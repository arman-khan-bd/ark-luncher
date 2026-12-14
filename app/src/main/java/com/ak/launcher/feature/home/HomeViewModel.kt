package com.ak.launcher.feature.home

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.os.SystemClock
import com.ak.launcher.core.database.dao.CommandMacroDao
import com.ak.launcher.core.database.dao.CustomCommandDao
import com.ak.launcher.core.database.dao.HomeWidgetDao
import com.ak.launcher.core.database.dao.PinnedAppDao
import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.HomeTileKind
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.database.entity.QuickNoteEntity
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.system.AkAccessibilityService
import com.ak.launcher.core.system.AppLayoutRepository
import com.ak.launcher.core.system.CallResult
import com.ak.launcher.core.system.DeviceActionController
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.core.system.DeviceTelemetryRepository
import com.ak.launcher.core.system.LocateResult
import com.ak.launcher.feature.appmenu.InstalledApp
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
import com.ak.launcher.feature.notifications.NotificationButtonAction
import com.ak.launcher.feature.notifications.NotificationEntryModel
import com.ak.launcher.feature.notifications.NotificationFilterTab
import com.ak.launcher.feature.notifications.NotificationRepository
import com.ak.launcher.feature.notifications.NotificationShadeLogic
import com.ak.launcher.feature.notifications.NotificationShadeSummary
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import com.ak.launcher.feature.notifications.PanelActionId
import com.ak.launcher.feature.notifications.PanelActionSpecRegistry
import com.ak.launcher.feature.notifications.overlay.GlobalStatusOverlayCoordinator
import com.ak.launcher.feature.notifications.QsDispatchOutcome
import com.ak.launcher.feature.notifications.QsTileId
import com.ak.launcher.feature.notifications.QsTileSpecRegistry
import com.ak.launcher.feature.notifications.SnoozedNotificationModel
import com.ak.launcher.feature.notifications.SystemControlsSnapshot
import com.ak.launcher.feature.notifications.SystemPanelController
import com.ak.launcher.feature.search.UniversalSearchEngine
import com.ak.launcher.feature.search.UniversalSearchResult
import com.ak.launcher.feature.widgets.data.MediaControlRepository
import com.ak.launcher.feature.widgets.data.MediaControlState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeNavigationEvent {
    data object OpenAppMenu : HomeNavigationEvent
    data object OpenWidgets : HomeNavigationEvent
    data object OpenContacts : HomeNavigationEvent
    data object OpenSettings : HomeNavigationEvent
    data object OpenKeyboardSetup : HomeNavigationEvent
    data object OpenShadeSetup : HomeNavigationEvent
    data object RequestDefaultHomeRole : HomeNavigationEvent
    data object RequestLocationPermission : HomeNavigationEvent
    data object RequestContactsPermission : HomeNavigationEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesManager: PreferencesManager,
    pinnedAppDao: PinnedAppDao,
    private val customCommandDao: CustomCommandDao,
    private val commandMacroDao: CommandMacroDao,
    private val homeWidgetDao: HomeWidgetDao,
    private val appLayoutRepository: AppLayoutRepository,
    telemetryRepository: DeviceTelemetryRepository,
    private val actionController: DeviceActionController,
    private val notificationRepository: NotificationRepository,
    private val systemPanelController: SystemPanelController,
    private val mediaControlRepository: MediaControlRepository,
    private val contactsRepository: ContactsRepository,
    private val universalSearchEngine: UniversalSearchEngine,
    private val commandExecutor: CommandExecutor,
    private val clipboardStore: KeyboardClipboardStore,
    private val haptics: AkHaptics,
) : ViewModel() {

    private val _navigationEvents = Channel<HomeNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private val isDefaultHome = MutableStateFlow(actionController.isDefaultHomeLauncher())
    private val appLockArmed = MutableStateFlow(false)
    private val accessibilityPromptMessage = MutableStateFlow<String?>(null)
    private val showSystemLogPanel = MutableStateFlow(false)
    private val globalShadeConnected = MutableStateFlow(
        GlobalStatusOverlayCoordinator.isAnyOverlayModeGranted(context),
    )
    private val dismissedGlobalBarHint = MutableStateFlow(false)
    private val manualControlsOverride = MutableStateFlow<SystemControlsSnapshot?>(null)
    private val notificationFilterTab = MutableStateFlow(NotificationFilterTab.ALL)
    private val panelMediaState = MutableStateFlow(mediaControlRepository.readState())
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
    private val quickPicker = MutableStateFlow<CommandQuickPicker?>(null)

    private val customCommandsCache = MutableStateFlow<List<CustomCommandEntity>>(emptyList())
    private val macrosCache = MutableStateFlow<List<CommandMacroEntity>>(emptyList())

    private val commandHistory = mutableListOf<String>()
    private var historyCursor = -1
    private var lineIdCounter = 1L
    private var pendingCallTarget: String? = null
    private var lastNavigationSentMs = 0L
    private var lastNavigationEventSent: HomeNavigationEvent? = null

    private val consoleLog = MutableStateFlow(
        listOf(
            ConsoleLogLine(id = 0L, text = "[${actionController.formatTimestamp()}] AK CONSOLE READY // 'help'"),
        ),
    )

    private val keyboardMeta = MutableStateFlow(
        KeyboardUiState(mode = KeyboardMode.HOME_CONSOLE),
    )

    init {
        viewModelScope.launch {
            customCommandDao.observeAll().collect { customCommandsCache.value = it }
        }
        viewModelScope.launch {
            commandMacroDao.observeAll().collect { macrosCache.value = it }
        }
        if (contactsRepository.hasReadPermission()) {
            viewModelScope.launch {
                contactsSearchCache.value = contactsRepository.loadContacts()
            }
        }
    }

    private val commandHost = object : CommandHostAdapter {
        override fun openAppMenu() {
            sendNavigationDebounced(HomeNavigationEvent.OpenAppMenu)
        }

        override fun openWidgets() {
            sendNavigationDebounced(HomeNavigationEvent.OpenWidgets)
        }

        override fun openNotificationShade() {
            openSystemLogPanel()
        }

        override fun openUniversalSearch() {
            this@HomeViewModel.openUniversalSearch()
        }

        override fun replayBootSequence() {
            bootCompletedThisSession.value = false
        }

        override suspend fun setFocusMode(explicit: Boolean?): Boolean {
            val next = explicit ?: !uiState.value.focusModeEnabled
            preferencesManager.setFocusMode(next)
            return next
        }

        override fun openContacts() {
            _navigationEvents.trySend(HomeNavigationEvent.OpenContacts)
        }

        override fun openSettings() {
            _navigationEvents.trySend(HomeNavigationEvent.OpenSettings)
        }

        override fun openKeyboardSetup() {
            _navigationEvents.trySend(HomeNavigationEvent.OpenKeyboardSetup)
        }

        override fun openShadeSetup() {
            _navigationEvents.trySend(HomeNavigationEvent.OpenShadeSetup)
        }

        override fun requestDefaultHomeRole() {
            this@HomeViewModel.requestDefaultHomeRole()
        }

        override fun isLockScreenSupported(): Boolean = actionController.isLockScreenSupported()

        override fun lockScreen(): Boolean = actionController.lockScreen()

        override fun openPowerMenu(): Boolean = actionController.openPowerMenu()

        override fun promptAccessibility(message: String) {
            accessibilityPromptMessage.value = message
        }

        override fun openAccessibilitySettings() {
            this@HomeViewModel.openAccessibilitySettings()
        }

        override fun toggleAppLockGuard(): Boolean {
            val next = !appLockArmed.value
            appLockArmed.value = next
            return next
        }

        override fun openWifiPanel(): Boolean = actionController.openWifiPanel()

        override fun openBluetoothPanel(): Boolean = actionController.openBluetoothPanel()

        override fun toggleTorch(explicit: Boolean?): Result<Boolean> = actionController.toggleTorch(explicit)

        override fun clearConsoleLog() {
            consoleLog.value = emptyList()
        }

        override fun readLocation(): LocateResult = actionController.readLastKnownLocation()

        override fun requestLocationPermission() {
            _navigationEvents.trySend(HomeNavigationEvent.RequestLocationPermission)
        }

        override suspend fun setThemeMode(mode: LauncherThemeMode) {
            preferencesManager.setThemeMode(mode)
        }

        override fun deviceStatusSummary(): String {
            val t = uiState.value.telemetry
            return "${t.deviceModel} | ${t.androidVersion} (API ${Build.VERSION.SDK_INT}) | BAT ${t.batteryPercent}% | NET ${t.networkLabel}"
        }

        override fun installedApps(): List<InstalledApp> = appLayoutRepository.installedApps.value

        override suspend fun launchApp(app: InstalledApp): Boolean {
            return launchAppSuspend(
                HomeTileEntity(
                    id = "cmd_open_${app.packageName}",
                    kind = HomeTileKind.APP,
                    label = app.label,
                    packageName = app.packageName,
                ),
            )
        }

        override fun openAppPicker(apps: List<InstalledApp>) {
            quickPicker.value = CommandQuickPicker.AppPicker(apps)
        }

        override fun hasContactsPermission(): Boolean = contactsRepository.hasReadPermission()

        override suspend fun loadContactsForPicker(): List<ContactEntry> {
            val loaded = contactsRepository.loadContacts()
            contactsSearchCache.value = loaded
            return loaded
        }

        override fun openContactPicker(contacts: List<ContactEntry>) {
            quickPicker.value = CommandQuickPicker.ContactPicker(contacts)
        }

        override suspend fun callByQuery(query: String): CallResult = actionController.callByQuery(query)

        override fun requestContactsPermission(pendingTarget: String?) {
            pendingCallTarget = pendingTarget
            _navigationEvents.trySend(HomeNavigationEvent.RequestContactsPermission)
        }

        override fun scheduleMacroSteps(macro: CommandMacroEntity, runner: suspend (String) -> Unit) {
            val rawSteps = MacroParser.parseSteps(macro.stepsSerialized)
            val safeSteps = MacroParser.filterNonRecursiveSteps(macro.name, rawSteps)
            viewModelScope.launch {
                for (step in safeSteps) {
                    runner(step)
                    delay(160L)
                }
            }
        }

        override fun appendLog(text: String, isCommand: Boolean, isError: Boolean) {
            this@HomeViewModel.appendLog(text, isCommand, isError)
        }
    }

    private val suggestionsLookupBundle = combine(
        customCommandsCache,
        macrosCache,
        contactsSearchCache,
    ) { customCmds, macros, contacts ->
        Triple(customCmds, macros, contacts)
    }

    private val suggestionsFlow = combine(
        consoleInput,
        searchQuery,
        activeInputTarget,
        appLayoutRepository.installedApps,
        suggestionsLookupBundle,
    ) { cmdInput, filterInput, target, apps, (customCmds, macros, contacts) ->
        commandExecutor.suggestionsFor(
            target = target,
            consoleInput = cmdInput,
            searchQuery = filterInput,
            apps = apps,
            contacts = contacts,
            hasContactsPermission = contactsRepository.hasReadPermission(),
            customCommands = customCmds,
            macros = macros,
        )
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
        val globalShadeConnected: Boolean,
        val listenerEnabled: Boolean,
        val groups: List<AppNotificationGroup>,
        val silentGroups: List<AppNotificationGroup>,
        val snoozedEntries: List<SnoozedNotificationModel>,
        val historyEntries: List<NotificationHistoryEntity>,
        val appRules: List<AppNotificationRuleEntity>,
        val filterTab: NotificationFilterTab,
        val mutedPackages: Set<String>,
        val summary: NotificationShadeSummary,
        val controls: SystemControlsSnapshot,
        val mediaState: MediaControlState,
        val quickNoteText: String,
    )

    private data class ExtrasBundle(
        val bootDone: Boolean,
        val showSearch: Boolean,
        val searchQ: String,
        val searchResults: List<UniversalSearchResult>,
        val focusPrompt: HomeTileEntity?,
        val quickPicker: CommandQuickPicker?,
        val globalBarHintDismissed: Boolean,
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

    private val liveMediaStateFlow = merge(
        mediaControlRepository.stateChangesFlow,
        panelMediaState,
    )

    private val panelControlsBundleFlow = combine(
        showSystemLogPanel,
        systemPanelController.snapshotChangesFlow,
        manualControlsOverride,
        liveMediaStateFlow,
        combine(globalShadeConnected, homeWidgetDao.observeQuickNote().map { it?.content.orEmpty() }) { s, n -> s to n },
    ) { showPanel, sysSnap, manual, media, (shadeConnected, noteText) ->
        Five(showPanel, manual ?: sysSnap, media, shadeConnected, noteText)
    }

    private val panelRulesAndSnoozeFlow = combine(
        notificationRepository.mutedPackages,
        notificationRepository.pinnedPackages,
        notificationRepository.locallySnoozedKeys,
        notificationRepository.snoozed,
        combine(notificationRepository.historyEntries, notificationRepository.appRules) { h, r -> h to r },
    ) { muted, pinned, localSnoozed, snoozedList, (history, rules) ->
        Five(muted, pinned, localSnoozed, snoozedList, history to rules)
    }

    private val panelNotificationsBundleFlow = combine(
        notificationRepository.listenerAccessEnabled,
        notificationRepository.groups,
        notificationFilterTab,
        panelRulesAndSnoozeFlow,
    ) { listenerEnabled, rawGroups, filterTab, extra ->
        val muted = extra.first
        val pinned = extra.second
        val localSnoozed = extra.third
        val snoozedList = extra.fourth
        val (history, rules) = extra.fifth

        val summary = NotificationShadeLogic.summarizeGroups(
            groups = rawGroups,
            mutedPackages = muted,
            pinnedPackages = pinned,
            snoozedCount = snoozedList.size,
            locallySnoozedKeys = localSnoozed,
        )
        val partition = NotificationShadeLogic.partitionGroups(
            groups = rawGroups,
            filterTab = filterTab,
            mutedPackages = muted,
            pinnedPackages = pinned,
            locallySnoozedKeys = localSnoozed,
        )
        Triple(listenerEnabled to filterTab, partition to summary, Triple(muted, snoozedList, history to rules))
    }

    private val panelBundleFlow = combine(
        panelControlsBundleFlow,
        panelNotificationsBundleFlow,
    ) { ctrl, (head, partAndSum, meta) ->
        val (listenerEnabled, filterTab) = head
        val (partition, summary) = partAndSum
        val (muted, snoozedList, histAndRules) = meta
        val (history, rules) = histAndRules
        PanelBundle(
            showPanel = ctrl.first,
            globalShadeConnected = ctrl.fourth,
            listenerEnabled = listenerEnabled,
            groups = partition.primaryGroups,
            silentGroups = partition.silentGroups,
            snoozedEntries = snoozedList,
            historyEntries = history,
            appRules = rules,
            filterTab = filterTab,
            mutedPackages = muted,
            summary = summary,
            controls = ctrl.second,
            mediaState = ctrl.third,
            quickNoteText = ctrl.fifth,
        )
    }

    private val extrasBundleFlow = combine(
        bootCompletedThisSession,
        showUniversalSearch,
        universalSearchQuery,
        universalResultsFlow,
        combine(focusBlockedPromptTile, quickPicker, dismissedGlobalBarHint) { focus, picker, hintOff ->
            Triple(focus, picker, hintOff)
        },
    ) { bootDone, showSearch, searchQ, results, (focusPrompt, picker, hintOff) ->
        ExtrasBundle(bootDone, showSearch, searchQ, results, focusPrompt, picker, hintOff)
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
            quickPicker = extras.quickPicker,
            notificationPanelEnabled = prefs.notificationPanelEnabled,
            notificationPanelShowSliders = prefs.notificationPanelShowSliders,
            shadeTransparencyPercent = prefs.shadeTransparencyPercent,
            shadeAccentPreset = prefs.shadeAccentPreset,
            shadeQsColumns = prefs.shadeQsColumns,
            shadeVibrationEnabled = prefs.shadeVibrationEnabled,
            telemetry = sys.telemetry,
            isDefaultHome = sys.defaultHome,
            torchEnabled = sys.torch,
            appLockArmed = sys.lockArmed,
            showAccessibilityPrompt = sys.accessPromptMsg != null,
            accessibilityPromptMessage = sys.accessPromptMsg.orEmpty(),
            showSystemLogPanel = panel.showPanel,
            globalShadeConnected = panel.globalShadeConnected,
            showGlobalBarPermissionHint = prefs.statusBarEnabled &&
                !panel.globalShadeConnected &&
                !extras.globalBarHintDismissed,
            notificationAccessEnabled = panel.listenerEnabled,
            notificationGroups = panel.groups,
            silentNotificationGroups = panel.silentGroups,
            snoozedNotificationEntries = panel.snoozedEntries,
            notificationHistoryEntries = panel.historyEntries,
            notificationAppRules = panel.appRules,
            notificationFilterTab = panel.filterTab,
            mutedNotificationPackages = panel.mutedPackages,
            notificationSummary = panel.summary,
            systemControls = panel.controls,
            activeQsTiles = QsTileSpecRegistry.parseTileIds(prefs.qsTileOrderSerialized),
            activePanelActions = PanelActionSpecRegistry.parseActionIds(prefs.panelActionOrderSerialized),
            panelActionBarPosition = prefs.panelActionBarPosition,
            shadeQuickNoteText = panel.quickNoteText,
            panelMediaState = panel.mediaState,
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
        globalShadeConnected.value = GlobalStatusOverlayCoordinator.isAnyOverlayModeGranted(context)
        notificationRepository.refreshAccessStatus()
        manualControlsOverride.value = systemPanelController.readSnapshot()
        panelMediaState.value = mediaControlRepository.readState()
        if (contactsRepository.hasReadPermission()) {
            viewModelScope.launch {
                contactsSearchCache.value = contactsRepository.loadContacts()
            }
        }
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
            is UniversalSearchResult.MacroResult -> runCommand(result.macro.name)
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
        val connected = GlobalStatusOverlayCoordinator.isAnyOverlayModeGranted(context)
        globalShadeConnected.value = connected
        notificationRepository.refreshAccessStatus()
        manualControlsOverride.value = systemPanelController.readSnapshot()
        panelMediaState.value = mediaControlRepository.readState()
        viewModelScope.launch {
            val prefs = preferencesManager.preferencesFlow.first()
            if (connected &&
                (prefs.globalShadeOverlayEnabled || prefs.statusBarEnabled) &&
                GlobalStatusOverlayCoordinator.openBestGlobalPanel()
            ) {
                return@launch
            }
            showSystemLogPanel.value = true
        }
    }

    fun openShadeSetup() {
        showSystemLogPanel.value = false
        _navigationEvents.trySend(HomeNavigationEvent.OpenShadeSetup)
    }

    fun openPanelSystemNotificationShade() {
        showSystemLogPanel.value = false
        if (!actionController.expandSystemNotificationShade()) {
            _navigationEvents.trySend(HomeNavigationEvent.OpenShadeSetup)
        }
    }

    private fun sendNavigationDebounced(event: HomeNavigationEvent) {
        val now = SystemClock.elapsedRealtime()
        if (lastNavigationEventSent == event && now - lastNavigationSentMs < 420L) {
            return
        }
        lastNavigationEventSent = event
        lastNavigationSentMs = now
        _navigationEvents.trySend(event)
    }

    fun triggerGesture(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.SYSTEM_LOG -> openSystemLogPanel()
            GestureAction.APP_MENU -> sendNavigationDebounced(HomeNavigationEvent.OpenAppMenu)
            GestureAction.WIDGETS -> sendNavigationDebounced(HomeNavigationEvent.OpenWidgets)
            GestureAction.UNIVERSAL_SEARCH -> openUniversalSearch()
            GestureAction.TORCH -> runCommand("torch")
            GestureAction.LOCK_SCREEN -> runCommand("lock")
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

    fun onQsTileTap(tile: QsTileId) {
        viewModelScope.launch {
            val outcome = systemPanelController.executeQsTileTap(
                tile = tile,
                onShadeHiddenForGlobalAction = { showSystemLogPanel.value = false },
            )
            when (outcome) {
                QsDispatchOutcome.UPDATED_LOCALLY -> {
                    manualControlsOverride.value = systemPanelController.readSnapshot()
                }
                QsDispatchOutcome.OPENED_EXTERNAL_PAGE -> {
                    showSystemLogPanel.value = false
                }
                QsDispatchOutcome.CLOSE_SHADE_AND_WAIT -> Unit
            }
        }
    }

    fun onQsTileLongPress(tile: QsTileId) {
        showSystemLogPanel.value = false
        systemPanelController.openQsTileSettings(tile)
    }

    fun moveQsTile(tile: QsTileId, delta: Int) {
        viewModelScope.launch {
            val next = QsTileSpecRegistry.moveTile(uiState.value.activeQsTiles, tile, delta)
            preferencesManager.setQsTileOrderSerialized(QsTileSpecRegistry.serializeTileIds(next))
        }
    }

    fun addQsTile(tile: QsTileId) {
        viewModelScope.launch {
            val next = QsTileSpecRegistry.addTile(uiState.value.activeQsTiles, tile)
            preferencesManager.setQsTileOrderSerialized(QsTileSpecRegistry.serializeTileIds(next))
        }
    }

    fun removeQsTile(tile: QsTileId) {
        viewModelScope.launch {
            val next = QsTileSpecRegistry.removeTile(uiState.value.activeQsTiles, tile)
            preferencesManager.setQsTileOrderSerialized(QsTileSpecRegistry.serializeTileIds(next))
        }
    }

    fun resetQsTiles() {
        viewModelScope.launch {
            preferencesManager.setQsTileOrderSerialized("")
        }
    }

    fun movePanelAction(action: PanelActionId, delta: Int) {
        viewModelScope.launch {
            val next = PanelActionSpecRegistry.moveAction(uiState.value.activePanelActions, action, delta)
            preferencesManager.setPanelActionOrderSerialized(PanelActionSpecRegistry.serializeActionIds(next))
        }
    }

    fun addPanelAction(action: PanelActionId) {
        viewModelScope.launch {
            val next = PanelActionSpecRegistry.addAction(uiState.value.activePanelActions, action)
            preferencesManager.setPanelActionOrderSerialized(PanelActionSpecRegistry.serializeActionIds(next))
        }
    }

    fun removePanelAction(action: PanelActionId) {
        viewModelScope.launch {
            val next = PanelActionSpecRegistry.removeAction(uiState.value.activePanelActions, action)
            preferencesManager.setPanelActionOrderSerialized(PanelActionSpecRegistry.serializeActionIds(next))
        }
    }

    fun resetPanelActions() {
        viewModelScope.launch {
            preferencesManager.setPanelActionOrderSerialized("")
        }
    }

    fun changePanelActionPosition(position: PanelActionBarPosition) {
        viewModelScope.launch {
            preferencesManager.setPanelActionBarPosition(position)
        }
    }

    fun saveQuickNoteFromShade(content: String) {
        viewModelScope.launch {
            homeWidgetDao.saveQuickNote(
                QuickNoteEntity(
                    id = 1,
                    content = content.take(4000),
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun launchPinnedAppFromShade(packageName: String) {
        if (actionController.launchPackage(packageName)) {
            showSystemLogPanel.value = false
            viewModelScope.launch { appLayoutRepository.recordAppLaunch(packageName) }
        }
    }

    fun openLauncherSettingsFromShade() {
        showSystemLogPanel.value = false
        _navigationEvents.trySend(HomeNavigationEvent.OpenSettings)
    }

    fun requestOrOpenShizuku() {
        systemPanelController.requestOrOpenShizuku()
    }

    fun openBrightnessSettings() {
        showSystemLogPanel.value = false
        systemPanelController.openDisplaySettings()
    }

    fun openVolumeSettings() {
        showSystemLogPanel.value = false
        systemPanelController.openVolumeOrSoundSettings()
    }

    fun openPanelSystemSettings() {
        showSystemLogPanel.value = false
        systemPanelController.openSystemSettings()
    }

    fun openPanelSystemQsShade() {
        showSystemLogPanel.value = false
        if (!systemPanelController.openSystemQuickSettingsShade()) {
            systemPanelController.openSystemSettings()
        }
    }

    fun togglePanelAutoBrightness() {
        systemPanelController.toggleAutoBrightness()
        manualControlsOverride.value = systemPanelController.readSnapshot()
    }

    fun setPanelBrightness(fraction: Float) {
        systemPanelController.setSystemBrightness(fraction)
        val current = manualControlsOverride.value ?: systemPanelController.readSnapshot()
        manualControlsOverride.value = current.copy(
            brightnessFraction = fraction.coerceIn(0.02f, 1f),
            autoBrightnessEnabled = false,
        )
    }

    fun openWriteSettingsPermission() {
        systemPanelController.openWriteSettingsPermission()
    }

    fun setPanelVolume(fraction: Float) {
        systemPanelController.setMusicVolume(fraction)
        val current = manualControlsOverride.value ?: systemPanelController.readSnapshot()
        manualControlsOverride.value = current.copy(volumeFraction = fraction.coerceIn(0f, 1f))
    }

    fun setPanelRingVolume(fraction: Float) {
        systemPanelController.setRingVolume(fraction)
        val current = manualControlsOverride.value ?: systemPanelController.readSnapshot()
        manualControlsOverride.value = current.copy(ringVolumeFraction = fraction.coerceIn(0f, 1f))
    }

    fun setPanelNotificationVolume(fraction: Float) {
        systemPanelController.setNotificationVolume(fraction)
        val current = manualControlsOverride.value ?: systemPanelController.readSnapshot()
        manualControlsOverride.value = current.copy(notificationVolumeFraction = fraction.coerceIn(0f, 1f))
    }

    fun setPanelAlarmVolume(fraction: Float) {
        systemPanelController.setAlarmVolume(fraction)
        val current = manualControlsOverride.value ?: systemPanelController.readSnapshot()
        manualControlsOverride.value = current.copy(alarmVolumeFraction = fraction.coerceIn(0f, 1f))
    }

    fun panelMediaPlayPause() {
        mediaControlRepository.playPause()
        panelMediaState.value = mediaControlRepository.readState()
    }

    fun panelMediaPrevious() {
        mediaControlRepository.previous()
        panelMediaState.value = mediaControlRepository.readState()
    }

    fun panelMediaNext() {
        mediaControlRepository.next()
        panelMediaState.value = mediaControlRepository.readState()
    }

    fun panelMediaSeekTo(positionMs: Long) {
        mediaControlRepository.seekTo(positionMs)
        panelMediaState.value = mediaControlRepository.readState()
    }

    fun panelMediaOpenApp() {
        if (mediaControlRepository.openActiveMediaApp()) {
            showSystemLogPanel.value = false
        } else {
            openNotificationListenerSettings()
        }
    }

    fun pulseShadeHaptic(longPress: Boolean) {
        val enabled = uiState.value.shadeVibrationEnabled
        if (longPress) haptics.longPress(enabled) else haptics.tap(enabled)
    }

    fun openHeaderClock() {
        showSystemLogPanel.value = false
        systemPanelController.openClockAlarms()
    }

    fun openHeaderDate() {
        showSystemLogPanel.value = false
        systemPanelController.openCalendarApp()
    }

    fun openHeaderBattery() {
        showSystemLogPanel.value = false
        systemPanelController.openBatteryUsage()
    }

    fun setNotificationFilterTab(tab: NotificationFilterTab) {
        notificationFilterTab.value = tab
    }

    fun togglePinNotificationPackage(packageName: String, appName: String) {
        notificationRepository.togglePinPackage(packageName, appName)
    }

    fun toggleHideNotificationPackage(packageName: String, appName: String) {
        notificationRepository.toggleMutePackage(packageName, appName)
    }

    fun toggleMuteNotificationPackage(packageName: String) {
        notificationRepository.toggleMutePackage(packageName)
    }

    fun clearMutedNotificationPackages() {
        notificationRepository.clearMutedPackages()
    }

    fun deleteNotificationAppRule(packageName: String) {
        notificationRepository.deleteAppRule(packageName)
    }

    fun snoozeNotification(entry: NotificationEntryModel, durationMs: Long) {
        notificationRepository.snoozeNotification(entry, durationMs)
    }

    fun releaseLocalSnooze(key: String) {
        notificationRepository.releaseLocalSnooze(key)
    }

    fun copyNotificationHistoryItem(item: NotificationHistoryEntity) {
        if (notificationRepository.copyHistoryItem(item)) {
            appendLog("COPIED HISTORY: ${item.appName}")
        }
    }

    fun clearNotificationHistory() {
        notificationRepository.clearHistory()
    }

    fun triggerNotificationAction(action: NotificationButtonAction) {
        notificationRepository.triggerActionButton(action)
    }

    fun copyNotificationText(entry: NotificationEntryModel) {
        if (notificationRepository.copyNotificationText(entry)) {
            appendLog("COPIED NOTIFICATION: ${entry.appName}")
        }
    }

    fun openAppNotificationSettings(packageName: String) {
        notificationRepository.openAppNotificationSettings(packageName)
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

    fun dismissGlobalBarHint() {
        dismissedGlobalBarHint.value = true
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
        onTapFeedback(isLongPress = false)
        if (tile.isLocked && appLockArmed.value) {
            appendLog("ITEM LOCKED: ${tile.label} (LONG-PRESS TO UNLOCK)", isError = true)
            return
        }
        when (tile.kind) {
            HomeTileKind.FOLDER -> openFolderId.value = tile.folderId
            HomeTileKind.COMMAND -> viewModelScope.launch {
                commandExecutor.executeTile(
                    tile = tile,
                    host = commandHost,
                    customCommands = customCommandsCache.value,
                    macros = macrosCache.value,
                )
            }
            HomeTileKind.APP -> launchAppWithFocusGuard(tile)
        }
    }

    private fun launchAppWithFocusGuard(tile: HomeTileEntity) {
        viewModelScope.launch {
            launchAppSuspend(tile)
        }
    }

    private suspend fun launchAppSuspend(tile: HomeTileEntity): Boolean {
        val pkg = tile.packageName ?: return false
        val prefs = preferencesManager.preferencesFlow.first()
        if (FocusPolicy.isPackageBlocked(prefs.focusModeEnabled, pkg, prefs.focusBlockedPackages)) {
            focusBlockedPromptTile.value = tile
            appendLog("FOCUS MODE BLOCKED: ${tile.label}", isError = true)
            return false
        }
        return if (actionController.launchPackage(pkg)) {
            appLayoutRepository.recordAppLaunch(pkg)
            appendLog("OPENED: ${tile.label}")
            true
        } else {
            appendLog("APP UNAVAILABLE: ${tile.label}", isError = true)
            false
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

    fun dismissQuickPicker() {
        quickPicker.value = null
    }

    fun onQuickPickerAppSelected(app: InstalledApp) {
        quickPicker.value = null
        onTapFeedback(isLongPress = false)
        launchAppWithFocusGuard(
            HomeTileEntity(
                id = "picker_${app.packageName}",
                kind = HomeTileKind.APP,
                label = app.label,
                packageName = app.packageName,
            ),
        )
    }

    fun onQuickPickerContactSelected(contact: ContactEntry) {
        quickPicker.value = null
        onTapFeedback(isLongPress = false)
        val number = contact.primaryNumber ?: return
        if (contactsRepository.openDialer(number)) {
            appendLog("DIALING ${contact.displayName} ($number)")
        } else {
            appendLog("DIALER UNAVAILABLE FOR ${contact.displayName}", isError = true)
        }
    }

    fun onQuickCommandClick(commandId: String) {
        runCommand(commandId)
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
            runCommand("locate me")
        } else {
            appendLog("LOCATION DENIED // LAUNCHER CONTINUES NORMALLY", isError = true)
        }
    }

    fun onContactsPermissionResult(granted: Boolean) {
        val target = pendingCallTarget
        pendingCallTarget = null
        if (granted) {
            viewModelScope.launch {
                contactsSearchCache.value = contactsRepository.loadContacts()
                if (target != null) {
                    if (target.isEmpty()) {
                        runCommand("call")
                    } else {
                        runCommand("call $target")
                    }
                }
            }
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
                if (target == ConsoleInputTarget.CONSOLE_COMMAND) {
                    consoleInput.value = ""
                }
                if (commandHistory.lastOrNull() != action.suggestion) {
                    commandHistory.add(action.suggestion)
                }
                historyCursor = -1
                runCommand(action.suggestion)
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

    private fun runCommand(rawCommand: String, allowLookup: Boolean = true) {
        viewModelScope.launch {
            commandExecutor.execute(
                rawCommand = rawCommand,
                host = commandHost,
                customCommands = customCommandsCache.value,
                macros = macrosCache.value,
                allowLookup = allowLookup,
            )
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
