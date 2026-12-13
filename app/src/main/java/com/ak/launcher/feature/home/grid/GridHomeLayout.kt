package com.ak.launcher.feature.home.grid

import android.graphics.BlurMaskFilter
import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.BuildConfig
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkBarMeter
import com.ak.launcher.core.designsystem.components.AkBarOrientation
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.feature.home.ConsoleLogLine
import com.ak.launcher.feature.home.shared.HomeDragController
import com.ak.launcher.feature.home.shared.HomeDropTarget
import com.ak.launcher.feature.home.shared.TileVisuals
import com.ak.launcher.feature.home.shared.homeTileGestures
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Grid Theme Home layout:
 * 1. Header: app name, version badge, status line, 3 small buttons.
 * 2. System panel: memory, storage, battery and circular HUD clock.
 * 3. 3-column swipeable grid of notched tiles beside a collapsible/closable console window.
 */
@Composable
fun GridHomeLayout(
    telemetry: DeviceTelemetry,
    isDefaultHome: Boolean,
    gridColumns: Int,
    pages: List<List<HomeTileEntity>>,
    currentPage: Int,
    onPageChanged: (Int) -> Unit,
    torchEnabled: Boolean,
    appLockArmed: Boolean,
    dragController: HomeDragController,
    onTileTap: (HomeTileEntity) -> Unit,
    onTileLongPress: (HomeTileEntity) -> Unit,
    onTileDrop: (source: HomeTileEntity, target: HomeDropTarget?) -> Unit,
    consoleInput: String,
    consoleLog: List<ConsoleLogLine>,
    onFocusConsoleInput: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenKeyboardSetup: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestDefaultHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val scope = rememberCoroutineScope()
    var consoleCollapsed by remember { mutableStateOf(false) }
    var consoleClosed by remember { mutableStateOf(false) }

    val safePages = if (pages.isEmpty()) listOf(emptyList()) else pages
    val pagerState = rememberPagerState(
        initialPage = currentPage.coerceIn(0, safePages.lastIndex),
        pageCount = { safePages.size },
    )

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Header: app name, version badge, status line, 3 small buttons
        GridHeaderBar(
            telemetry = telemetry,
            isDefaultHome = isDefaultHome,
            onRequestDefaultHome = onRequestDefaultHome,
            onOpenApps = onOpenApps,
            onOpenKeyboardSetup = onOpenKeyboardSetup,
            onOpenSettings = onOpenSettings,
        )

        // 2. System panel: memory, storage, battery, circular HUD clock
        GridSystemPanel(telemetry = telemetry)

        // Page indicator & Console reopen chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                safePages.indices.forEach { idx ->
                    val selected = idx == pagerState.currentPage
                    Text(
                        text = "P${idx + 1}",
                        style = styles.consoleCaption,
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

            if (consoleClosed) {
                Text(
                    text = "OPEN CONSOLE",
                    style = styles.consoleCaption,
                    color = AkColors.Cyan,
                    modifier = Modifier
                        .border(0.9.dp, AkColors.Cyan, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                        .clickable {
                            consoleClosed = false
                            consoleCollapsed = false
                        }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        // 3. 3-column grid of notched tiles beside collapsible/closable console window
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(if (consoleClosed) 1f else 0.56f)
                    .fillMaxHeight(),
            ) { pageIdx ->
                val pageTiles = safePages.getOrElse(pageIdx) { emptyList() }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns.coerceIn(3, 5)),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(pageTiles, key = { it.id }) { tile ->
                        GridNotchedTile(
                            tile = tile,
                            torchEnabled = torchEnabled,
                            appLockArmed = appLockArmed,
                            dragController = dragController,
                            onTap = onTileTap,
                            onLongPress = onTileLongPress,
                            onDrop = onTileDrop,
                        )
                    }
                }
            }

            if (!consoleClosed) {
                GridConsoleWindow(
                    consoleInput = consoleInput,
                    consoleLog = consoleLog,
                    collapsed = consoleCollapsed,
                    onToggleCollapse = { consoleCollapsed = !consoleCollapsed },
                    onClose = { consoleClosed = true },
                    onFocusInput = onFocusConsoleInput,
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun GridHeaderBar(
    telemetry: DeviceTelemetry,
    isDefaultHome: Boolean,
    onRequestDefaultHome: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenKeyboardSetup: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AkColors.NavyTranslucent, shape)
            .border(1.dp, AkColors.Line, shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "AK LUNCHER",
                    style = styles.windowTitle,
                    color = AkColors.Text,
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = styles.consoleCaption.copy(fontSize = 10.sp),
                    color = AkColors.Cyan,
                    modifier = Modifier
                        .border(0.8.dp, AkColors.Cyan, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${telemetry.networkLabel} // ${if (isDefaultHome) "HOME ACTIVE" else "STANDBY"}",
                    style = styles.consoleCaption,
                    color = AkColors.SoftCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!isDefaultHome) {
                    Text(
                        text = "SET",
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = AkColors.Cyan,
                        modifier = Modifier
                            .border(0.7.dp, AkColors.Cyan)
                            .clickable(onClick = onRequestDefaultHome)
                            .padding(horizontal = 4.dp),
                    )
                }
            }
        }

        // 3 small header buttons
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SmallHeaderButton(label = "APP", onClick = onOpenApps)
            SmallHeaderButton(label = "KEY", onClick = onOpenKeyboardSetup)
            SmallHeaderButton(label = "SYS", onClick = onOpenSettings)
        }
    }
}

