package com.ak.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.designsystem.AkLauncherTheme
import com.ak.launcher.core.system.AkAccessibilityService
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.core.system.DeviceTelemetryRepository
import com.ak.launcher.feature.notifications.AkCustomStatusBar
import com.ak.launcher.feature.notifications.NotificationRepository
import com.ak.launcher.feature.notifications.overlay.GlobalStatusOverlayCoordinator
import com.ak.launcher.feature.widgets.data.AppWidgetHostManager
import com.ak.launcher.navigation.AkNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var preferencesManager: PreferencesManager

    @Inject
    lateinit var appWidgetHostManager: AppWidgetHostManager

    @Inject
    lateinit var telemetryRepository: DeviceTelemetryRepository

    @Inject
    lateinit var notificationRepository: NotificationRepository

    private var pendingRoute by mutableStateOf<String?>(null)
    private var openShadeSignal by mutableIntStateOf(0)
    private var navigateHomeForShadeSignal by mutableIntStateOf(0)
    private var wantGlobalOverlayActive = true

    override fun onResume() {
        super.onResume()
        AkAccessibilityService.onLauncherForegroundChanged(true)
        GlobalStatusOverlayCoordinator.syncOverlayHosts(this, wantGlobalOverlayActive)
        notificationRepository.refreshAccessStatus()
    }

    override fun onPause() {
        AkAccessibilityService.onLauncherForegroundChanged(false)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        pendingRoute = intent?.getStringExtra(EXTRA_OPEN_ROUTE)

        setContent {
            val prefs by preferencesManager.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = preferencesManager.defaultSnapshot(),
            )
            LaunchedEffect(prefs.hideSystemStatusBar) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (prefs.hideSystemStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }

            val wantOverlay = prefs.statusBarEnabled ||
                (prefs.globalShadeOverlayEnabled && prefs.notificationPanelEnabled)
            LaunchedEffect(wantOverlay) {
                wantGlobalOverlayActive = wantOverlay
                GlobalStatusOverlayCoordinator.syncOverlayHosts(this@MainActivity, wantOverlay)
            }

            val globalBarShowing by GlobalStatusOverlayCoordinator.globalBarVisibleFlow.collectAsStateWithLifecycle()
            val showInLauncherBar = prefs.statusBarEnabled && !globalBarShowing
            val barResId = resources.getIdentifier("status_bar_height", "dimen", "android")
            val barPx = if (barResId > 0) resources.getDimensionPixelSize(barResId) else 0
            val barHeightDpInt = if (barPx > 0) {
                (barPx / resources.displayMetrics.density).toInt().coerceIn(28, 48)
            } else {
                28
            }
            val reserveCustomTopDp = if (prefs.statusBarEnabled && prefs.hideSystemStatusBar) barHeightDpInt else 0

            AkLauncherTheme(preferences = prefs) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AkNavHost(
                        themeMode = prefs.themeMode,
                        pendingRoute = pendingRoute,
                        onPendingRouteConsumed = { pendingRoute = null },
                        extraTopPaddingDp = reserveCustomTopDp,
                        openShadeSignal = openShadeSignal,
                        navigateHomeForShadeSignal = navigateHomeForShadeSignal,
                    )
                    if (showInLauncherBar) {
                        val telemetry by telemetryRepository.telemetryFlow.collectAsStateWithLifecycle(
                            initialValue = DeviceTelemetry(),
                        )
                        val barIcons by notificationRepository.statusBarIcons.collectAsStateWithLifecycle()
                        val groups by notificationRepository.groups.collectAsStateWithLifecycle()
                        val totalNotifs = groups.sumOf { it.entries.size }
                        val barPrefs = prefs.copy(
                            accentPreset = prefs.shadeAccentPreset ?: prefs.accentPreset,
                        )
                        AkLauncherTheme(preferences = barPrefs) {
                            AkCustomStatusBar(
                                telemetry = telemetry,
                                notificationIcons = barIcons,
                                totalNotificationCount = totalNotifs,
                                showNotificationIcons = prefs.statusBarShowNotifIcons,
                                heightDp = barHeightDpInt.dp,
                                opaqueCover = prefs.hideSystemStatusBar,
                                onStatusBarTap = {
                                    if (!GlobalStatusOverlayCoordinator.openBestGlobalPanel()) {
                                        openShadeSignal++
                                        navigateHomeForShadeSignal++
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .pointerInput(Unit) {
                                        var dragY = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { dragY = 0f },
                                            onVerticalDrag = { _, dy ->
                                                dragY += dy
                                                if (dragY > 56f) {
                                                    dragY = -999f
                                                    if (!GlobalStatusOverlayCoordinator.openBestGlobalPanel()) {
                                                        openShadeSignal++
                                                        navigateHomeForShadeSignal++
                                                    }
                                                }
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute = intent.getStringExtra(EXTRA_OPEN_ROUTE)
    }

    @Deprecated("Required to forward AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        appWidgetHostManager.onActivityResult(requestCode, resultCode)
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "ak_open_route"
    }
}
