package com.ak.launcher.feature.notifications.setup

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import com.ak.launcher.feature.notifications.ShizukuStatus
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemShadeSetupScreen(
    onBack: () -> Unit,
    viewModel: SystemShadeSetupViewModel = hiltViewModel(),
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val styles = LocalAkTextStyles.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val perms = uiState.permissions
    val prefs = uiState.preferences

    val phonePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshPermissions() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val anyGlobalOverlayActive = perms.accessibilityConnected || perms.drawOverAppsGranted
        AkWindowTitleBar(
            title = "AK // GLOBAL SHADE SETUP",
            statusTag = when {
                perms.accessibilityConnected -> "ACTIVE IN ALL APPS"
                perms.drawOverAppsGranted -> "OVERLAY ACTIVE"
                else -> "HOME FALLBACK"
            },
            active = anyGlobalOverlayActive,
            trailingActionIcon = Icons.AutoMirrored.Outlined.ArrowBack,
            onTrailingAction = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Privacy guarantee + behavior summary
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PRIVACY & BEHAVIOR GUARANTEE",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "ak luncher uses TYPE_ACCESSIBILITY_OVERLAY solely to render a thin pull-down strip over the status bar and open the System Log panel over any app.",
                        style = styles.consoleLine,
                        color = AkColors.Text,
                    )
                    Text(
                        text = "• Screen content reading (canRetrieveWindowContent): STRICTLY OFF\n" +
                            "• Accessibility tool declaration (isAccessibilityTool): NOT DECLARED\n" +
                            "• Close anytime with swipe up, Back button/gesture, or tapping outside.\n" +
                            "• When off: swipe down on Home still opens our System Log panel.",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                }
            }

            // Trigger controls
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "OVERLAY TRIGGER CONTROLS",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    AkCommandRow(
                        command = "Status-bar overlay trigger in every app",
                        metaTag = if (prefs.globalShadeOverlayEnabled) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Tune,
                        active = prefs.globalShadeOverlayEnabled,
                        onClick = { viewModel.setGlobalShadeOverlayEnabled(!prefs.globalShadeOverlayEnabled) },
                    )
                    Text(
                        text = "TRIGGER STRIP HEIGHT (${prefs.shadeTriggerHeightDp}dp)",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    Slider(
                        value = prefs.shadeTriggerHeightDp.toFloat(),
                        onValueChange = { viewModel.setTriggerHeightDp(it.roundToInt()) },
                        valueRange = 16f..56f,
                        colors = SliderDefaults.colors(
                            thumbColor = AkColors.Cyan,
                            activeTrackColor = AkColors.Cyan,
                            inactiveTrackColor = AkColors.Line,
                        ),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(20 to "SLIM 20dp", 28 to "NORMAL 28dp", 38 to "TALL 38dp", 48 to "WIDE 48dp").forEach { (dp, label) ->
                            val selected = prefs.shadeTriggerHeightDp == dp
                            val shape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)
                            Text(
                                text = label,
                                style = styles.consoleCaption,
                                color = if (selected) AkColors.Cyan else AkColors.Text,
                                modifier = Modifier
                                    .clip(shape)
                                    .background(if (selected) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
                                    .border(0.9.dp, if (selected) AkColors.Cyan else AkColors.Line, shape)
                                    .clickable { viewModel.setTriggerHeightDp(dp) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Text(
                        text = "PANEL TRANSPARENCY (${prefs.shadeTransparencyPercent}%)",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    Slider(
                        value = prefs.shadeTransparencyPercent.toFloat(),
                        onValueChange = { viewModel.setShadeTransparencyPercent(it.roundToInt()) },
                        valueRange = 0f..55f,
                        colors = SliderDefaults.colors(
                            thumbColor = AkColors.Cyan,
                            activeTrackColor = AkColors.Cyan,
                            inactiveTrackColor = AkColors.Line,
                        ),
                    )

                    Text(
                        text = "PANEL ACCENT",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (listOf<AccentPreset?>(null) + AccentPreset.entries).forEach { preset ->
                            val selected = prefs.shadeAccentPreset == preset
                            val chipColor = Color(preset?.colorHex ?: prefs.accentPreset.colorHex)
                            val shape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)
                            Row(
                                modifier = Modifier
                                    .clip(shape)
                                    .background(if (selected) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
                                    .border(0.9.dp, if (selected) chipColor else AkColors.Line, shape)
                                    .clickable { viewModel.setShadeAccentPreset(preset) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(modifier = Modifier.size(8.dp).background(chipColor))
                                Text(
                                    text = preset?.label ?: "Theme Sync",
                                    style = styles.consoleCaption,
                                    color = if (selected) chipColor else AkColors.Text,
                                )
                            }
                        }
                    }

                    Text(
                        text = "QUICK SETTINGS COLUMNS (${prefs.shadeQsColumns} COL)",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(3, 4, 5).forEach { cols ->
                            val selected = prefs.shadeQsColumns == cols
                            val shape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)
                            Text(
                                text = "$cols COL",
                                style = styles.consoleCaption,
                                color = if (selected) AkColors.Cyan else AkColors.Text,
                                modifier = Modifier
                                    .clip(shape)
                                    .background(if (selected) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
                                    .border(0.9.dp, if (selected) AkColors.Cyan else AkColors.Line, shape)
                                    .clickable { viewModel.setShadeQsColumns(cols) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    AkCommandRow(
                        command = "Shade vibration & haptic feedback",
                        metaTag = if (prefs.shadeVibrationEnabled) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Vibration,
                        active = prefs.shadeVibrationEnabled,
                        onClick = { viewModel.setShadeVibrationEnabled(!prefs.shadeVibrationEnabled) },
                    )
                    AkCommandRow(
                        command = "Compact pull-handle in fullscreen games & video",
                        metaTag = if (prefs.shadeCompactInFullscreen) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Tune,
                        active = prefs.shadeCompactInFullscreen,
                        onClick = { viewModel.setShadeCompactInFullscreen(!prefs.shadeCompactInFullscreen) },
                    )
                    AkCommandRow(
                        command = "Allow quick controls on Lock Screen",
                        metaTag = if (prefs.shadeAllowOnLockScreen) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Lock,
                        active = prefs.shadeAllowOnLockScreen,
                        onClick = { viewModel.setShadeAllowOnLockScreen(!prefs.shadeAllowOnLockScreen) },
                    )
                    AkCommandRow(
                        command = "Custom HUD Status Bar (Notif Icons, Dual-SIM, Battery+WiFi Circle, Right Clock)",
                        metaTag = if (prefs.statusBarEnabled) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Tune,
                        active = prefs.statusBarEnabled,
                        onClick = { viewModel.setStatusBarEnabled(!prefs.statusBarEnabled) },
                    )
                    AkCommandRow(
                        command = "Hide System Status Bar (Replace Across Apps via Overlay)",
                        metaTag = if (prefs.hideSystemStatusBar) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Lock,
                        active = prefs.hideSystemStatusBar,
                        onClick = { viewModel.setHideSystemStatusBar(!prefs.hideSystemStatusBar) },
                    )
                    AkCommandRow(
                        command = "Left Notification Icons in Custom Status Bar",
                        metaTag = if (prefs.statusBarShowNotifIcons) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Notifications,
                        active = prefs.statusBarShowNotifIcons,
                        onClick = { viewModel.setStatusBarShowNotifIcons(!prefs.statusBarShowNotifIcons) },
                    )
                    Text(
                        text = "PANEL ACTION BAR POSITION",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PanelActionBarPosition.entries.forEach { pos ->
                            val selected = prefs.panelActionBarPosition == pos
                            val shape = NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)
                            Text(
                                text = pos.label.uppercase(),
                                style = styles.consoleCaption,
                                color = if (selected) AkColors.Cyan else AkColors.Text,
                                modifier = Modifier
                                    .clip(shape)
                                    .background(if (selected) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
                                    .border(0.9.dp, if (selected) AkColors.Cyan else AkColors.Line, shape)
                                    .clickable { viewModel.setPanelActionBarPosition(pos) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    if (perms.accessibilityConnected || perms.drawOverAppsGranted) {
                        AkCommandRow(
                            command = "Test Global Overlay Panel Now",
                            metaTag = "OPEN",
                            leadingIcon = Icons.Outlined.PlayArrow,
                            active = true,
                            onClick = { viewModel.previewGlobalPanel() },
                        )
                    }
                }
            }

            // Step 1: Allow restricted settings (Android 13+ / API 33+)
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (perms.needsRestrictedSettingsStep) {
                            "STEP 1 // ALLOW RESTRICTED SETTINGS (ANDROID 13+)"
                        } else {
                            "STEP 1 // RESTRICTED SETTINGS NOTE"
                        },
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "When sideloaded from APK/GitHub (Android ${Build.VERSION.RELEASE}), Android locks Accessibility and Notification toggles until you unlock Restricted Settings once:",
                        style = styles.consoleLine,
                        color = AkColors.Text,
                    )
                    Text(
                        text = "1. Tap 'Open App Info' below.\n" +
                            "2. Tap the ⋮ (three-dot menu) in the top-right corner.\n" +
                            "3. Tap 'Allow restricted settings' and confirm with PIN or fingerprint.\n" +
                            "4. Return here to turn on the services in Steps 2–5.",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    AkCommandRow(
                        command = "Open App Info (⋮ → Allow restricted settings)",
                        metaTag = "APP INFO",
                        leadingIcon = Icons.Outlined.Lock,
                        active = true,
                        onClick = viewModel::openAppInfoForRestrictedSettings,
                    )
                }
            }

            // Step 2: Accessibility Overlay Service (Recommended - covers system status bar in every app)
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STEP 2 // ACCESSIBILITY OVERLAY (RECOMMENDED)",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "Best option: covers Android's status bar across ALL apps, lets you pull down the notification bar anywhere, and enables Lock & Power menu. Never reads screen content.",
                        style = styles.consoleLine,
                        color = AkColors.SoftCyan,
                    )
                    AkCommandRow(
                        command = if (perms.overlaySupported) {
                            "Enable 'ak luncher Status Bar & Panel Overlay'"
                        } else {
                            "Requires Android 5.1+ (use Display Over Other Apps below)"
                        },
                        metaTag = if (perms.accessibilityConnected) "CONNECTED" else "ENABLE",
                        leadingIcon = Icons.Outlined.Settings,
                        active = perms.accessibilityConnected,
                        onClick = viewModel::openAccessibilitySettings,
                    )
                }
            }

            // Step 2B: Display Over Other Apps (1-Tap Alternative Overlay Service)
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STEP 2B // DISPLAY OVER OTHER APPS (1-TAP ALT)",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "Alternative foreground overlay via SYSTEM_ALERT_WINDOW so our HUD Notification Bar still runs across external apps without Restricted Settings.",
                        style = styles.consoleLine,
                        color = AkColors.SoftCyan,
                    )
                    AkCommandRow(
                        command = "Allow Display Over Other Apps",
                        metaTag = if (perms.drawOverAppsGranted) "GRANTED" else "ALLOW",
                        leadingIcon = Icons.Outlined.Tune,
                        active = perms.drawOverAppsGranted,
                        onClick = viewModel::openOverlayPermissionSettings,
                    )
                }
            }

            // Step 3: Notification Access
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STEP 3 // NOTIFICATION LISTENER (OPTIONAL)",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "Lets the shade show, filter (ALL/REPLIES/ONGOING), copy, mute, reply to, and dismiss active notifications, plus show active track info. Tiles and sliders still work without it.",
                        style = styles.consoleLine,
                        color = AkColors.SoftCyan,
                    )
                    AkCommandRow(
                        command = "Enable Notification Access",
                        metaTag = if (perms.notificationAccessGranted) "GRANTED" else "SETTINGS",
                        leadingIcon = Icons.Outlined.Notifications,
                        active = perms.notificationAccessGranted,
                        onClick = viewModel::openNotificationListenerSettings,
                    )
                }
            }

            // Step 4: Modify System Settings
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STEP 4 // MODIFY SYSTEM SETTINGS (OPTIONAL)",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "Allows Brightness, Auto-Brightness, and Auto-Rotate controls in the custom panel to update system-wide device settings across all apps.",
                        style = styles.consoleLine,
                        color = AkColors.SoftCyan,
                    )
                    AkCommandRow(
                        command = "Allow Modify System Settings (WRITE_SETTINGS)",
                        metaTag = if (perms.writeSettingsGranted) "GRANTED" else "SETTINGS",
                        leadingIcon = Icons.Outlined.Brightness6,
                        active = perms.writeSettingsGranted,
                        onClick = viewModel::openWriteSettingsPermission,
                    )
                }
            }

            // Step 5: Do Not Disturb Access
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STEP 5 // DO NOT DISTURB POLICY (OPTIONAL)",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "Allows toggling Do Not Disturb directly and cycling the Ringer tile cleanly into SILENT mode on Android 7+.",
                        style = styles.consoleLine,
                        color = AkColors.SoftCyan,
                    )
                    AkCommandRow(
                        command = "Allow Do Not Disturb Policy Access",
                        metaTag = if (perms.dndPolicyGranted) "GRANTED" else "SETTINGS",
                        leadingIcon = Icons.Outlined.DoNotDisturbOn,
                        active = perms.dndPolicyGranted,
                        onClick = viewModel::openDndPolicySettings,
                    )
                }
            }

            // Step 5B: Optional Phone State for Dual-SIM & Per-SIM Signal Strength
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STEP 5B // DUAL-SIM & SIGNAL TELEMETRY (OPTIONAL)",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "Shows real SIM 1 / SIM 2 strength bars in one column and highlights whichever SIM has mobile data active. If denied, the bar falls back cleanly to single-carrier signal mode.",
                        style = styles.consoleLine,
                        color = AkColors.SoftCyan,
                    )
                    AkCommandRow(
                        command = "Allow Read Phone State (Dual-SIM Signal)",
                        metaTag = if (perms.phoneStateGranted) "GRANTED" else "REQUEST",
                        leadingIcon = Icons.Outlined.Tune,
                        active = perms.phoneStateGranted,
                        onClick = { phonePermLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) },
                    )
                }
            }

            // Step 6: Optional Shizuku Direct Switching + QS Customization note
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STEP 6 // OPTIONAL SHIZUKU DIRECT SWITCHING",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                    Text(
                        text = "Without Shizuku, Wi-Fi, Mobile Data, Bluetooth, Airplane Mode, Hotspot, Location, NFC, Battery Saver, and Dark Mode safely open their real Android settings page. With Shizuku active, ak luncher switches them directly inside the shade. Long-press any QS tile or slider label to jump to its Settings, or tap EDIT QS to reorder, add, and remove tiles.",
                        style = styles.consoleLine,
                        color = AkColors.SoftCyan,
                    )
                    val shzPrompt = when (perms.shizukuStatus) {
                        ShizukuStatus.UNSUPPORTED -> "Requires Android 6.0+ (Settings fallback active)"
                        ShizukuStatus.NOT_INSTALLED -> "Open / Install Shizuku App"
                        ShizukuStatus.NOT_RUNNING -> "Start Shizuku Service in Shizuku App"
                        ShizukuStatus.PERMISSION_REQUIRED -> "Authorize ak luncher in Shizuku"
                        ShizukuStatus.READY -> "Shizuku Direct Switching Active"
                    }
                    AkCommandRow(
                        command = shzPrompt,
                        metaTag = perms.shizukuStatus.label,
                        leadingIcon = Icons.Outlined.Terminal,
                        active = perms.shizukuStatus == ShizukuStatus.READY,
                        isLockedOrRisky = perms.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED,
                        onClick = viewModel::requestOrOpenShizuku,
                    )
                }
            }
        }
    }
}
