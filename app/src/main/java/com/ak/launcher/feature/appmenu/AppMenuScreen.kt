package com.ak.launcher.feature.appmenu

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import kotlinx.coroutines.launch

private val CyanHologramColorMatrix = ColorMatrix(
    floatArrayOf(
        0.05f, 0.05f, 0.05f, 0f, 0f,
        0.28f, 0.48f, 0.16f, 0f, 15f,
        0.32f, 0.56f, 0.22f, 0f, 30f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

private val AzIndexLetters = listOf("#") + ('A'..'Z').map { it.toString() }

@Composable
fun AppMenuScreen(
    onBack: () -> Unit,
    viewModel: AppMenuViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val styles = LocalAkTextStyles.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var activeRailLetter by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshApps()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.lockHiddenApps()
        }
    }

    fun jumpToLetter(letter: String) {
        activeRailLetter = letter
        val idx = viewModel.indexForLetter(letter, uiState.visibleApps)
        if (idx >= 0) {
            scope.launch {
                if (uiState.isTileView) {
                    gridState.scrollToItem(idx)
                } else {
                    listState.scrollToItem(idx)
                }
            }
        }
    }

    fun requestHiddenUnlock() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            viewModel.onHiddenAuthFailure("Biometric host unavailable")
            return
        }
        BiometricLockHelper.authenticateForHiddenApps(
            activity = activity,
            onSuccess = { viewModel.unlockHiddenAppsSuccess() },
            onFailureOrCancel = { msg -> viewModel.onHiddenAuthFailure(msg) },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Title bar (swipe down to close)
            Box(
                modifier = Modifier.pointerInput(Unit) {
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
                            if (dragY > 85f) {
                                triggered = true
                                onBack()
                            }
                        },
                    )
                },
            ) {
                AkWindowTitleBar(
                    title = "AK // APP MATRIX",
                    statusTag = "${uiState.visibleApps.size} APPS",
                    active = true,
                    trailingActionIcon = Icons.Outlined.Close,
                    onTrailingAction = onBack,
                )
            }

            // Search on top + View & Icon Tint toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AkSearchBox(
                    query = uiState.searchQuery,
                    onQueryChange = viewModel::onSearchQueryChange,
                    placeholder = "SEARCH // APP OR PACKAGE",
                    modifier = Modifier.weight(1f),
                )
                ModeToggleChip(
                    label = if (uiState.isTileView) "TILE" else "LIST",
                    icon = if (uiState.isTileView) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.List,
                    active = true,
                    onClick = viewModel::toggleViewMode,
                )
                ModeToggleChip(
                    label = if (uiState.cyanTintedIcons) "CYAN" else "ORIG",
                    icon = Icons.Outlined.Palette,
                    active = uiState.cyanTintedIcons,
                    onClick = viewModel::toggleCyanTintedIcons,
                )
            }

            // Categories & Fingerprint-locked Hidden Apps chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppCategory.entries.forEach { category ->
                    val isHiddenTab = category == AppCategory.HIDDEN
                    val selected = uiState.selectedCategory == category
                    val shape = NotchedCornerShape(5.dp, 0.dp, 5.dp, 0.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .background(if (selected) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
                            .border(
                                width = 0.9.dp,
                                color = when {
                                    isHiddenTab && selected -> AkColors.Red
                                    selected -> AkColors.Cyan
                                    else -> AkColors.Line
                                },
                                shape = shape,
                            )
                            .clickable {
                                if (isHiddenTab && !uiState.hiddenUnlocked) {
                                    requestHiddenUnlock()
                                } else {
                                    viewModel.selectCategory(category)
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isHiddenTab) {
                            Icon(
                                imageVector = if (uiState.hiddenUnlocked) Icons.Outlined.Lock else Icons.Outlined.Fingerprint,
                                contentDescription = null,
                                tint = if (selected) AkColors.Red else AkColors.SoftCyan,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Text(
                            text = category.label,
                            style = styles.consoleCaption,
                            color = when {
                                isHiddenTab && selected -> AkColors.Red
                                selected -> AkColors.Cyan
                                else -> AkColors.SoftCyan
                            },
                        )
                    }
                }
            }

            // Optional biometric status notice
            uiState.authNotice?.let { notice ->
                AkFramedPanel(
                    modifier = Modifier.fillMaxWidth(),
                    isLockedOrRisky = true,
                    contentPadding = 8.dp,
                ) {
                    Text(
                        text = "BIOMETRIC // $notice",
                        style = styles.consoleCaption,
                        color = AkColors.Red,
                    )
                }
            }

            // Recent Apps strip (real Room launch stats)
            if (uiState.selectedCategory == AppCategory.ALL &&
                uiState.searchQuery.isEmpty() &&
                uiState.recentApps.isNotEmpty()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RECENT APPS",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                    ) {
                        items(uiState.recentApps, key = { "rec_${it.packageName}" }) { app ->
                            AppTileItem(
                                app = app,
                                cyanTint = uiState.cyanTintedIcons,
                                width = 74.dp,
                                onTap = { viewModel.launchApp(app) },
                                onLongPress = { viewModel.openAppMenu(app) },
                            )
                        }
                    }
                }
            }

            // Main List / Tile Grid + A-Z Rail
            val presentLetters = remember(uiState.visibleApps) {
                viewModel.availableLetters(uiState.visibleApps)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    if (uiState.visibleApps.isEmpty()) {
                        AkFramedPanel(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (uiState.selectedCategory == AppCategory.HIDDEN) {
                                        "NO HIDDEN APPS"
                                    } else {
                                        "NO MATCHING APPS"
                                    },
                                    style = styles.consoleLine,
                                    color = AkColors.TextMuted,
                                )
                            }
                        }
                    } else if (uiState.isTileView) {
                        AppGridSection(
                            apps = uiState.visibleApps,
                            columns = uiState.gridColumns,
                            cyanTint = uiState.cyanTintedIcons,
                            gridState = gridState,
                            onTap = viewModel::launchApp,
                            onLongPress = viewModel::openAppMenu,
                        )
                    } else {
                        AppListSection(
                            apps = uiState.visibleApps,
                            cyanTint = uiState.cyanTintedIcons,
                            listState = listState,
                            onTap = viewModel::launchApp,
                            onLongPress = viewModel::openAppMenu,
                        )
                    }

                    // Active A-Z drag indicator reticle
                    activeRailLetter?.let { letter ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 12.dp)
                                .size(48.dp)
                                .akActiveGlow(active = true, color = AkColors.Cyan, cornerCut = 8.dp)
                                .background(
                                    AkColors.NavyTranslucent,
                                    NotchedCornerShape(8.dp, 0.dp, 8.dp, 0.dp),
                                )
                                .border(
                                    1.2.dp,
                                    AkColors.Cyan,
                                    NotchedCornerShape(8.dp, 0.dp, 8.dp, 0.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = letter,
                                style = styles.hudNumberMedium,
                                color = AkColors.Cyan,
                            )
                        }
                    }
                }

                // A-Z Rail
                AzIndexRail(
                    availableLetters = presentLetters,
                    activeLetter = activeRailLetter,
                    onLetterSelected = ::jumpToLetter,
                    onRelease = { activeRailLetter = null },
                )
            }
        }

        // Long-press App Menu & Shortcuts Modal
        uiState.selectedAppForMenu?.let { app ->
            AppActionsModal(
                app = app,
                isHidden = app.packageName in uiState.hiddenPackages,
                isPinned = app.packageName in uiState.pinnedPackages,
                shortcutsResult = uiState.shortcutsResult,
                onDismiss = viewModel::closeAppMenu,
                onLaunch = {
                    viewModel.closeAppMenu()
                    viewModel.launchApp(app)
                },
                onLaunchShortcut = viewModel::launchShortcut,
                onAddToHome = { viewModel.addToHome(app) },
                onTogglePin = { viewModel.togglePinFavorite(app) },
                onToggleHide = { viewModel.toggleHideApp(app) },
                onAppInfo = { viewModel.openAppInfo(app) },
                onUninstall = { viewModel.uninstallApp(app) },
            )
        }
    }
}

