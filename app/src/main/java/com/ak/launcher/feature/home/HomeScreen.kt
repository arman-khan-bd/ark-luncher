package com.ak.launcher.feature.home

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.contacts.ContactEntry
import com.ak.launcher.feature.home.boot.BootSequenceOverlay
import com.ak.launcher.feature.home.console.ConsoleHomeLayout
import com.ak.launcher.feature.home.grid.GridHomeLayout
import com.ak.launcher.feature.home.shared.FolderModalOverlay
import com.ak.launcher.feature.home.shared.HomeDockBar
import com.ak.launcher.feature.home.shared.HomeDragController
import com.ak.launcher.feature.home.shared.TileLongPressMenuDialog
import com.ak.launcher.feature.keyboard.CustomKeyboardBar
import com.ak.launcher.feature.notifications.NotificationPanelSheet
import com.ak.launcher.feature.search.UniversalSearchOverlay
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    themeMode: LauncherThemeMode,
    openShadeSignal: Int = 0,
    onOpenAppMenu: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDesignPreview: () -> Unit,
    onOpenKeyboardSetup: () -> Unit,
    onOpenShadeSetup: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dragController = remember { HomeDragController() }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(uiState.focusModeEnabled) {
        while (uiState.focusModeEnabled) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    LaunchedEffect(openShadeSignal) {
        if (openShadeSignal > 0) {
            viewModel.openSystemLogPanel()
        }
    }

    BackHandler(enabled = true) {
        when {
            uiState.showBootOverlay -> viewModel.dismissBootOverlay()
            uiState.showUniversalSearch -> viewModel.closeUniversalSearch()
            uiState.quickPicker != null -> viewModel.dismissQuickPicker()
            uiState.focusBlockedPromptTile != null -> viewModel.dismissFocusBlockedPrompt()
            uiState.showSystemLogPanel -> viewModel.closeSystemLogPanel()
            uiState.longPressedTile != null -> viewModel.dismissLongPressMenu()
            uiState.openFolderId != null -> viewModel.dismissFolderModal()
            uiState.keyboardVisible -> viewModel.setKeyboardVisible(false)
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshDefaultHomeAndApps()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDefaultHomeAndApps()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                HomeNavigationEvent.OpenAppMenu -> onOpenAppMenu()
                HomeNavigationEvent.OpenWidgets -> onOpenWidgets()
                HomeNavigationEvent.OpenContacts -> onOpenContacts()
                HomeNavigationEvent.OpenSettings -> onOpenSettings()
                HomeNavigationEvent.OpenKeyboardSetup -> onOpenKeyboardSetup()
                HomeNavigationEvent.OpenShadeSetup -> onOpenShadeSetup()
                HomeNavigationEvent.RequestDefaultHomeRole -> {
                    val intent = viewModel.createRequestHomeRoleIntent()
                    if (intent != null) runCatching { roleLauncher.launch(intent) }
                }
                HomeNavigationEvent.RequestLocationPermission -> {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ),
                    )
                }
                HomeNavigationEvent.RequestContactsPermission -> {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(uiState.doubleTapAction) {
                detectTapGestures(
                    onDoubleTap = { viewModel.triggerGesture(uiState.doubleTapAction) },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (themeMode == LauncherThemeMode.CONSOLE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(uiState.swipeDownAction, uiState.swipeLeftAction, uiState.swipeRightAction) {
                            var dragY = 0f
                            var triggered = false
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragY = 0f
                                    triggered = false
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    if (triggered) return@detectVerticalDragGestures
                                    dragY += dragAmount
                                    if (dragY > 60f) {
                                        triggered = true
                                        viewModel.triggerGesture(uiState.swipeDownAction)
                                    }
                                },
                            )
                        }
                        .pointerInput(uiState.swipeLeftAction, uiState.swipeRightAction) {
                            var dragX = 0f
                            var triggered = false
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    dragX = 0f
                                    triggered = false
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    if (triggered) return@detectHorizontalDragGestures
                                    dragX += dragAmount
                                    when {
                                        dragX < -85f -> {
                                            triggered = true
                                            viewModel.triggerGesture(uiState.swipeLeftAction)
                                        }
                                        dragX > 85f -> {
                                            triggered = true
                                            viewModel.triggerGesture(uiState.swipeRightAction)
                                        }
                                    }
                                },
                            )
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "AK // ${uiState.themeMode.label.uppercase()}",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.accentColor,
                            modifier = Modifier.clickable { viewModel.openSystemLogPanel() },
                        )
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Universal Search",
                            tint = AkColors.SoftCyan,
                            modifier = Modifier
                                .clickable { viewModel.openUniversalSearch() }
                                .padding(4.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        TextButton(onClick = onOpenWidgets) { Text("WDG") }
                        TextButton(onClick = onOpenKeyboardSetup) { Text("KEY") }
                        TextButton(onClick = onOpenAppMenu) { Text("APPS") }
                        TextButton(onClick = onOpenContacts) { Text("CNT") }
                        TextButton(onClick = onOpenSettings) { Text("SYS") }
                    }
                }
            }

            // Focus Mode compact status strip
            if (uiState.focusModeEnabled) {
                val focusShape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(focusShape)
                        .background(AkColors.NavyTranslucent, focusShape)
                        .border(1.dp, tokens.accentColor, focusShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "FOCUS MODE // ${FocusPolicy.formatElapsed(uiState.focusStartedAtMs, nowMs)}",
                        style = styles.consoleCaption,
                        color = tokens.accentColor,
                    )
                    Text(
                        text = "END FOCUS",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                        modifier = Modifier
                            .border(0.8.dp, AkColors.Line)
                            .clickable { viewModel.toggleFocusMode(false) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            if (uiState.showGlobalBarPermissionHint) {
                val hintShape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(hintShape)
                        .background(AkColors.NavyTranslucent, hintShape)
                        .border(0.9.dp, tokens.accentColor, hintShape)
                        .clickable { onOpenShadeSetup() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SHOW HUD BAR IN EVERY APP -> TAP SETUP",
                        style = styles.consoleCaption,
                        color = AkColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ENABLE",
                            style = styles.consoleCaption,
                            color = tokens.accentColor,
                            modifier = Modifier
                                .clickable { onOpenShadeSetup() }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        Text(
                            text = "X",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                            modifier = Modifier
                                .clickable { viewModel.dismissGlobalBarHint() }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // Theme workspace (swipe down triggers swipeDownAction)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(uiState.swipeDownAction) {
                        var dragY = 0f
                        var triggered = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragY = 0f
                                triggered = false
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (triggered) return@detectVerticalDragGestures
                                dragY += dragAmount
                                if (dragY > 85f && dragController.draggingTile == null) {
                                    triggered = true
                                    viewModel.triggerGesture(uiState.swipeDownAction)
                                }
                            },
                        )
                    },
            ) {
                when (themeMode) {
                    LauncherThemeMode.CONSOLE -> ConsoleHomeLayout(
                        telemetry = uiState.telemetry,
                        isDefaultHome = uiState.isDefaultHome,
                        onRequestDefaultHome = viewModel::requestDefaultHomeRole,
                        searchQuery = uiState.searchQuery,
                        activeInputTarget = uiState.activeInputTarget,
                        onSelectInputTarget = viewModel::selectInputTarget,
                        onClearSearch = viewModel::clearSearchFilter,
                        pages = uiState.pages,
                        currentPage = uiState.currentPage,
                        onPageChanged = viewModel::onPageChanged,
                        torchEnabled = uiState.torchEnabled,
                        appLockArmed = uiState.appLockArmed,
                        pinnedApps = uiState.pinnedApps,
                        dragController = dragController,
                        onTileTap = viewModel::onTileTap,
                        onTileLongPress = viewModel::onTileLongPress,
                        onTileDrop = viewModel::onTileDrop,
                        onLaunchPinnedApp = viewModel::launchPinnedApp,
                        consoleInput = uiState.consoleInput,
                        consoleLog = uiState.consoleLog,
                        modifier = Modifier.fillMaxSize(),
                    )
                    LauncherThemeMode.GRID -> GridHomeLayout(
                        telemetry = uiState.telemetry,
                        isDefaultHome = uiState.isDefaultHome,
                        gridColumns = uiState.gridColumns,
                        pages = uiState.pages,
                        currentPage = uiState.currentPage,
                        onPageChanged = viewModel::onPageChanged,
                        torchEnabled = uiState.torchEnabled,
                        appLockArmed = uiState.appLockArmed,
                        dragController = dragController,
                        onTileTap = viewModel::onTileTap,
                        onTileLongPress = viewModel::onTileLongPress,
                        onTileDrop = viewModel::onTileDrop,
                        consoleInput = uiState.consoleInput,
                        consoleLog = uiState.consoleLog,
                        onFocusConsoleInput = { viewModel.selectInputTarget(ConsoleInputTarget.CONSOLE_COMMAND) },
                        onOpenApps = onOpenAppMenu,
                        onOpenKeyboardSetup = onOpenKeyboardSetup,
                        onOpenSettings = onOpenSettings,
                        onRequestDefaultHome = viewModel::requestDefaultHomeRole,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Shared persistent Dock across both Console & Grid themes (configurable swipe up/left/right)
            HomeDockBar(
                dockTiles = uiState.dockTiles,
                torchEnabled = uiState.torchEnabled,
                appLockArmed = uiState.appLockArmed,
                dragController = dragController,
                onTileTap = viewModel::onTileTap,
                onTileLongPress = viewModel::onTileLongPress,
                onTileDrop = viewModel::onTileDrop,
                modifier = Modifier
                    .pointerInput(uiState.swipeUpAction) {
                        var dragY = 0f
                        var triggered = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragY = 0f
                                triggered = false
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (triggered) return@detectVerticalDragGestures
                                dragY += dragAmount
                                if (dragY < -70f && dragController.draggingTile == null) {
                                    triggered = true
                                    viewModel.triggerGesture(uiState.swipeUpAction)
                                }
                            },
                        )
                    }
                    .pointerInput(uiState.swipeLeftAction, uiState.swipeRightAction) {
                        var dragX = 0f
                        var triggered = false
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragX = 0f
                                triggered = false
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                if (triggered) return@detectHorizontalDragGestures
                                dragX += dragAmount
                                if (dragController.draggingTile == null) {
                                    when {
                                        dragX < -85f -> {
                                            triggered = true
                                            viewModel.triggerGesture(uiState.swipeLeftAction)
                                        }
                                        dragX > 85f -> {
                                            triggered = true
                                            viewModel.triggerGesture(uiState.swipeRightAction)
                                        }
                                    }
                                }
                            },
                        )
                    },
            )

            if (uiState.showAccessibilityPrompt) {
                val promptShape = NotchedCornerShape(topStartCut = 6.dp, bottomEndCut = 6.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(promptShape)
                        .background(AkColors.NavyTranslucent, promptShape)
                        .border(1.dp, AkColors.Red, promptShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.accessibilityPromptMessage,
                        style = styles.consoleCaption,
                        color = AkColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ENABLE",
                            style = styles.consoleCaption,
                            color = tokens.accentColor,
                            modifier = Modifier
                                .clickable(onClick = viewModel::openAccessibilitySettings)
                                .padding(4.dp),
                        )
                        Text(
                            text = "DISMISS",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                            modifier = Modifier
                                .clickable(onClick = viewModel::dismissAccessibilityPrompt)
                                .padding(4.dp),
                        )
                    }
                }
            }

            // Bottom keyboard
            if (uiState.customKeyboardEnabled) {
                AnimatedVisibility(
                    visible = uiState.keyboardVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    var dragDelta = 0f
                                    var triggered = false
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            dragDelta = 0f
                                            triggered = false
                                        },
                                        onVerticalDrag = { _, dragAmount ->
                                            if (triggered) return@detectVerticalDragGestures
                                            dragDelta += dragAmount
                                            if (dragDelta > 48f) {
                                                triggered = true
                                                viewModel.setKeyboardVisible(false)
                                            }
                                        },
                                    )
                                }
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(3.dp)
                                    .background(AkColors.Line),
                            )
                        }

                        CustomKeyboardBar(
                            state = uiState.keyboardState,
                            onAction = viewModel::onKeyboardAction,
                            onHeightChange = viewModel::onKeyboardHeightChange,
                            onVibrationToggle = viewModel::onVibrationToggle,
                            onTapFeedback = viewModel::onTapFeedback,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (!uiState.keyboardVisible) {
                    val pillShape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(pillShape)
                            .background(AkColors.PanelTranslucent, pillShape)
                            .border(0.9.dp, AkColors.Line, pillShape)
                            .pointerInput(Unit) {
                                var dragDelta = 0f
                                var triggered = false
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        dragDelta = 0f
                                        triggered = false
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        if (triggered) return@detectVerticalDragGestures
                                        dragDelta += dragAmount
                                        if (dragDelta < -36f) {
                                            triggered = true
                                            viewModel.setKeyboardVisible(true)
                                        }
                                    },
                                )
                            }
                            .clickable { viewModel.setKeyboardVisible(true) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "^ SWIPE UP OR TAP FOR KEYBOARD",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                    }
                }
            }
        }

        // Floating drag-and-drop ghost preview
        val dragging = dragController.draggingTile
        if (dragging != null) {
            val ghostShape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (dragController.pointerRootOffset.x - 110f).roundToInt(),
                            (dragController.pointerRootOffset.y - 60f).roundToInt(),
                        )
                    }
                    .akActiveGlow(active = tokens.glowEnabled, color = tokens.accentColor, cornerCut = 8.dp)
                    .background(AkColors.NavyTranslucent, ghostShape)
                    .border(1.2.dp, tokens.accentColor, ghostShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = dragging.label.uppercase(),
                    style = styles.consoleCaption,
                    color = tokens.accentColor,
                )
            }
        }

        // Folder modal overlay
        val activeFolderId = uiState.openFolderId
        val activeFolder = uiState.folders.firstOrNull { it.folderId == activeFolderId }
        if (activeFolder != null) {
            val children = uiState.allTiles
                .filter { it.folderId == activeFolder.folderId }
                .sortedBy { it.positionOrder }
            FolderModalOverlay(
                folder = activeFolder,
                children = children,
                torchEnabled = uiState.torchEnabled,
                appLockArmed = uiState.appLockArmed,
                onDismiss = viewModel::dismissFolderModal,
                onTileTap = { tile ->
                    viewModel.dismissFolderModal()
                    viewModel.onTileTap(tile)
                },
                onTileLongPress = { tile ->
                    viewModel.onTileLongPress(tile)
                },
                onRenameFolder = viewModel::renameOpenFolder,
                onDissolveFolder = viewModel::dissolveOpenFolder,
            )
        }

        // Long-press action menu overlay
        val pressedTile = uiState.longPressedTile
        if (pressedTile != null) {
            TileLongPressMenuDialog(
                tile = pressedTile,
                pageCount = uiState.pages.size,
                folders = uiState.folders,
                onDismiss = viewModel::dismissLongPressMenu,
                onOpen = {
                    viewModel.dismissLongPressMenu()
                    viewModel.onTileTap(pressedTile)
                },
                onMoveToDock = { viewModel.moveTileToDock(pressedTile) },
                onMoveToPage = { page -> viewModel.moveTileToPage(pressedTile, page) },
                onCreateFolder = { viewModel.createFolderForTile(pressedTile) },
                onMoveOutOfFolder = { viewModel.moveTileOutOfFolder(pressedTile) },
                onToggleLock = { viewModel.toggleTileLock(pressedTile) },
                onAppInfo = { viewModel.openTileAppInfo(pressedTile) },
                onRemoveFromHome = { viewModel.removeTileFromHome(pressedTile) },
                onUninstallApp = { viewModel.requestTileUninstall(pressedTile) },
            )
        }

        // Focus Mode distraction block modal
        uiState.focusBlockedPromptTile?.let { blockedTile ->
            FocusBlockedAppModal(
                tile = blockedTile,
                onDismiss = viewModel::dismissFocusBlockedPrompt,
                onOverrideOpen = viewModel::overrideFocusAndLaunch,
                onEndFocusAndOpen = viewModel::endFocusAndLaunch,
            )
        }

        // Universal Search Overlay
        if (uiState.showUniversalSearch) {
            UniversalSearchOverlay(
                query = uiState.universalSearchQuery,
                results = uiState.universalSearchResults,
                onQueryChange = viewModel::onUniversalSearchQueryChange,
                onSelectResult = viewModel::onUniversalSearchResultSelected,
                onDismiss = viewModel::closeUniversalSearch,
            )
        }

        // Single-tap Command Quick Picker for bare `open` / `call` commands
        uiState.quickPicker?.let { picker ->
            CommandQuickPickerModal(
                picker = picker,
                onSelectApp = viewModel::onQuickPickerAppSelected,
                onSelectContact = viewModel::onQuickPickerContactSelected,
                onDismiss = viewModel::dismissQuickPicker,
            )
        }

        // Pull-down "System log" notification & quick-controls panel
        AnimatedVisibility(
            visible = uiState.showSystemLogPanel,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            val baseTokens = LocalAkHudTokens.current
            val customAccent = uiState.shadeAccentPreset
            val shadeTokens = if (customAccent != null) {
                baseTokens.copy(accentColor = Color(customAccent.colorHex))
            } else {
                baseTokens
            }
            CompositionLocalProvider(LocalAkHudTokens provides shadeTokens) {
                NotificationPanelSheet(
                    telemetry = uiState.telemetry,
                    listenerAccessEnabled = uiState.notificationAccessEnabled,
                    groups = uiState.notificationGroups,
                    silentGroups = uiState.silentNotificationGroups,
                    snoozedEntries = uiState.snoozedNotificationEntries,
                    historyEntries = uiState.notificationHistoryEntries,
                    appRules = uiState.notificationAppRules,
                    filterTab = uiState.notificationFilterTab,
                    mutedPackages = uiState.mutedNotificationPackages,
                    summary = uiState.notificationSummary,
                    torchEnabled = uiState.torchEnabled,
                    controlsSnapshot = uiState.systemControls,
                    activeQsTiles = uiState.activeQsTiles,
                    activePanelActions = uiState.activePanelActions,
                    panelActionBarPosition = uiState.panelActionBarPosition,
                    qsColumns = uiState.shadeQsColumns,
                    shadeTransparencyPercent = uiState.shadeTransparencyPercent,
                    mediaState = uiState.panelMediaState,
                    quickNoteText = uiState.shadeQuickNoteText,
                    pinnedApps = uiState.pinnedApps,
                    showSliders = uiState.notificationPanelShowSliders,
                    globalOverlayConnected = uiState.globalShadeConnected,
                    onClose = viewModel::closeSystemLogPanel,
                    onHapticPulse = viewModel::pulseShadeHaptic,
                    onOpenShadeSetup = viewModel::openShadeSetup,
                    onOpenLauncherSettings = viewModel::openLauncherSettingsFromShade,
                    onOpenSystemPanel = viewModel::openPanelSystemNotificationShade,
                    onHeaderClockClick = viewModel::openHeaderClock,
                    onHeaderDateClick = viewModel::openHeaderDate,
                    onHeaderBatteryClick = viewModel::openHeaderBattery,
                    onQsTileTap = viewModel::onQsTileTap,
                    onQsTileLongPress = viewModel::onQsTileLongPress,
                    onMoveQsTile = viewModel::moveQsTile,
                    onAddQsTile = viewModel::addQsTile,
                    onRemoveQsTile = viewModel::removeQsTile,
                    onResetQsTiles = viewModel::resetQsTiles,
                    onMovePanelAction = viewModel::movePanelAction,
                    onAddPanelAction = viewModel::addPanelAction,
                    onRemovePanelAction = viewModel::removePanelAction,
                    onResetPanelActions = viewModel::resetPanelActions,
                    onChangePanelActionPosition = viewModel::changePanelActionPosition,
                    onSaveQuickNote = viewModel::saveQuickNoteFromShade,
                    onLaunchPinnedApp = viewModel::launchPinnedAppFromShade,
                    onRequestOrOpenShizuku = viewModel::requestOrOpenShizuku,
                    onToggleAutoBrightness = viewModel::togglePanelAutoBrightness,
                    onOpenSystemSettings = viewModel::openPanelSystemSettings,
                    onOpenSystemQsShade = viewModel::openPanelSystemQsShade,
                    onBrightnessChange = viewModel::setPanelBrightness,
                    onBrightnessLongPress = viewModel::openBrightnessSettings,
                    onGrantWriteSettings = viewModel::openWriteSettingsPermission,
                    onVolumeChange = viewModel::setPanelVolume,
                    onVolumeLongPress = viewModel::openVolumeSettings,
                    onRingVolumeChange = viewModel::setPanelRingVolume,
                    onNotificationVolumeChange = viewModel::setPanelNotificationVolume,
                    onAlarmVolumeChange = viewModel::setPanelAlarmVolume,
                    onMediaPrev = viewModel::panelMediaPrevious,
                    onMediaPlayPause = viewModel::panelMediaPlayPause,
                    onMediaNext = viewModel::panelMediaNext,
                    onMediaSeekTo = viewModel::panelMediaSeekTo,
                    onMediaOpenApp = viewModel::panelMediaOpenApp,
                    onSelectFilterTab = viewModel::setNotificationFilterTab,
                    onTogglePinPackage = viewModel::togglePinNotificationPackage,
                    onToggleHidePackage = viewModel::toggleHideNotificationPackage,
                    onToggleMutePackage = viewModel::toggleMuteNotificationPackage,
                    onClearMutedPackages = viewModel::clearMutedNotificationPackages,
                    onDeleteAppRule = viewModel::deleteNotificationAppRule,
                    onSnoozeNotification = viewModel::snoozeNotification,
                    onReleaseLocalSnooze = viewModel::releaseLocalSnooze,
                    onCopyHistoryItem = viewModel::copyNotificationHistoryItem,
                    onClearHistory = viewModel::clearNotificationHistory,
                    onOpenAppNotificationSettings = viewModel::openAppNotificationSettings,
                    onTriggerNotificationAction = viewModel::triggerNotificationAction,
                    onCopyNotificationText = viewModel::copyNotificationText,
                    onOpenListenerSettings = viewModel::openNotificationListenerSettings,
                    onOpenNotification = viewModel::openNotification,
                    onDismissNotification = viewModel::dismissNotification,
                    onClearAll = viewModel::clearAllNotifications,
                    onInlineReply = viewModel::sendInlineReply,
                )
            }
        }

        // Skippable boot animation on cold launch
        BootSequenceOverlay(
            visible = uiState.showBootOverlay,
            onSkipOrComplete = viewModel::dismissBootOverlay,
        )
    }
}

