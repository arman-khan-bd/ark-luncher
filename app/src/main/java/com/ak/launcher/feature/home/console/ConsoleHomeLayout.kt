package com.ak.launcher.feature.home.console

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.feature.home.ConsoleInputTarget
import com.ak.launcher.feature.home.ConsoleLogLine
import com.ak.launcher.feature.home.shared.HomeDragController
import com.ak.launcher.feature.home.shared.HomeDropTarget
import com.ak.launcher.feature.home.shared.TileVisuals
import com.ak.launcher.feature.home.shared.homeTileGestures
import kotlinx.coroutines.launch

/**
 * Full Console theme layout:
 * 1. Telemetry Dashboard
 * 2. Info Strip
 * 3. Split panel: Left (non-IME Search + swipeable command/app/folder pages + Favorites), Right (Live console log)
 */
@Composable
fun ConsoleHomeLayout(
    telemetry: DeviceTelemetry,
    isDefaultHome: Boolean,
    onRequestDefaultHome: () -> Unit,
    searchQuery: String,
    activeInputTarget: ConsoleInputTarget,
    onSelectInputTarget: (ConsoleInputTarget) -> Unit,
    onClearSearch: () -> Unit,
    pages: List<List<HomeTileEntity>>,
    currentPage: Int,
    onPageChanged: (Int) -> Unit,
    torchEnabled: Boolean,
    appLockArmed: Boolean,
    pinnedApps: List<PinnedAppEntity>,
    dragController: HomeDragController,
    onTileTap: (HomeTileEntity) -> Unit,
    onTileLongPress: (HomeTileEntity) -> Unit,
    onTileDrop: (source: HomeTileEntity, target: HomeDropTarget?) -> Unit,
    onLaunchPinnedApp: (PinnedAppEntity) -> Unit,
    consoleInput: String,
    consoleLog: List<ConsoleLogLine>,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val cursorAlpha = if (lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && tokens.animationDurationScale > 0f) {
        val cursorTransition = rememberInfiniteTransition(label = "consoleCursor")
        val alpha by cursorTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.1f,
            animationSpec = infiniteRepeatable(
                animation = tween(550),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cursorBlink",
        )
        alpha
    } else {
        1f
    }

    val safePages = if (pages.isEmpty()) listOf(emptyList()) else pages
    val pagerState = rememberPagerState(
        initialPage = currentPage.coerceIn(0, safePages.lastIndex),
        pageCount = { safePages.size },
    )

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }

    LaunchedEffect(consoleLog.size) {
        if (consoleLog.isNotEmpty()) {
            listState.animateScrollToItem(consoleLog.lastIndex)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Dashboard
        ConsoleDashboard(telemetry = telemetry)

        // 2. Info strip
        ConsoleInfoStrip(
            telemetry = telemetry,
            isDefaultHome = isDefaultHome,
            onRequestDefaultHome = onRequestDefaultHome,
        )

        // 3. Left (Search + Swipe Pages + Commands/Favorites) | Right (Live Console Log)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Left column
            Column(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NonImeSearchFilterBox(
                    query = searchQuery,
                    isFocused = activeInputTarget == ConsoleInputTarget.SEARCH_FILTER,
                    cursorAlpha = cursorAlpha,
                    onClick = { onSelectInputTarget(ConsoleInputTarget.SEARCH_FILTER) },
                    onClear = onClearSearch,
                )

                // Swipe page selector pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    safePages.indices.forEach { idx ->
                        val selected = idx == pagerState.currentPage
                        Text(
                            text = "P${idx + 1}",
                            style = styles.consoleCaption.copy(fontSize = 10.sp),
                            color = if (selected) AkColors.Cyan else AkColors.SoftCyan,
                            modifier = Modifier
                                .border(
                                    width = 0.8.dp,
                                    color = if (selected) AkColors.Cyan else AkColors.LineSubtle,
                                    shape = NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp),
                                )
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { pageIdx ->
                    val rawTiles = safePages.getOrElse(pageIdx) { emptyList() }
                    val filteredTiles = if (searchQuery.isBlank()) {
                        rawTiles
                    } else {
                        rawTiles.filter { it.label.contains(searchQuery.trim(), ignoreCase = true) }
                    }
                    val filteredPinnedApps = if (searchQuery.isBlank()) {
                        pinnedApps
                    } else {
                        pinnedApps.filter { it.label.contains(searchQuery.trim(), ignoreCase = true) }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        items(filteredTiles, key = { it.id }) { tile ->
                            ConsoleTileRow(
                                tile = tile,
                                torchEnabled = torchEnabled,
                                appLockArmed = appLockArmed,
                                dragController = dragController,
                                onTap = onTileTap,
                                onLongPress = onTileLongPress,
                                onDrop = onTileDrop,
                            )
                        }

                        if (pageIdx == 0 && filteredPinnedApps.isNotEmpty()) {
                            item {
                                Text(
                                    text = "FAVORITE APPS",
                                    style = styles.consoleCaption,
                                    color = AkColors.SoftCyan,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                                )
                            }
                            items(filteredPinnedApps, key = { "fav_${it.packageName}" }) { app ->
                                AkCommandRow(
                                    command = app.label,
                                    metaTag = "FAV",
                                    leadingIcon = Icons.Outlined.Star,
                                    onClick = { onLaunchPinnedApp(app) },
                                )
                            }
                        }
                    }
                }
            }

            // Right column: Live Console Log
            AkFramedPanel(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
                    .clickable { onSelectInputTarget(ConsoleInputTarget.CONSOLE_COMMAND) },
                active = activeInputTarget == ConsoleInputTarget.CONSOLE_COMMAND,
                contentPadding = 10.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(consoleLog, key = { it.id }) { line ->
                            Text(
                                text = line.text,
                                style = styles.consoleLine.copy(fontSize = 12.sp, lineHeight = 16.sp),
                                color = when {
                                    line.isError -> AkColors.Red
                                    line.isCommand -> AkColors.Cyan
                                    else -> AkColors.Text
                                },
                            )
                        }
                    }

                    // Active non-IME console command prompt
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 0.8.dp,
                                color = if (activeInputTarget == ConsoleInputTarget.CONSOLE_COMMAND) {
                                    AkColors.Cyan
                                } else {
                                    AkColors.LineSubtle
                                },
                                shape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "ak> ",
                            style = styles.consoleLine,
                            color = AkColors.Cyan,
                        )
                        Text(
                            text = consoleInput,
                            style = styles.consoleLine,
                            color = AkColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (activeInputTarget == ConsoleInputTarget.CONSOLE_COMMAND) {
                            Text(
                                text = "_",
                                style = styles.consoleLine,
                                color = AkColors.Cyan.copy(alpha = cursorAlpha),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleTileRow(
    tile: HomeTileEntity,
    torchEnabled: Boolean,
    appLockArmed: Boolean,
    dragController: HomeDragController,
    onTap: (HomeTileEntity) -> Unit,
    onLongPress: (HomeTileEntity) -> Unit,
    onDrop: (source: HomeTileEntity, target: HomeDropTarget?) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    DisposableEffect(tile.id) {
        onDispose { dragController.unregisterBounds(HomeDropTarget.Tile(tile.id)) }
    }
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)
    val interactionSource = remember(tile.id) { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val hovered = dragController.hoveredTarget == HomeDropTarget.Tile(tile.id)
    val active = hovered ||
        isPressed ||
        (tile.commandId == "torch" && torchEnabled) ||
        (tile.commandId == "lock_apps" && appLockArmed)
    val risky = TileVisuals.isRisky(tile)
    val borderColor = when {
        risky -> AkColors.Red
        active -> AkColors.Cyan
        else -> AkColors.Line
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .akActiveGlow(
                active = active,
                color = if (risky) AkColors.Red else AkColors.Cyan,
                cornerCut = 8.dp,
            )
            .clip(shape)
            .background(if (active) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
            .border(1.dp, borderColor, shape)
            .homeTileGestures(
                tile = tile,
                dragController = dragController,
                interactionSource = interactionSource,
                onTap = onTap,
                onLongPressMenu = onLongPress,
                onDrop = onDrop,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = TileVisuals.iconFor(tile),
            contentDescription = tile.label,
            tint = when {
                risky -> AkColors.Red
                active -> AkColors.Cyan
                else -> AkColors.SoftCyan
            },
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = tile.label,
            style = styles.menuItem,
            color = when {
                risky -> AkColors.Red
                isPressed -> AkColors.Cyan
                else -> AkColors.Text
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = TileVisuals.subTagFor(tile, torchEnabled, appLockArmed),
            style = styles.consoleCaption,
            color = when {
                risky -> AkColors.Red
                active -> AkColors.Cyan
                else -> AkColors.SoftCyan
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun NonImeSearchFilterBox(
    query: String,
    isFocused: Boolean,
    cursorAlpha: Float,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .akActiveGlow(active = isFocused, color = AkColors.Cyan, cornerCut = 8.dp)
            .clip(shape)
            .background(if (isFocused) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
            .border(1.dp, if (isFocused) AkColors.Cyan else AkColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = if (isFocused) AkColors.Cyan else AkColors.SoftCyan,
            modifier = Modifier.size(16.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isEmpty() && !isFocused) {
                    Text(
                        text = "filter...",
                        style = styles.consoleLine.copy(fontSize = 12.sp),
                        color = AkColors.TextMuted,
                    )
                } else {
                    Text(
                        text = query,
                        style = styles.consoleLine.copy(fontSize = 12.sp),
                        color = AkColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isFocused) {
                        Text(
                            text = "_",
                            style = styles.consoleLine.copy(fontSize = 12.sp),
                            color = AkColors.Cyan.copy(alpha = cursorAlpha),
                        )
                    }
                }
            }
        }
        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Clear filter",
                tint = AkColors.SoftCyan,
                modifier = Modifier
                    .size(14.dp)
                    .clickable(onClick = onClear),
            )
        }
    }
}