@Composable
private fun AppGridSection(
    apps: List<InstalledApp>,
    columns: Int,
    cyanTint: Boolean,
    gridState: LazyGridState,
    onTap: (InstalledApp) -> Unit,
    onLongPress: (InstalledApp) -> Unit,
) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns.coerceIn(3, 5)),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(apps, key = { it.packageName }) { app ->
            AppTileItem(
                app = app,
                cyanTint = cyanTint,
                onTap = { onTap(app) },
                onLongPress = { onLongPress(app) },
            )
        }
    }
}

@Composable
private fun AppListSection(
    apps: List<InstalledApp>,
    cyanTint: Boolean,
    listState: LazyListState,
    onTap: (InstalledApp) -> Unit,
    onLongPress: (InstalledApp) -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(apps, key = { it.packageName }) { app ->
            AppListRow(
                app = app,
                cyanTint = cyanTint,
                onTap = { onTap(app) },
                onLongPress = { onLongPress(app) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTileItem(
    app: InstalledApp,
    cyanTint: Boolean,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)
    val sizedModifier = if (width != null) modifier.width(width) else modifier.fillMaxWidth()

    Column(
        modifier = sizedModifier
            .clip(shape)
            .background(AkColors.PanelTranslucent, shape)
            .border(0.9.dp, AkColors.Line, shape)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress,
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppIconGraphic(app = app, cyanTint = cyanTint, size = 34.dp)
        Text(
            text = app.label,
            style = styles.menuItem.copy(fontSize = 11.sp, lineHeight = 13.sp),
            color = AkColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(
    app: InstalledApp,
    cyanTint: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AkColors.PanelTranslucent, shape)
            .border(0.9.dp, AkColors.Line, shape)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppIconGraphic(app = app, cyanTint = cyanTint, size = 30.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = styles.menuItem,
                color = AkColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${app.category.label} // ${app.packageName}",
                style = styles.consoleCaption.copy(fontSize = 10.sp),
                color = AkColors.SoftCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Outlined.MoreVert,
            contentDescription = "App actions",
            tint = AkColors.SoftCyan,
            modifier = Modifier
                .size(18.dp)
                .clickable(onClick = onLongPress),
        )
    }
}

@Composable
private fun AppIconGraphic(
    app: InstalledApp,
    cyanTint: Boolean,
    size: Dp,
) {
    val bitmap = app.icon
    if (bitmap != null && bitmap.width > 1 && bitmap.height > 1) {
        Image(
            bitmap = bitmap,
            contentDescription = app.label,
            colorFilter = if (cyanTint) ColorFilter.colorMatrix(CyanHologramColorMatrix) else null,
            modifier = Modifier.size(size),
        )
    } else {
        Icon(
            imageVector = Icons.Outlined.Apps,
            contentDescription = app.label,
            tint = if (cyanTint) AkColors.Cyan else AkColors.SoftCyan,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
private fun ModeToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (active) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
            .border(1.dp, if (active) AkColors.Cyan else AkColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) AkColors.Cyan else AkColors.SoftCyan,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = styles.consoleCaption,
            color = if (active) AkColors.Cyan else AkColors.SoftCyan,
        )
    }
}

@Composable
private fun AzIndexRail(
    availableLetters: Set<String>,
    activeLetter: String?,
    onLetterSelected: (String) -> Unit,
    onRelease: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var railHeightPx by remember { mutableStateOf(1) }

    fun letterAtY(y: Float): String {
        val fraction = (y / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
        val idx = (fraction * AzIndexLetters.size).toInt().coerceIn(0, AzIndexLetters.lastIndex)
        return AzIndexLetters[idx]
    }

    Column(
        modifier = Modifier
            .width(26.dp)
            .fillMaxHeight()
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(availableLetters) {
                detectVerticalDragGestures(
                    onDragStart = { offset -> onLetterSelected(letterAtY(offset.y)) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        onLetterSelected(letterAtY(change.position.y))
                    },
                    onDragEnd = onRelease,
                    onDragCancel = onRelease,
                )
            }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        AzIndexLetters.forEach { letter ->
            val hasApps = letter in availableLetters
            val isActive = letter == activeLetter
            Text(
                text = letter,
                style = styles.consoleCaption.copy(fontSize = 9.sp, lineHeight = 10.sp),
                color = when {
                    isActive -> AkColors.Cyan
                    hasApps -> AkColors.SoftCyan
                    else -> AkColors.LineSubtle
                },
                modifier = Modifier.clickable(enabled = hasApps) {
                    onLetterSelected(letter)
                    onRelease()
                },
            )
        }
    }
}

@Composable
private fun AppActionsModal(
    app: InstalledApp,
    isHidden: Boolean,
    isPinned: Boolean,
    shortcutsResult: ShortcutsLoadResult?,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onAddToHome: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val styles = LocalAkTextStyles.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.74f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = app.label,
                statusTag = app.category.label,
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )

            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                active = true,
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Real App Shortcuts from LauncherApps
                    Text(
                        text = "APP SHORTCUTS",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    when (shortcutsResult) {
                        null -> Text(
                            text = "Loading shortcuts...",
                            style = styles.consoleCaption,
                            color = AkColors.TextMuted,
                        )
                        ShortcutsLoadResult.RequiresDefaultHome -> Text(
                            text = "Set ak luncher as default Home to access app shortcuts",
                            style = styles.consoleCaption,
                            color = AkColors.TextMuted,
                        )
                        ShortcutsLoadResult.UnsupportedApiLevel -> Text(
                            text = "App shortcuts require Android 7.1 or newer",
                            style = styles.consoleCaption,
                            color = AkColors.TextMuted,
                        )
                        is ShortcutsLoadResult.Loaded -> {
                            if (shortcutsResult.shortcuts.isEmpty()) {
                                Text(
                                    text = "No dynamic or manifest shortcuts exposed",
                                    style = styles.consoleCaption,
                                    color = AkColors.TextMuted,
                                )
                            } else {
                                shortcutsResult.shortcuts.take(5).forEach { shortcut ->
                                    AkCommandRow(
                                        command = shortcut.label,
                                        metaTag = "SHORTCUT",
                                        leadingIcon = Icons.AutoMirrored.Outlined.Launch,
                                        active = true,
                                        onClick = { onLaunchShortcut(shortcut) },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    AkCommandRow(
                        command = "Launch App",
                        leadingIcon = Icons.AutoMirrored.Outlined.Launch,
                        active = true,
                        onClick = onLaunch,
                    )
                    AkCommandRow(
                        command = "Add to Home",
                        leadingIcon = Icons.Outlined.AddToHomeScreen,
                        onClick = onAddToHome,
                    )
                    AkCommandRow(
                        command = if (isPinned) "Remove from Favorites" else "Pin to Favorites",
                        leadingIcon = Icons.Outlined.Star,
                        active = isPinned,
                        onClick = onTogglePin,
                    )
                    AkCommandRow(
                        command = if (isHidden) "Unhide App" else "Hide App (Fingerprint Vault)",
                        leadingIcon = Icons.Outlined.VisibilityOff,
                        isLockedOrRisky = !isHidden,
                        onClick = onToggleHide,
                    )
                    AkCommandRow(
                        command = "App Info",
                        leadingIcon = Icons.Outlined.Info,
                        onClick = onAppInfo,
                    )
                    AkCommandRow(
                        command = "Uninstall",
                        leadingIcon = Icons.Outlined.DeleteSweep,
                        isLockedOrRisky = true,
                        onClick = onUninstall,
                    )
                }
            }
        }
    }
}