@Composable
private fun SmallHeaderButton(label: String, onClick: () -> Unit) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 5.dp, bottomEndCut = 5.dp)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 40.dp, minHeight = 36.dp)
            .clip(shape)
            .background(AkColors.PanelTranslucent, shape)
            .border(0.9.dp, AkColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = styles.consoleCaption,
            color = AkColors.Cyan,
        )
    }
}

@Composable
private fun GridSystemPanel(telemetry: DeviceTelemetry) {
    val styles = LocalAkTextStyles.current

    AkFramedPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 10.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AkBarMeter(
                    values = listOf(telemetry.memoryBars.firstOrNull() ?: 0f),
                    label = "MEMORY",
                    valueText = "${telemetry.memoryUsedPercent}%",
                    orientation = AkBarOrientation.HORIZONTAL,
                    segments = 12,
                    active = true,
                )
                AkBarMeter(
                    values = listOf(telemetry.storageUsedFraction),
                    label = "STORAGE (${telemetry.storageFreeGb}G FREE)",
                    valueText = "${telemetry.storageUsedPercent}%",
                    orientation = AkBarOrientation.HORIZONTAL,
                    segments = 12,
                    isRisky = telemetry.storageUsedPercent >= 92,
                )
                AkBarMeter(
                    values = listOf(telemetry.batteryPercent / 100f),
                    label = if (telemetry.isCharging) "BATTERY [CHG]" else "BATTERY",
                    valueText = "${telemetry.batteryPercent}%",
                    orientation = AkBarOrientation.HORIZONTAL,
                    segments = 12,
                    active = telemetry.isCharging,
                    isRisky = telemetry.batteryPercent <= 15 && !telemetry.isCharging,
                )
            }

            CircularHudClock(
                hour = telemetry.hour,
                minute = telemetry.minute,
                second = telemetry.second,
                dayOfMonth = telemetry.dayOfMonth,
                monthShort = telemetry.monthShort,
            )
        }
    }
}

