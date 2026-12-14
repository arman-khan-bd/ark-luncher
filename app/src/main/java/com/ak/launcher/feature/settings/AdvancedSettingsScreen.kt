package com.ak.launcher.feature.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.model.AnimationSpeed
import com.ak.launcher.core.model.FontPreset
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.SecondLanguage
import com.ak.launcher.core.model.WallpaperStyle
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedSettingsScreen(
    onBack: () -> Unit,
    onOpenShadeSetup: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showAddCommandModal by remember { mutableStateOf(false) }
    var showAddMacroModal by remember { mutableStateOf(false) }
    var showFocusAppsModal by remember { mutableStateOf(false) }
    var showResetConfirmModal by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.refreshPermissions() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshPermissions() }

    val exportThemeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportTheme(uri) }

    val importThemeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importTheme(uri) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportBackup(uri) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importBackup(uri) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val q = uiState.searchQuery.trim()
    fun matches(vararg keywords: String): Boolean {
        if (q.isEmpty()) return true
        return keywords.any { it.contains(q, ignoreCase = true) }
    }

    val prefs = uiState.preferences

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AkWindowTitleBar(
                title = "AK // ADVANCED SETTINGS",
                statusTag = prefs.themeMode.label.uppercase(Locale.US),
                active = true,
                trailingActionIcon = Icons.AutoMirrored.Outlined.ArrowBack,
                onTrailingAction = onBack,
            )

            AkSearchBox(
                query = uiState.searchQuery,
                onQueryChange = viewModel::onSearchQueryChange,
                placeholder = "SEARCH SETTINGS (BOOT, MACROS, FOCUS, ICON PACK...)",
            )

            uiState.statusMessage?.let { msg ->
                AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true, contentPadding = 8.dp) {
                    Text(text = msg, style = styles.consoleCaption, color = tokens.accentColor)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. Theme, Accent, Wallpaper, Glow, Boot Animation
                if (matches("theme", "console", "grid", "accent", "color", "wallpaper", "arcs", "void", "glow", "boot", "animation")) {
                    item(key = "sec_visual") {
                        SettingsSectionPanel("APPEARANCE // THEME, ACCENT, WALLPAPER, GLOW, BOOT") {
                            if (matches("theme", "console", "grid")) {
                                SettingLabel("HOME THEME")
                                FlowChips(
                                    options = LauncherThemeMode.entries,
                                    selected = prefs.themeMode,
                                    labelOf = { it.label },
                                    onSelect = viewModel::setThemeMode,
                                )
                            }
                            if (matches("accent", "color", "cyan", "amber", "emerald", "crimson")) {
                                SettingLabel("ACCENT COLOR")
                                FlowChips(
                                    options = AccentPreset.entries,
                                    selected = prefs.accentPreset,
                                    labelOf = { it.label },
                                    colorOf = { Color(it.colorHex) },
                                    onSelect = viewModel::setAccentPreset,
                                )
                            }
                            if (matches("wallpaper", "arcs", "grid", "void", "background")) {
                                SettingLabel("WALLPAPER")
                                FlowChips(
                                    options = WallpaperStyle.entries,
                                    selected = prefs.wallpaperStyle,
                                    labelOf = { it.label },
                                    onSelect = viewModel::setWallpaperStyle,
                                )
                            }
                            if (matches("glow", "halo", "active")) {
                                AkCommandRow(
                                    command = "Active item soft glow",
                                    metaTag = if (prefs.glowEnabled) "ON" else "OFF",
                                    active = prefs.glowEnabled,
                                    onClick = { viewModel.setGlowEnabled(!prefs.glowEnabled) },
                                )
                            }
                            if (matches("boot", "animation", "startup")) {
                                AkCommandRow(
                                    command = "Skippable boot sequence on cold start",
                                    metaTag = if (prefs.showBootAnimation) "ON" else "OFF",
                                    active = prefs.showBootAnimation,
                                    onClick = { viewModel.setShowBootAnimation(!prefs.showBootAnimation) },
                                )
                            }
                        }
                    }
                }

                // 2. Typography, Animation Speed & Gauges
                if (matches("font", "rajdhani", "mono", "text", "size", "scale", "animation", "speed", "gauge", "clock", "seconds")) {
                    item(key = "sec_typo_motion") {
                        SettingsSectionPanel("DISPLAY // FONTS, TEXT SIZE, ANIMATIONS, GAUGES") {
                            SettingLabel("FONT FAMILY")
                            FlowChips(
                                options = FontPreset.entries,
                                selected = prefs.fontPreset,
                                labelOf = { it.label },
                                onSelect = viewModel::setFontPreset,
                            )
                            SettingLabel("TEXT SCALE: ${(prefs.textScale * 100).roundToInt()}%")
                            Slider(
                                value = prefs.textScale,
                                onValueChange = viewModel::setTextScale,
                                valueRange = 0.85f..1.25f,
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accentColor,
                                    activeTrackColor = tokens.accentColor,
                                    inactiveTrackColor = AkColors.Line,
                                ),
                            )
                            SettingLabel("ANIMATION SPEED")
                            FlowChips(
                                options = AnimationSpeed.entries,
                                selected = prefs.animationSpeed,
                                labelOf = { it.label },
                                onSelect = viewModel::setAnimationSpeed,
                            )
                            SettingLabel("GAUGE STYLE")
                            FlowChips(
                                options = GaugeStyle.entries,
                                selected = prefs.gaugeStyle,
                                labelOf = { it.label },
                                onSelect = viewModel::setGaugeStyle,
                            )
                            AkCommandRow(
                                command = "Show seconds in HUD clock",
                                metaTag = if (prefs.showSecondsInClock) "ON" else "OFF",
                                active = prefs.showSecondsInClock,
                                onClick = { viewModel.setShowSeconds(!prefs.showSecondsInClock) },
                            )
                        }
                    }
                }

                // 3. Keyboard (Shape, Height, Vibration, Language)
                if (matches("keyboard", "key", "shape", "circle", "rounded", "height", "vibration", "language")) {
                    item(key = "sec_keyboard") {
                        SettingsSectionPanel("KEYBOARD // SHAPE, HEIGHT, VIBRATION, LANGUAGE") {
                            AkCommandRow(
                                command = "Home embedded keyboard",
                                metaTag = if (prefs.customKeyboardEnabled) "ON" else "OFF",
                                active = prefs.customKeyboardEnabled,
                                onClick = { viewModel.setCustomKeyboardEnabled(!prefs.customKeyboardEnabled) },
                            )
                            AkCommandRow(
                                command = "Key shape (Console mode)",
                                metaTag = if (prefs.keyboardCircleKeys) "CIRCLE" else "ROUNDED",
                                active = prefs.keyboardCircleKeys,
                                onClick = { viewModel.setKeyboardCircleKeys(!prefs.keyboardCircleKeys) },
                            )
                            SettingLabel("KEY HEIGHT: ${prefs.keyboardKeyHeightDp}dp")
                            Slider(
                                value = prefs.keyboardKeyHeightDp.toFloat(),
                                onValueChange = { viewModel.setKeyboardHeightDp(it.roundToInt()) },
                                valueRange = 38f..60f,
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accentColor,
                                    activeTrackColor = tokens.accentColor,
                                    inactiveTrackColor = AkColors.Line,
                                ),
                            )
                            AkCommandRow(
                                command = "Keypress vibration",
                                metaTag = if (prefs.keyboardVibrationEnabled) "ON" else "OFF",
                                active = prefs.keyboardVibrationEnabled,
                                onClick = { viewModel.setKeyboardVibration(!prefs.keyboardVibrationEnabled) },
                            )
                            SettingLabel("SECOND LANGUAGE")
                            FlowChips(
                                options = SecondLanguage.entries,
                                selected = prefs.keyboardSecondLanguage,
                                labelOf = { "${it.code} (${it.displayName})" },
                                onSelect = viewModel::setSecondLanguage,
                            )
                        }
                    }
                }

                // 4. Grid Size, Icon Style & Icon Packs
                if (matches("grid", "columns", "icon", "pack", "cyan", "tile", "list", "app")) {
                    item(key = "sec_icons_grid") {
                        SettingsSectionPanel("GRID SIZE, ICON STYLE & ICON PACKS") {
                            SettingLabel("GRID COLUMNS: ${prefs.gridColumns}")
                            FlowChips(
                                options = listOf(3, 4, 5),
                                selected = prefs.gridColumns,
                                labelOf = { "$it COL" },
                                onSelect = viewModel::setGridColumns,
                            )
                            AkCommandRow(
                                command = "App Menu icon tint",
                                metaTag = if (prefs.appMenuCyanTintedIcons) "CYAN TINT" else "ORIGINAL",
                                active = prefs.appMenuCyanTintedIcons,
                                onClick = { viewModel.setIconCyanTinted(!prefs.appMenuCyanTintedIcons) },
                            )
                            AkCommandRow(
                                command = "App Menu layout",
                                metaTag = if (prefs.appMenuTileView) "TILE" else "LIST",
                                active = prefs.appMenuTileView,
                                onClick = { viewModel.setAppMenuTileView(!prefs.appMenuTileView) },
                            )
                            SettingLabel("INSTALLED ICON PACKS (${uiState.installedIconPacks.size} FOUND)")
                            AkCommandRow(
                                command = "System Default Icons",
                                metaTag = if (prefs.selectedIconPackPackage == null) "ACTIVE" else "SELECT",
                                leadingIcon = Icons.Outlined.Palette,
                                active = prefs.selectedIconPackPackage == null,
                                onClick = { viewModel.setSelectedIconPack(null) },
                            )
                            uiState.installedIconPacks.forEach { pack ->
                                val active = prefs.selectedIconPackPackage == pack.packageName
                                AkCommandRow(
                                    command = pack.label,
                                    metaTag = if (active) "ACTIVE" else "APPLY",
                                    leadingIcon = Icons.Outlined.Palette,
                                    active = active,
                                    onClick = { viewModel.setSelectedIconPack(pack.packageName) },
                                )
                            }
                        }
                    }
                }

                // 5. Gestures, Double-Tap Lock & System Log Notification Panel
                if (matches(
                        "gesture", "swipe", "double", "tap", "lock", "notification", "panel",
                        "slider", "transparency", "opacity", "alpha", "accent", "color",
                        "columns", "trigger", "size", "height", "vibration", "haptic", "shade",
                        "status", "bar", "sim", "dual", "hide", "action", "position", "wifi", "battery",
                    )
                ) {
                    item(key = "sec_gestures_notif") {
                        SettingsSectionPanel("GESTURES, DOUBLE-TAP LOCK & NOTIFICATION PANEL") {
                            SettingLabel("DOUBLE-TAP HOME")
                            FlowChips(
                                options = GestureAction.entries,
                                selected = prefs.doubleTapAction,
                                labelOf = { it.label },
                                onSelect = viewModel::setDoubleTapAction,
                            )
                            SettingLabel("SWIPE DOWN ON HOME")
                            FlowChips(
                                options = GestureAction.entries,
                                selected = prefs.swipeDownAction,
                                labelOf = { it.label },
                                onSelect = viewModel::setSwipeDownAction,
                            )
                            SettingLabel("SWIPE UP FROM DOCK")
                            FlowChips(
                                options = GestureAction.entries,
                                selected = prefs.swipeUpAction,
                                labelOf = { it.label },
                                onSelect = viewModel::setSwipeUpAction,
                            )
                            SettingLabel("SWIPE LEFT (HEADER / DOCK)")
                            FlowChips(
                                options = GestureAction.entries,
                                selected = prefs.swipeLeftAction,
                                labelOf = { it.label },
                                onSelect = viewModel::setSwipeLeftAction,
                            )
                            SettingLabel("SWIPE RIGHT (HEADER / DOCK)")
                            FlowChips(
                                options = GestureAction.entries,
                                selected = prefs.swipeRightAction,
                                labelOf = { it.label },
                                onSelect = viewModel::setSwipeRightAction,
                            )
                            AkCommandRow(
                                command = "System Log notification panel",
                                metaTag = if (prefs.notificationPanelEnabled) "ENABLED" else "OFF",
                                active = prefs.notificationPanelEnabled,
                                onClick = { viewModel.setNotificationPanelEnabled(!prefs.notificationPanelEnabled) },
                            )
                            AkCommandRow(
                                command = "Show brightness & volume bar sliders",
                                metaTag = if (prefs.notificationPanelShowSliders) "ON" else "OFF",
                                active = prefs.notificationPanelShowSliders,
                                onClick = { viewModel.setNotificationPanelShowSliders(!prefs.notificationPanelShowSliders) },
                            )
                            AkCommandRow(
                                command = "Global status-bar overlay trigger (All Apps)",
                                metaTag = if (prefs.globalShadeOverlayEnabled) "ON" else "OFF",
                                active = prefs.globalShadeOverlayEnabled,
                                onClick = { viewModel.setGlobalShadeOverlayEnabled(!prefs.globalShadeOverlayEnabled) },
                            )
                            SettingLabel("SHADE TRANSPARENCY: ${prefs.shadeTransparencyPercent}%")
                            Slider(
                                value = prefs.shadeTransparencyPercent.toFloat(),
                                onValueChange = { viewModel.setShadeTransparencyPercent(it.roundToInt()) },
                                valueRange = 0f..55f,
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accentColor,
                                    activeTrackColor = tokens.accentColor,
                                    inactiveTrackColor = AkColors.Line,
                                ),
                            )
                            SettingLabel("SHADE ACCENT")
                            FlowChips(
                                options = listOf<AccentPreset?>(null) + AccentPreset.entries,
                                selected = prefs.shadeAccentPreset,
                                labelOf = { it?.label ?: "Theme Sync" },
                                colorOf = { Color(it?.colorHex ?: prefs.accentPreset.colorHex) },
                                onSelect = viewModel::setShadeAccentPreset,
                            )
                            SettingLabel("SHADE QUICK SETTINGS COLUMNS")
                            FlowChips(
                                options = listOf(3, 4, 5),
                                selected = prefs.shadeQsColumns,
                                labelOf = { "$it Columns" },
                                onSelect = viewModel::setShadeQsColumns,
                            )
                            SettingLabel("SHADE TRIGGER SIZE: ${prefs.shadeTriggerHeightDp}dp")
                            Slider(
                                value = prefs.shadeTriggerHeightDp.toFloat(),
                                onValueChange = { viewModel.setShadeTriggerHeightDp(it.roundToInt()) },
                                valueRange = 16f..56f,
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accentColor,
                                    activeTrackColor = tokens.accentColor,
                                    inactiveTrackColor = AkColors.Line,
                                ),
                            )
                            AkCommandRow(
                                command = "Shade vibration & haptic feedback",
                                metaTag = if (prefs.shadeVibrationEnabled) "ON" else "OFF",
                                active = prefs.shadeVibrationEnabled,
                                onClick = { viewModel.setShadeVibrationEnabled(!prefs.shadeVibrationEnabled) },
                            )
                            AkCommandRow(
                                command = "Compact trigger handle in fullscreen games & video",
                                metaTag = if (prefs.shadeCompactInFullscreen) "ON" else "OFF",
                                active = prefs.shadeCompactInFullscreen,
                                onClick = { viewModel.setShadeCompactInFullscreen(!prefs.shadeCompactInFullscreen) },
                            )
                            AkCommandRow(
                                command = "Allow shade quick controls on Lock Screen",
                                metaTag = if (prefs.shadeAllowOnLockScreen) "ON" else "OFF",
                                active = prefs.shadeAllowOnLockScreen,
                                onClick = { viewModel.setShadeAllowOnLockScreen(!prefs.shadeAllowOnLockScreen) },
                            )
                            AkCommandRow(
                                command = "Custom HUD Status Bar (Icons, Dual-SIM, Battery+WiFi Circle, Right Clock)",
                                metaTag = if (prefs.statusBarEnabled) "ON" else "OFF",
                                active = prefs.statusBarEnabled,
                                onClick = { viewModel.setStatusBarEnabled(!prefs.statusBarEnabled) },
                            )
                            AkCommandRow(
                                command = "Hide Android System Status Bar",
                                metaTag = if (prefs.hideSystemStatusBar) "ON" else "OFF",
                                active = prefs.hideSystemStatusBar,
                                onClick = { viewModel.setHideSystemStatusBar(!prefs.hideSystemStatusBar) },
                            )
                            AkCommandRow(
                                command = "Show Notification Icons on Left of Status Bar",
                                metaTag = if (prefs.statusBarShowNotifIcons) "ON" else "OFF",
                                active = prefs.statusBarShowNotifIcons,
                                onClick = { viewModel.setStatusBarShowNotifIcons(!prefs.statusBarShowNotifIcons) },
                            )
                            SettingLabel("PANEL ACTION BAR POSITION")
                            FlowChips(
                                options = PanelActionBarPosition.entries,
                                selected = prefs.panelActionBarPosition,
                                labelOf = { it.label },
                                onSelect = viewModel::setPanelActionBarPosition,
                            )
                            AkCommandRow(
                                command = "Global Pull-Down Shade Setup & Permissions",
                                metaTag = if (uiState.permissions.accessibilityPower) "ACTIVE" else "SETUP",
                                active = uiState.permissions.accessibilityPower,
                                onClick = onOpenShadeSetup,
                            )
                        }
                    }
                }

                // 6. Focus Mode
                if (matches("focus", "distraction", "block", "guard", "timer")) {
                    item(key = "sec_focus") {
                        SettingsSectionPanel("FOCUS MODE // DISTRACTION GUARD") {
                            AkCommandRow(
                                command = "Focus Mode",
                                metaTag = if (prefs.focusModeEnabled) "ACTIVE" else "OFF",
                                active = prefs.focusModeEnabled,
                                onClick = { viewModel.setFocusMode(!prefs.focusModeEnabled) },
                            )
                            AkCommandRow(
                                command = "Paused apps during Focus Mode",
                                metaTag = "${prefs.focusBlockedPackages.size} APPS",
                                onClick = { showFocusAppsModal = true },
                            )
                        }
                    }
                }

                // 7. Custom Commands & Command Macros
                if (matches("custom", "command", "alias", "macro", "sequence", "console")) {
                    item(key = "sec_commands_macros") {
                        SettingsSectionPanel("CUSTOM COMMANDS & MULTI-STEP MACROS") {
                            AkCommandRow(
                                command = "Add Custom Command Alias",
                                metaTag = "${uiState.customCommands.size} SAVED",
                                leadingIcon = Icons.Outlined.Add,
                                active = true,
                                onClick = { showAddCommandModal = true },
                            )
                            uiState.customCommands.forEach { cmd ->
                                DeletableRow(
                                    label = "${cmd.trigger}  ->  ${cmd.actionCommand}",
                                    icon = Icons.Outlined.Terminal,
                                    onDelete = { viewModel.deleteCustomCommand(cmd.trigger) },
                                )
                            }

                            AkCommandRow(
                                command = "Add Command Macro",
                                metaTag = "${uiState.commandMacros.size} MACROS",
                                leadingIcon = Icons.Outlined.PlayArrow,
                                active = true,
                                onClick = { showAddMacroModal = true },
                            )
                            uiState.commandMacros.forEach { macro ->
                                DeletableRow(
                                    label = "${macro.name}  [${macro.stepsSerialized.replace('\n', ';')}]",
                                    icon = Icons.Outlined.PlayArrow,
                                    onDelete = { viewModel.deleteCommandMacro(macro.name) },
                                )
                            }
                        }
                    }
                }

                // 8. Permissions (including App Usage Gauge)
                if (matches("permission", "home", "notification", "accessibility", "lock", "contacts", "location", "calendar", "usage", "dnd", "write", "sim", "phone", "dual")) {
                    item(key = "sec_permissions") {
                        val p = uiState.permissions
                        SettingsSectionPanel("PERMISSIONS & OPTIONAL SERVICES") {
                            AkCommandRow(
                                command = "Default Home Launcher",
                                metaTag = if (p.isDefaultHome) "GRANTED" else "SET",
                                active = p.isDefaultHome,
                                onClick = {
                                    val intent = viewModel.createHomeRoleIntent()
                                    if (intent != null) runCatching { roleLauncher.launch(intent) }
                                },
                            )
                            AkCommandRow(
                                command = "Notification Listener (System Log)",
                                metaTag = if (p.notificationListener) "GRANTED" else "SETTINGS",
                                active = p.notificationListener,
                                onClick = viewModel::openNotificationListenerSettings,
                            )
                            AkCommandRow(
                                command = "Accessibility Overlay (Global Bar, Shade, Power & Lock)",
                                metaTag = if (p.accessibilityPower) "ENABLED" else "SETUP",
                                active = p.accessibilityPower,
                                onClick = onOpenShadeSetup,
                            )
                            AkCommandRow(
                                command = "Display Over Other Apps (Show Bar in Every App)",
                                metaTag = if (p.drawOverApps) "GRANTED" else "ALLOW",
                                active = p.drawOverApps,
                                onClick = viewModel::openOverlayPermissionSettings,
                            )
                            AkCommandRow(
                                command = "App Usage Access (App Usage Gauge)",
                                metaTag = if (p.usageStats) "GRANTED" else "SETTINGS",
                                active = p.usageStats,
                                onClick = viewModel::openUsageAccessSettings,
                            )
                            AkCommandRow(
                                command = "Contacts (Read / Write)",
                                metaTag = if (p.contactsRead && p.contactsWrite) "GRANTED" else if (p.contactsRead) "READ ONLY" else "REQUEST",
                                active = p.contactsRead,
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS),
                                    )
                                },
                            )
                            AkCommandRow(
                                command = "Location (Weather / Locate Me)",
                                metaTag = if (p.location) "GRANTED" else "REQUEST",
                                active = p.location,
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                                    )
                                },
                            )
                            AkCommandRow(
                                command = "Calendar (Upcoming Events)",
                                metaTag = if (p.calendar) "GRANTED" else "REQUEST",
                                active = p.calendar,
                                onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR)) },
                            )
                            AkCommandRow(
                                command = "Modify System Settings (Brightness / Rotate)",
                                metaTag = if (p.writeSystemSettings) "GRANTED" else "SETTINGS",
                                active = p.writeSystemSettings,
                                onClick = viewModel::openWriteSettings,
                            )
                            AkCommandRow(
                                command = "Do Not Disturb Policy",
                                metaTag = if (p.dndPolicy) "GRANTED" else "SETTINGS",
                                active = p.dndPolicy,
                                onClick = viewModel::openDndSettings,
                            )
                            AkCommandRow(
                                command = "Phone State (Dual-SIM & Per-SIM Signal Strength)",
                                metaTag = if (p.phoneState) "GRANTED" else "REQUEST",
                                active = p.phoneState,
                                onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) },
                            )
                            AkCommandRow(
                                command = "App Details in Android Settings",
                                metaTag = "OPEN",
                                onClick = {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null),
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
                                    )
                                },
                            )
                        }
                    }
                }

                // 9. Theme Export/Import & Full Local Backup/Restore
                if (matches("theme", "export", "import", "backup", "restore", "reset", "data", "json")) {
                    item(key = "sec_backup") {
                        SettingsSectionPanel("THEME EXPORT / IMPORT & FULL BACKUP") {
                            Text(
                                text = "All data stays on your phone. Export/import shareable theme presets or full local JSON backups.",
                                style = styles.consoleCaption,
                                color = AkColors.SoftCyan,
                            )
                            AkCommandRow(
                                command = "Export Theme Preset (.aktheme.json)",
                                metaTag = "EXPORT",
                                leadingIcon = Icons.Outlined.Palette,
                                active = true,
                                onClick = { exportThemeLauncher.launch("ak-luncher-preset.aktheme.json") },
                            )
                            AkCommandRow(
                                command = "Import Theme Preset (.aktheme.json)",
                                metaTag = "IMPORT",
                                leadingIcon = Icons.Outlined.Palette,
                                onClick = { importThemeLauncher.launch(arrayOf("application/json", "text/*")) },
                            )
                            AkCommandRow(
                                command = "Export Full Local Backup (.json)",
                                metaTag = "BACKUP",
                                leadingIcon = Icons.Outlined.Backup,
                                active = true,
                                onClick = { exportBackupLauncher.launch("ak-luncher-backup.json") },
                            )
                            AkCommandRow(
                                command = "Restore Full Local Backup (.json)",
                                metaTag = "RESTORE",
                                leadingIcon = Icons.Outlined.Restore,
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                            )
                            AkCommandRow(
                                command = "Reset All Local Settings",
                                metaTag = "RESET",
                                leadingIcon = Icons.Outlined.DeleteSweep,
                                isLockedOrRisky = true,
                                onClick = { showResetConfirmModal = true },
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }

        if (showAddCommandModal) {
            TwoFieldModal(
                title = "NEW CUSTOM COMMAND",
                field1Placeholder = "TRIGGER (E.G. yt, mom)",
                field2Placeholder = "RUNS (E.G. open youtube, call mom)",
                saveLabel = "Save Command",
                onDismiss = { showAddCommandModal = false },
                onSave = { trigger, target ->
                    viewModel.addCustomCommand(trigger, target)
                    showAddCommandModal = false
                },
            )
        }

        if (showAddMacroModal) {
            TwoFieldModal(
                title = "NEW COMMAND MACRO",
                field1Placeholder = "MACRO NAME (E.G. night)",
                field2Placeholder = "STEPS (';' SEPARATED: torch off; wifi; focus on)",
                saveLabel = "Save Macro",
                onDismiss = { showAddMacroModal = false },
                onSave = { name, steps ->
                    viewModel.addCommandMacro(name, steps)
                    showAddMacroModal = false
                },
            )
        }

        if (showFocusAppsModal) {
            FocusAppsPickerModal(
                apps = uiState.installedApps,
                blockedPackages = prefs.focusBlockedPackages,
                onTogglePackage = viewModel::toggleFocusBlockedPackage,
                onDismiss = { showFocusAppsModal = false },
            )
        }

        if (showResetConfirmModal) {
            ConfirmResetModal(
                onDismiss = { showResetConfirmModal = false },
                onConfirm = {
                    viewModel.resetAllPreferences()
                    showResetConfirmModal = false
                },
            )
        }
    }
}

@Composable
private fun DeletableRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AkCommandRow(
            command = label,
            leadingIcon = icon,
            modifier = Modifier.weight(1f),
            onClick = {},
        )
        Box(
            modifier = Modifier
                .size(38.dp)
                .border(0.9.dp, AkColors.Red, NotchedCornerShape(5.dp, 0.dp, 5.dp, 0.dp))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete",
                tint = AkColors.Red,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SettingsSectionPanel(
    title: String,
    content: @Composable () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = styles.consoleCaption,
                color = tokens.accentColor,
            )
            content()
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    val styles = LocalAkTextStyles.current
    Text(
        text = text,
        style = styles.consoleCaption,
        color = AkColors.SoftCyan,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> FlowChips(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    colorOf: ((T) -> Color)? = null,
    onSelect: (T) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val chipColor = colorOf?.invoke(option) ?: tokens.accentColor
            val shape = NotchedCornerShape(5.dp, 0.dp, 5.dp, 0.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(if (isSelected) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
                    .border(
                        width = if (isSelected) 1.1.dp else 0.8.dp,
                        color = if (isSelected) chipColor else AkColors.Line,
                        shape = shape,
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (colorOf != null) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(chipColor),
                    )
                }
                Text(
                    text = labelOf(option),
                    style = styles.consoleCaption,
                    color = if (isSelected) chipColor else AkColors.Text,
                )
            }
        }
    }
}

@Composable
private fun TwoFieldModal(
    title: String,
    field1Placeholder: String,
    field2Placeholder: String,
    saveLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var field1 by remember { mutableStateOf("") }
    var field2 by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.80f))
            .imePadding()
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
                title = title,
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )
            AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AkSearchBox(
                        query = field1,
                        onQueryChange = { field1 = it },
                        placeholder = field1Placeholder,
                    )
                    AkSearchBox(
                        query = field2,
                        onQueryChange = { field2 = it },
                        placeholder = field2Placeholder,
                    )
                    AkCommandRow(
                        command = saveLabel,
                        active = field1.isNotBlank() && field2.isNotBlank(),
                        onClick = { onSave(field1, field2) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusAppsPickerModal(
    apps: List<com.ak.launcher.feature.appmenu.InstalledApp>,
    blockedPackages: Set<String>,
    onTogglePackage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(apps, filter) {
        if (filter.isBlank()) apps
        else apps.filter { it.label.contains(filter.trim(), ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.80f))
            .clickable(onClick = onDismiss)
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "FOCUS GUARD APPS",
                statusTag = "${blockedPackages.size} PAUSED",
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )
            AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AkSearchBox(
                        query = filter,
                        onQueryChange = { filter = it },
                        placeholder = "FILTER APPS...",
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val blocked = app.packageName in blockedPackages
                            AkCommandRow(
                                command = app.label,
                                metaTag = if (blocked) "PAUSED" else "ALLOW",
                                isLockedOrRisky = blocked,
                                active = blocked,
                                onClick = { onTogglePackage(app.packageName) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmResetModal(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.82f))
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
                title = "CONFIRM RESET",
                statusTag = "RISKY",
                isLockedOrRisky = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )
            AkFramedPanel(modifier = Modifier.fillMaxWidth(), isLockedOrRisky = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Reset all settings, custom commands, macros, and learned vocabulary back to defaults?",
                        style = styles.consoleLine,
                        color = AkColors.Text,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AkCommandRow(
                            command = "Cancel",
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss,
                        )
                        AkCommandRow(
                            command = "Reset",
                            leadingIcon = Icons.Outlined.DeleteSweep,
                            isLockedOrRisky = true,
                            modifier = Modifier.weight(1f),
                            onClick = onConfirm,
                        )
                    }
                }
            }
        }
    }
}