@Composable
private fun CommandQuickPickerModal(
    picker: CommandQuickPicker,
    onSelectApp: (InstalledApp) -> Unit,
    onSelectContact: (ContactEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var activeFilter by remember(picker) { mutableStateOf<String?>(null) }

    val letters: List<String> = when (picker) {
        is CommandQuickPicker.AppPicker -> picker.apps
            .mapNotNull { it.label.trim().firstOrNull()?.uppercaseChar()?.toString() }
            .distinct()
            .sorted()
        is CommandQuickPicker.ContactPicker -> {
            val base = picker.contacts
                .mapNotNull { it.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() }
                .distinct()
                .sorted()
            if (picker.contacts.any { it.isFavorite }) listOf("★") + base else base
        }
    }

    val filteredApps = if (picker is CommandQuickPicker.AppPicker) {
        picker.apps.filter { app ->
            activeFilter == null ||
                app.label.trim().firstOrNull()?.uppercaseChar()?.toString() == activeFilter
        }
    } else {
        emptyList()
    }

    val filteredContacts = if (picker is CommandQuickPicker.ContactPicker) {
        picker.contacts.filter { contact ->
            when (activeFilter) {
                null -> true
                "★" -> contact.isFavorite
                else -> contact.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() == activeFilter
            }
        }
    } else {
        emptyList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.82f))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = if (picker is CommandQuickPicker.AppPicker) "OPEN APP" else "CALL CONTACT",
                statusTag = if (picker is CommandQuickPicker.AppPicker) {
                    "${filteredApps.size} APPS"
                } else {
                    "${filteredContacts.size} CONTACTS"
                },
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )

            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (picker is CommandQuickPicker.AppPicker) {
                            "TAP ANY APP TO LAUNCH IMMEDIATELY"
                        } else {
                            "TAP ANY CONTACT TO OPEN DIALER"
                        },
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )

                    if (letters.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val allSelected = activeFilter == null
                            Text(
                                text = "ALL",
                                style = styles.consoleCaption,
                                color = if (allSelected) AkColors.Cyan else AkColors.TextMuted,
                                modifier = Modifier
                                    .border(
                                        0.8.dp,
                                        if (allSelected) AkColors.Cyan else AkColors.Line,
                                        NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp),
                                    )
                                    .background(if (allSelected) AkColors.NavyTranslucent else AkColors.PanelTranslucent)
                                    .clickable { activeFilter = null }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                            letters.forEach { letter ->
                                val selected = activeFilter == letter
                                Text(
                                    text = letter,
                                    style = styles.consoleCaption,
                                    color = if (selected) AkColors.Cyan else AkColors.Text,
                                    modifier = Modifier
                                        .border(
                                            0.8.dp,
                                            if (selected) AkColors.Cyan else AkColors.Line,
                                            NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp),
                                        )
                                        .background(if (selected) AkColors.NavyTranslucent else AkColors.PanelTranslucent)
                                        .clickable { activeFilter = if (selected) null else letter }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        when (picker) {
                            is CommandQuickPicker.AppPicker -> {
                                items(filteredApps, key = { it.packageName }) { app ->
                                    AkCommandRow(
                                        command = app.label,
                                        prefix = "APP",
                                        metaTag = app.category.label,
                                        leadingIcon = Icons.AutoMirrored.Outlined.Launch,
                                        onClick = { onSelectApp(app) },
                                    )
                                }
                            }
                            is CommandQuickPicker.ContactPicker -> {
                                items(filteredContacts, key = { it.id }) { contact ->
                                    AkCommandRow(
                                        command = contact.displayName,
                                        prefix = if (contact.isFavorite) "★" else "TEL",
                                        metaTag = contact.primaryNumber.orEmpty(),
                                        leadingIcon = Icons.Outlined.Call,
                                        onClick = { onSelectContact(contact) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusBlockedAppModal(
    tile: HomeTileEntity,
    onDismiss: () -> Unit,
    onOverrideOpen: () -> Unit,
    onEndFocusAndOpen: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.80f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "FOCUS GUARD",
                statusTag = "PAUSED",
                isLockedOrRisky = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )
            AkFramedPanel(modifier = Modifier.fillMaxWidth(), isLockedOrRisky = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "'${tile.label}' is paused while Focus Mode is active.",
                        style = styles.consoleLine,
                        color = AkColors.Text,
                    )
                    AkCommandRow(
                        command = "Stay Focused (Cancel)",
                        leadingIcon = Icons.Outlined.Lock,
                        active = true,
                        onClick = onDismiss,
                    )
                    AkCommandRow(
                        command = "Open Once (Override)",
                        isLockedOrRisky = true,
                        onClick = onOverrideOpen,
                    )
                    AkCommandRow(
                        command = "End Focus Mode & Open",
                        onClick = onEndFocusAndOpen,
                    )
                }
            }
        }
    }
}
