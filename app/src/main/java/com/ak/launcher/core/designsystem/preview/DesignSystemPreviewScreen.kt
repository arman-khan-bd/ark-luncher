package com.ak.launcher.core.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.AkLauncherTheme
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.components.AkAnimatedDotWave
import com.ak.launcher.core.designsystem.components.AkArcWallpaper
import com.ak.launcher.core.designsystem.components.AkBarMeter
import com.ak.launcher.core.designsystem.components.AkBarOrientation
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkDashedRing
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkIconTile
import com.ak.launcher.core.designsystem.components.AkKeyShape
import com.ak.launcher.core.designsystem.components.AkOutlinedKey
import com.ak.launcher.core.designsystem.components.AkRingGauge
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar

/**
 * Interactive showcase of every ak luncher design system component on the blurred-arc wallpaper.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesignSystemPreviewScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    var searchQuery by remember { mutableStateOf("") }
    var activeCommandIndex by remember { mutableStateOf(1) }
    var activeTileIndex by remember { mutableStateOf(1) }
    var activeKeyLabel by remember { mutableStateOf("K") }

    AkArcWallpaper(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Window Title Bar
            AkWindowTitleBar(
                title = "AK // DESIGN SYSTEM",
                statusTag = "PREVIEW",
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onBack,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Palette & Bundled Fonts
                SectionLabel("PALETTE & TYPOGRAPHY (RAJDHANI + SHARE TECH MONO)")
                AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ColorTokenChip("BG #0B0C0E", AkColors.Background)
                            ColorTokenChip("NAVY #101D25", AkColors.Navy)
                            ColorTokenChip("PANEL #182329", AkColors.Panel)
                            ColorTokenChip("LINE #345762", AkColors.Line)
                            ColorTokenChip("CYAN #02C2DB", AkColors.Cyan)
                            ColorTokenChip("SOFT #6A9FAE", AkColors.SoftCyan)
                            ColorTokenChip("RED #C30E0F", AkColors.Red)
                            ColorTokenChip("TEXT #E4F4F7", AkColors.Text)
                        }
                        Text(
                            text = "RAJDHANI // TITLE 0123456789 MENU",
                            style = styles.windowTitle,
                            color = AkColors.Text,
                        )
                        Text(
                            text = "share_tech_mono >_ console telemetry stream ready.",
                            style = styles.consoleLine,
                            color = AkColors.SoftCyan,
                        )
                    }
                }

                // 2. Ring Gauge & Dashed Ring
                SectionLabel("RING GAUGE & DASHED RING")
                AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AkRingGauge(
                            progress = 0.72f,
                            label = "ACTIVE",
                            valueText = "72%",
                            active = true,
                        )
                        AkDashedRing(
                            progress = 0.65f,
                            active = true,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "16",
                                    style = styles.hudNumberMedium,
                                    color = AkColors.Text,
                                )
                                Text(
                                    text = "SEC",
                                    style = styles.consoleCaption,
                                    color = AkColors.SoftCyan,
                                )
                            }
                        }
                        AkRingGauge(
                            progress = 0.91f,
                            label = "RISK",
                            valueText = "91%",
                            active = true,
                            isRisky = true,
                        )
                    }
                }

                // 3. Bar Meter (Horizontal & Vertical)
                SectionLabel("BAR METER (HORIZONTAL & VERTICAL)")
                AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AkBarMeter(
                            values = listOf(0.68f),
                            label = "SCALE // ACTIVE",
                            valueText = "68%",
                            orientation = AkBarOrientation.HORIZONTAL,
                            active = true,
                        )
                        AkBarMeter(
                            values = listOf(0.40f, 0.78f, 0.55f, 0.92f, 0.64f),
                            label = "CHANNELS // CALIBRATION",
                            valueText = "5 CH",
                            orientation = AkBarOrientation.VERTICAL,
                            active = true,
                            height = 64.dp,
                        )
                    }
                }

                // 4. Animated Dot Wave
                SectionLabel("ANIMATED DOT WAVE")
                AkFramedPanel(
                    modifier = Modifier.fillMaxWidth(),
                    active = true,
                ) {
                    AkAnimatedDotWave(active = true)
                }

                // 5. Framed Panel variants & Locked Window Title Bar
                SectionLabel("FRAMED PANELS & LOCKED TITLE BAR")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AkFramedPanel(
                        modifier = Modifier.weight(1f),
                        active = false,
                    ) {
                        Text(
                            text = "IDLE PANEL",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                    }
                    AkFramedPanel(
                        modifier = Modifier.weight(1f),
                        active = true,
                    ) {
                        Text(
                            text = "ACTIVE GLOW",
                            style = styles.consoleCaption,
                            color = AkColors.Cyan,
                        )
                    }
                    AkFramedPanel(
                        modifier = Modifier.weight(1f),
                        active = true,
                        isLockedOrRisky = true,
                    ) {
                        Text(
                            text = "RISKY / RED",
                            style = styles.consoleCaption,
                            color = AkColors.Red,
                        )
                    }
                }

                AkWindowTitleBar(
                    title = "RESTRICTED MODULE",
                    statusTag = "LOCKED",
                    isLockedOrRisky = true,
                    trailingActionIcon = Icons.Outlined.Lock,
                    onTrailingAction = {},
                )

                // 6. Search Box
                SectionLabel("SEARCH BOX")
                AkSearchBox(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                )

                // 7. Command Rows
                SectionLabel("COMMAND ROWS (TAP TO SET ACTIVE)")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AkCommandRow(
                        command = "open_app_menu",
                        metaTag = "READY",
                        leadingIcon = Icons.Outlined.Apps,
                        active = activeCommandIndex == 0,
                        onClick = { activeCommandIndex = 0 },
                    )
                    AkCommandRow(
                        command = "console_telemetry_stream",
                        metaTag = "ACTIVE",
                        leadingIcon = Icons.Outlined.Terminal,
                        active = activeCommandIndex == 1,
                        onClick = { activeCommandIndex = 1 },
                    )
                    AkCommandRow(
                        command = "purge_local_cache",
                        metaTag = "RISKY",
                        leadingIcon = Icons.Outlined.WarningAmber,
                        active = activeCommandIndex == 2,
                        isLockedOrRisky = true,
                        onClick = { activeCommandIndex = 2 },
                    )
                }

                // 8. Icon Tiles
                SectionLabel("ICON TILES (TAP TO SET ACTIVE)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AkIconTile(
                        label = "NETWORK",
                        subTag = "NET",
                        icon = Icons.Outlined.Wifi,
                        active = activeTileIndex == 0,
                        onClick = { activeTileIndex = 0 },
                    )
                    AkIconTile(
                        label = "CONSOLE",
                        subTag = "SH",
                        icon = Icons.Outlined.Terminal,
                        active = activeTileIndex == 1,
                        onClick = { activeTileIndex = 1 },
                    )
                    AkIconTile(
                        label = "SYSTEM",
                        subTag = "CFG",
                        icon = Icons.Outlined.Settings,
                        active = activeTileIndex == 2,
                        onClick = { activeTileIndex = 2 },
                    )
                    AkIconTile(
                        label = "LOCK",
                        subTag = "SEC",
                        icon = Icons.Outlined.Lock,
                        active = activeTileIndex == 3,
                        isLockedOrRisky = true,
                        onClick = { activeTileIndex = 3 },
                    )
                }

                // 9. Outlined Keys (Rounded & Circle)
                SectionLabel("OUTLINED KEYS (ROUNDED & CIRCLE)")
                AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf("A" to "@", "K" to "(", "L" to ")", "S" to "*").forEach { (p, s) ->
                                AkOutlinedKey(
                                    primaryLabel = p,
                                    secondaryLabel = s,
                                    keyShape = AkKeyShape.ROUNDED,
                                    active = activeKeyLabel == p,
                                    modifier = Modifier.weight(1f),
                                    onClick = { activeKeyLabel = p },
                                )
                            }
                            AkOutlinedKey(
                                primaryLabel = "DEL",
                                icon = Icons.AutoMirrored.Outlined.Backspace,
                                keyShape = AkKeyShape.ROUNDED,
                                isLockedOrRisky = true,
                                modifier = Modifier.weight(1f),
                                onClick = { activeKeyLabel = "DEL" },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf("Q" to "1", "W" to "2", "E" to "3", "R" to "4").forEach { (p, s) ->
                                AkOutlinedKey(
                                    primaryLabel = p,
                                    secondaryLabel = s,
                                    keyShape = AkKeyShape.CIRCLE,
                                    active = activeKeyLabel == p,
                                    onClick = { activeKeyLabel = p },
                                )
                            }
                            AkOutlinedKey(
                                primaryLabel = "LOCK",
                                icon = Icons.Outlined.Lock,
                                keyShape = AkKeyShape.CIRCLE,
                                isLockedOrRisky = true,
                                active = activeKeyLabel == "LOCK",
                                onClick = { activeKeyLabel = "LOCK" },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    val styles = LocalAkTextStyles.current
    Text(
        text = title,
        style = styles.consoleCaption,
        color = AkColors.SoftCyan,
    )
}

@Composable
private fun ColorTokenChip(label: String, color: Color) {
    val styles = LocalAkTextStyles.current
    Row(
        modifier = Modifier
            .background(AkColors.NavyTranslucent)
            .border(0.8.dp, AkColors.Line)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color)
                .border(0.6.dp, AkColors.Line),
        )
        Text(
            text = label,
            style = styles.consoleCaption,
            color = AkColors.Text,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C0E, widthDp = 412, heightDp = 1280)
@Composable
private fun DesignSystemPreviewScreenPreview() {
    AkLauncherTheme {
        DesignSystemPreviewScreen()
    }
}