@Composable
private fun CircularHudClock(
    hour: Int,
    minute: Int,
    second: Int,
    dayOfMonth: Int,
    monthShort: String,
) {
    val styles = LocalAkTextStyles.current

    Box(
        modifier = Modifier.size(104.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 4.dp.toPx()

            // Outer hairline ring
            drawCircle(
                color = AkColors.Line,
                radius = radius,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            // 12 radial hour ticks
            for (i in 0 until 12) {
                val angle = (i * 30.0 - 90.0) * PI / 180.0
                val inner = radius - if (i % 3 == 0) 7.dp.toPx() else 4.dp.toPx()
                drawLine(
                    color = if (i % 3 == 0) AkColors.Cyan else AkColors.Line,
                    start = Offset(
                        center.x + (inner * cos(angle)).toFloat(),
                        center.y + (inner * sin(angle)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (radius * cos(angle)).toFloat(),
                        center.y + (radius * sin(angle)).toFloat(),
                    ),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // Glowing seconds sweep arc
            val secSweep = (second / 60f) * 360f
            val arcInset = 10.dp.toPx()
            val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)
            if (secSweep > 0f) {
                drawIntoCanvas { canvas ->
                    val glow = android.graphics.Paint().apply {
                        isAntiAlias = true
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 3.dp.toPx()
                        color = AkColors.Cyan.copy(alpha = 0.42f).toArgb()
                        maskFilter = BlurMaskFilter(6.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }
                    canvas.nativeCanvas.drawArc(
                        RectF(arcInset, arcInset, arcInset + arcSize.width, arcInset + arcSize.height),
                        -90f,
                        secSweep,
                        false,
                        glow,
                    )
                }
                drawArc(
                    color = AkColors.Cyan,
                    startAngle = -90f,
                    sweepAngle = secSweep,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = arcSize,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format(Locale.US, "%02d:%02d", hour, minute),
                style = styles.hudNumberMedium.copy(fontSize = 21.sp, lineHeight = 22.sp),
                color = AkColors.Text,
            )
            Text(
                text = String.format(Locale.US, "%02d %s", dayOfMonth, monthShort),
                style = styles.consoleCaption.copy(fontSize = 9.sp),
                color = AkColors.SoftCyan,
            )
        }
    }
}

@Composable
private fun GridNotchedTile(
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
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
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = TileVisuals.subTagFor(tile, torchEnabled, appLockArmed),
            style = styles.consoleCaption.copy(fontSize = 8.sp, lineHeight = 9.sp),
            color = when {
                risky -> AkColors.Red
                active -> AkColors.Cyan
                else -> AkColors.SoftCyan
            },
            maxLines = 1,
        )
        Icon(
            imageVector = TileVisuals.iconFor(tile),
            contentDescription = tile.label,
            tint = when {
                risky -> AkColors.Red
                active -> AkColors.Cyan
                else -> AkColors.SoftCyan
            },
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = tile.label,
            style = styles.menuItem.copy(fontSize = 11.sp, lineHeight = 13.sp),
            color = when {
                risky -> AkColors.Red
                isPressed -> AkColors.Cyan
                else -> AkColors.Text
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GridConsoleWindow(
    consoleInput: String,
    consoleLog: List<ConsoleLogLine>,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onClose: () -> Unit,
    onFocusInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val cursorAlpha = if (lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && tokens.animationDurationScale > 0f) {
        val cursorTransition = rememberInfiniteTransition(label = "gridConsoleCursor")
        val alpha by cursorTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.1f,
            animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
            label = "gridCursorBlink",
        )
        alpha
    } else {
        1f
    }

    LaunchedEffect(consoleLog.size) {
        if (consoleLog.isNotEmpty() && !collapsed) {
            listState.animateScrollToItem(consoleLog.lastIndex)
        }
    }

    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(AkColors.PanelTranslucent, shape)
            .border(1.dp, AkColors.Line, shape)
            .clickable(onClick = onFocusInput),
    ) {
        // Title bar with collapse and close buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AkColors.NavyTranslucent)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(12.dp)
                        .background(AkColors.Cyan),
                )
                Text(
                    text = "CONSOLE",
                    style = styles.consoleCaption,
                    color = AkColors.Text,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .border(0.8.dp, AkColors.Line)
                        .clickable(onClick = onToggleCollapse),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (collapsed) {
                            Icons.Outlined.KeyboardArrowUp
                        } else {
                            Icons.Outlined.KeyboardArrowDown
                        },
                        contentDescription = if (collapsed) "Expand" else "Collapse",
                        tint = AkColors.SoftCyan,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .border(0.8.dp, AkColors.Line)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close console",
                        tint = AkColors.SoftCyan,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = AkColors.LineSubtle)

        AnimatedVisibility(
            visible = !collapsed,
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(consoleLog, key = { it.id }) { line ->
                        Text(
                            text = line.text,
                            style = styles.consoleLine.copy(fontSize = 11.sp, lineHeight = 14.sp),
                            color = when {
                                line.isError -> AkColors.Red
                                line.isCommand -> AkColors.Cyan
                                else -> AkColors.Text
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, AkColors.Cyan, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = ">",
                        style = styles.consoleCaption,
                        color = AkColors.Cyan,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = consoleInput,
                        style = styles.consoleCaption,
                        color = AkColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "_",
                        style = styles.consoleCaption,
                        color = AkColors.Cyan.copy(alpha = cursorAlpha),
                    )
                }
            }
        }
    }
}
