package com.ak.launcher.feature.notifications.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.MainActivity
import com.ak.launcher.core.database.dao.HomeWidgetDao
import com.ak.launcher.core.database.dao.PinnedAppDao
import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.database.entity.QuickNoteEntity
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.system.AkAccessibilityService
import com.ak.launcher.core.system.DeviceActionController
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.core.system.DeviceTelemetryRepository
import com.ak.launcher.core.designsystem.AkLauncherTheme
import com.ak.launcher.feature.keyboard.AkHaptics
import com.ak.launcher.feature.notifications.AkCustomStatusBar
import com.ak.launcher.feature.notifications.NotificationEntryModel
import com.ak.launcher.feature.notifications.NotificationFilterTab
import com.ak.launcher.feature.notifications.NotificationPanelSheet
import com.ak.launcher.feature.notifications.NotificationRepository
import com.ak.launcher.feature.notifications.NotificationShadeLogic
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import com.ak.launcher.feature.notifications.PanelActionId
import com.ak.launcher.feature.notifications.PanelActionSpecRegistry
import com.ak.launcher.feature.notifications.QsDispatchOutcome
import com.ak.launcher.feature.notifications.QsTileId
import com.ak.launcher.feature.notifications.QsTileSpecRegistry
import com.ak.launcher.feature.notifications.ShizukuStatus
import com.ak.launcher.feature.notifications.SnoozedNotificationModel
import com.ak.launcher.feature.notifications.SystemControlsSnapshot
import com.ak.launcher.feature.notifications.SystemPanelController
import com.ak.launcher.feature.widgets.data.MediaControlRepository
import com.ak.launcher.feature.widgets.data.MediaControlState
import com.ak.launcher.navigation.AkRoute
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ShadeOverlayEntryPoint {
    fun preferencesManager(): PreferencesManager
    fun notificationRepository(): NotificationRepository
    fun systemPanelController(): SystemPanelController
    fun actionController(): DeviceActionController
    fun telemetryRepository(): DeviceTelemetryRepository
    fun mediaControlRepository(): MediaControlRepository
    fun akHaptics(): AkHaptics
    fun homeWidgetDao(): HomeWidgetDao
    fun pinnedAppDao(): PinnedAppDao
}

/**
 * Manages the global status-bar trigger/bar and draggable System Log overlay.
 * Supports BOTH `TYPE_ACCESSIBILITY_OVERLAY` (API 22+ inside [AkAccessibilityService])
 * and `TYPE_APPLICATION_OVERLAY` / `TYPE_PHONE` fallback inside [AkStatusOverlayService].
 */
class GlobalShadeOverlayHost(
    private val serviceContext: Context,
    private val useAccessibilityOverlay: Boolean = true,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val hostScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val windowManager = serviceContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val keyguardManager = serviceContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    private val entryPoint = EntryPointAccessors.fromApplication(
        serviceContext.applicationContext,
        ShadeOverlayEntryPoint::class.java,
    )
    private val preferencesManager = entryPoint.preferencesManager()
    private val notificationRepository = entryPoint.notificationRepository()
    private val systemPanelController = entryPoint.systemPanelController()
    private val actionController = entryPoint.actionController()
    private val telemetryRepository = entryPoint.telemetryRepository()
    private val mediaControlRepository = entryPoint.mediaControlRepository()
    private val akHaptics = entryPoint.akHaptics()
    private val homeWidgetDao = entryPoint.homeWidgetDao()
    private val pinnedAppDao = entryPoint.pinnedAppDao()

    private val currentPrefs = MutableStateFlow(preferencesManager.defaultSnapshot())
    private val currentTelemetry = MutableStateFlow(DeviceTelemetry())
    private val currentControls = MutableStateFlow(SystemControlsSnapshot())
    private val currentMedia = MutableStateFlow(MediaControlState())
    private val currentFilterTab = MutableStateFlow(NotificationFilterTab.ALL)
    private val currentLockScreenActive = MutableStateFlow(false)

    private var triggerView: FrameLayout? = null
    private var triggerComposeView: ComposeView? = null
    private var triggerLifecycleOwner: OverlayLifecycleOwner? = null
    private var triggerTelemetryJob: Job? = null
    private var panelRoot: ShadeRootFrameLayout? = null
    private var scrimView: View? = null
    private var sheetWrapper: FrameLayout? = null
    private var panelLayoutParams: WindowManager.LayoutParams? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var panelCollectorsJob: Job? = null
    private var activeAnimator: Animator? = null
    private var animationToken = 0L
    private var panelHeightPx: Float = 1f
    private var isDismissing = false
    private var isDestroyed = false
    private var isStarted = false
    private var isScreenInteractive = true
    private var isFullscreenImmersive = false
    private var measuredTopBarInsetPx = 0
    private val activeStatusBarHeightDp = MutableStateFlow(28)
    private var triggerSlopMultiplier = 1.0f
    private var attachRetryCount = 0
    private var attachRetryRunnable: Runnable? = null
    private var systemEventReceiver: BroadcastReceiver? = null

    fun start() {
        if (!isSupportedOnDevice() || isStarted) return
        isStarted = true
        registerSystemEventReceiver()
        notificationRepository.refreshAccessStatus()
        hostScope.launch {
            preferencesManager.preferencesFlow.collectLatest { prefs ->
                val prev = currentPrefs.value
                currentPrefs.value = prefs

                val shouldAttachTrigger = prefs.statusBarEnabled ||
                    (prefs.globalShadeOverlayEnabled && prefs.notificationPanelEnabled)
                when {
                    shouldAttachTrigger && triggerView == null -> attachTriggerStrip(prefs)
                    !shouldAttachTrigger && triggerView != null -> removeTriggerStrip()
                    shouldAttachTrigger -> {
                        if (prev.shadeTriggerHeightDp != prefs.shadeTriggerHeightDp ||
                            prev.shadeCompactInFullscreen != prefs.shadeCompactInFullscreen ||
                            prev.statusBarEnabled != prefs.statusBarEnabled ||
                            prev.hideSystemStatusBar != prefs.hideSystemStatusBar ||
                            !prev.globalShadeOverlayEnabled || !prev.notificationPanelEnabled
                        ) {
                            updateTriggerGeometry()
                        }
                        syncTriggerStatusBarVisibility()
                    }
                }
            }
        }
    }

    fun isSupportedOnDevice(): Boolean = if (useAccessibilityOverlay) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1
    } else {
        true
    }

    fun isOverlayShowing(): Boolean = panelRoot != null

    fun ensureTriggerAttached() {
        if (!isSupportedOnDevice() || isDestroyed) return
        mainHandler.post {
            if (isDestroyed) return@post
            val prefs = currentPrefs.value
            if (prefs.globalShadeOverlayEnabled && prefs.notificationPanelEnabled && triggerView == null) {
                attachTriggerStrip(prefs)
            }
        }
    }

    fun onConfigurationChanged(newConfig: Configuration) {
        if (!isSupportedOnDevice() || isDestroyed) return
        mainHandler.post {
            if (isDestroyed) return@post
            val isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (!isLandscape && isFullscreenImmersive) {
                isFullscreenImmersive = false
            }
            updateTriggerGeometry(explicitLandscape = isLandscape)
            syncTriggerStatusBarVisibility()
            resizeOpenPanelForOrientation(isLandscape)
        }
    }

    fun onLauncherForegroundChanged(inForeground: Boolean) {
        if (!isSupportedOnDevice() || isDestroyed) return
        mainHandler.post {
            if (isDestroyed) return@post
            if (inForeground && isFullscreenImmersive) {
                isFullscreenImmersive = false
            }
            updateTriggerGeometry()
            syncTriggerStatusBarVisibility()
        }
    }

    fun openProgrammatically(): Boolean {
        if (!isSupportedOnDevice() || isDestroyed) return false
        mainHandler.post {
            if (isDestroyed || panelRoot != null) return@post
            showPanelWindow(initialTranslationFraction = -1f)
            animateSheetTo(targetTranslationY = 0f, dismissOnEnd = false, interactiveWhenOpen = true)
        }
        return true
    }

    fun destroy() {
        isDestroyed = true
        attachRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        attachRetryRunnable = null
        mainHandler.removeCallbacksAndMessages(null)
        activeAnimator?.cancel()
        unregisterSystemEventReceiver()
        detachPanelImmediately()
        removeTriggerStrip()
        hostScope.cancel()
    }

    private fun isDeviceLocked(): Boolean {
        return runCatching {
            val km = keyguardManager ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                km.isDeviceLocked || km.isKeyguardLocked
            } else {
                km.isKeyguardLocked
            }
        }.getOrDefault(false)
    }

    private fun isLandscapeNow(): Boolean {
        return serviceContext.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    private fun registerSystemEventReceiver() {
        if (systemEventReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        mainHandler.post {
                            isScreenInteractive = false
                            detachPanelImmediately()
                            syncTriggerStatusBarVisibility()
                        }
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        mainHandler.post {
                            isScreenInteractive = true
                            syncTriggerStatusBarVisibility()
                        }
                    }
                    Intent.ACTION_USER_PRESENT -> {
                        mainHandler.post {
                            isScreenInteractive = true
                            currentLockScreenActive.value = false
                            ensureTriggerAttached()
                            syncTriggerStatusBarVisibility()
                            if (panelRoot != null) {
                                currentControls.value = systemPanelController.readSnapshot()
                                notificationRepository.refreshAccessStatus()
                            }
                        }
                    }
                    Intent.ACTION_CONFIGURATION_CHANGED -> {
                        onConfigurationChanged(serviceContext.resources.configuration)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(serviceContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
            systemEventReceiver = receiver
        }
    }

    private fun unregisterSystemEventReceiver() {
        val r = systemEventReceiver ?: return
        systemEventReceiver = null
        runCatching { serviceContext.unregisterReceiver(r) }
    }

    private fun computeCurrentTriggerGeometry(
        prefs: LauncherPreferences,
        isLandscape: Boolean = isLandscapeNow(),
    ): ShadeTriggerGeometry {
        val density = serviceContext.resources.displayMetrics.density
        val requestedPx = (prefs.shadeTriggerHeightDp * density).roundToInt()
        val effectiveBarPx = readStatusBarHeightPx()
        activeStatusBarHeightDp.value = (effectiveBarPx / density).roundToInt().coerceIn(24, 48)
        val (screenW, _) = resolveScreenSizePx()
        return GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = screenW,
            requestedHeightPx = requestedPx,
            statusBarHeightPx = effectiveBarPx,
            density = density,
            isLandscape = isLandscape,
            isFullscreenImmersive = isFullscreenImmersive,
            compactInFullscreen = prefs.shadeCompactInFullscreen,
            fullWidthCustomStatusBar = prefs.statusBarEnabled,
        )
    }

    private fun shouldShowCustomStatusBarOverlay(prefs: LauncherPreferences = currentPrefs.value): Boolean {
        if (!prefs.statusBarEnabled) return false
        if (prefs.shadeCompactInFullscreen && isFullscreenImmersive) return false
        return isScreenInteractive
    }

    private fun startTriggerTelemetryIfNeeded() {
        if (!shouldShowCustomStatusBarOverlay() || triggerView == null || isDestroyed) {
            triggerTelemetryJob?.cancel()
            triggerTelemetryJob = null
            return
        }
        if (triggerTelemetryJob?.isActive == true) return
        triggerTelemetryJob = hostScope.launch {
            telemetryRepository.telemetryFlow.collectLatest { t ->
                currentTelemetry.value = t
            }
        }
    }

    private fun syncTriggerStatusBarVisibility() {
        val show = shouldShowCustomStatusBarOverlay() && triggerView != null
        triggerComposeView?.visibility = if (show) View.VISIBLE else View.GONE
        if (useAccessibilityOverlay) {
            AkAccessibilityService.setGlobalStatusBarShowing(show)
            GlobalStatusOverlayCoordinator.updateAccessibilityOverlayVisible(show)
        } else {
            GlobalStatusOverlayCoordinator.updateAppOverlayVisible(show)
        }
        if (show) {
            triggerComposeView?.requestLayout()
            triggerView?.requestLayout()
            notificationRepository.refreshAccessStatus()
            startTriggerTelemetryIfNeeded()
        } else {
            triggerTelemetryJob?.cancel()
            triggerTelemetryJob = null
        }
    }

    private fun attachTriggerStrip(prefs: LauncherPreferences) {
        if (!isSupportedOnDevice() || isDestroyed) return
        val wm = windowManager ?: return
        if (triggerView != null) return

        val geom = computeCurrentTriggerGeometry(prefs)
        triggerSlopMultiplier = geom.touchSlopMultiplier
        val compactNow = isFullscreenImmersive && prefs.shadeCompactInFullscreen
        val useFullWidth = prefs.statusBarEnabled && !compactNow
        val params = Api22OverlayParams.createTriggerParams(
            widthPx = geom.widthPx,
            heightPx = geom.heightPx,
            useFullWidth = useFullWidth,
            useAccessibilityOverlay = useAccessibilityOverlay,
        )
        val baseSlop = ViewConfiguration.get(serviceContext).scaledTouchSlop.toFloat()

        val trigger = object : FrameLayout(serviceContext) {
            private var downX = 0f
            private var downY = 0f
            private var dragging = false
            private var velocityTracker: VelocityTracker? = null

            override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

            override fun onTouchEvent(event: MotionEvent): Boolean {
                val latestPrefs = currentPrefs.value
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        if (!latestPrefs.shadeAllowOnLockScreen && isDeviceLocked()) {
                            return false
                        }
                        downX = event.rawX
                        downY = event.rawY
                        dragging = false
                        velocityTracker?.recycle()
                        velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        velocityTracker?.addMovement(event)
                        val dy = event.rawY - downY
                        val dx = event.rawX - downX
                        val effectiveSlop = baseSlop * triggerSlopMultiplier
                        if (!dragging && GlobalShadeDragMath.shouldBeginPullDown(dx, dy, effectiveSlop)) {
                            dragging = true
                            akHaptics.tap(latestPrefs.shadeVibrationEnabled)
                            showPanelWindow(initialTranslationFraction = -1f)
                            applyPanelTranslation(
                                GlobalShadeDragMath.computePullDownTranslationY(event.rawY, panelHeightPx),
                            )
                        } else if (dragging) {
                            applyPanelTranslation(
                                GlobalShadeDragMath.computePullDownTranslationY(event.rawY, panelHeightPx),
                            )
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val isCancel = event.actionMasked == MotionEvent.ACTION_CANCEL
                        velocityTracker?.addMovement(event)
                        velocityTracker?.computeCurrentVelocity(1000)
                        val velY = velocityTracker?.yVelocity ?: 0f
                        velocityTracker?.recycle()
                        velocityTracker = null

                        if (dragging) {
                            val dy = event.rawY - downY
                            val snapOpen = GlobalShadeDragMath.shouldSnapOpenAfterPullDown(
                                dragDistanceY = dy,
                                panelHeightPx = panelHeightPx,
                                velocityYPxPerSec = velY,
                                isCancelAction = isCancel,
                            )
                            if (snapOpen) {
                                akHaptics.tap(latestPrefs.shadeVibrationEnabled)
                                animateSheetTo(
                                    targetTranslationY = 0f,
                                    dismissOnEnd = false,
                                    interactiveWhenOpen = true,
                                )
                            } else {
                                isDismissing = true
                                animateSheetTo(
                                    targetTranslationY = -panelHeightPx,
                                    dismissOnEnd = true,
                                    interactiveWhenOpen = false,
                                )
                            }
                        }
                        dragging = false
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }

        val triggerOwner = OverlayLifecycleOwner()
        triggerLifecycleOwner = triggerOwner
        triggerOwner.attachTo(trigger)
        trigger.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        trigger.fitsSystemWindows = false

        val barComposeView = ComposeView(serviceContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            visibility = if (shouldShowCustomStatusBarOverlay(prefs)) View.VISIBLE else View.GONE
            setContent {
                val p by currentPrefs.collectAsStateWithLifecycle(initialValue = LauncherPreferences())
                val t by currentTelemetry.collectAsStateWithLifecycle()
                val icons by notificationRepository.statusBarIcons.collectAsStateWithLifecycle()
                val rawGroups by notificationRepository.groups.collectAsStateWithLifecycle()
                val muted by notificationRepository.mutedPackages.collectAsStateWithLifecycle()
                val barHeightInt by activeStatusBarHeightDp.collectAsStateWithLifecycle()
                val totalNotifs = rawGroups.filter { it.packageName !in muted }.sumOf { it.entries.size }
                val effectivePrefs = p.copy(accentPreset = p.shadeAccentPreset ?: p.accentPreset)
                AkLauncherTheme(preferences = effectivePrefs) {
                    AkCustomStatusBar(
                        telemetry = t,
                        notificationIcons = icons,
                        totalNotificationCount = totalNotifs,
                        showNotificationIcons = p.statusBarShowNotifIcons,
                        heightDp = barHeightInt.dp,
                        opaqueCover = true,
                    )
                }
            }
        }
        triggerOwner.attachTo(barComposeView)
        triggerComposeView = barComposeView
        trigger.addView(
            barComposeView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        trigger.contentDescription = "ak luncher status bar pull-down trigger"
        trigger.setOnApplyWindowInsetsListener { v, insets ->
            val measuredTop = readMaxTopCutoutOrStatusInset(insets)
            if (measuredTop > 0 && measuredTop != measuredTopBarInsetPx) {
                measuredTopBarInsetPx = measuredTop
                mainHandler.post { updateTriggerGeometry() }
            }
            val hidden = shouldCompactForExternalLandscapeFullscreen(insets)
            if (hidden != isFullscreenImmersive) {
                isFullscreenImmersive = hidden
                mainHandler.post {
                    updateTriggerGeometry()
                    syncTriggerStatusBarVisibility()
                }
            }
            v.onApplyWindowInsets(insets)
        }
        trigger.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    runCatching { v.requestApplyInsets() }
                }

                override fun onViewDetachedFromWindow(v: View) {
                    if (triggerView === v) {
                        triggerTelemetryJob?.cancel()
                        triggerTelemetryJob = null
                        triggerLifecycleOwner?.destroy()
                        triggerLifecycleOwner = null
                        triggerComposeView = null
                        triggerView = null
                        if (useAccessibilityOverlay) {
                            AkAccessibilityService.setGlobalStatusBarShowing(false)
                            GlobalStatusOverlayCoordinator.updateAccessibilityOverlayVisible(false)
                        } else {
                            GlobalStatusOverlayCoordinator.updateAppOverlayVisible(false)
                        }
                    }
                }
            },
        )

        triggerOwner.moveToResumed()

        val added = runCatching {
            wm.addView(trigger, params)
            triggerView = trigger
            attachRetryCount = 0
            attachRetryRunnable?.let { mainHandler.removeCallbacks(it) }
            attachRetryRunnable = null
            syncTriggerStatusBarVisibility()
            true
        }.getOrDefault(false)

        if (!added) {
            triggerComposeView = null
            triggerLifecycleOwner?.destroy()
            triggerLifecycleOwner = null
            scheduleTriggerAttachRetry()
        }
    }

    private fun scheduleTriggerAttachRetry() {
        if (isDestroyed || attachRetryCount >= 3) return
        attachRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        val delayMs = when (attachRetryCount) {
            0 -> 450L
            1 -> 1200L
            else -> 2500L
        }
        attachRetryCount++
        val runnable = Runnable {
            attachRetryRunnable = null
            ensureTriggerAttached()
        }
        attachRetryRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun shouldCompactForExternalLandscapeFullscreen(insets: WindowInsets): Boolean {
        if (AkAccessibilityService.isLauncherInForeground) return false
        if (!isLandscapeNow()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Api30Insets.isFullSystemBarsHidden(insets)
        }
        return false
    }

    private fun readMaxTopCutoutOrStatusInset(insets: WindowInsets): Int {
        var top = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            top = maxOf(top, Api28CutoutSupport.safeInsetTop(insets))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            top = maxOf(top, Api30Insets.ignoringVisibilityStatusTop(insets))
        }
        return top
    }

    private fun updateTriggerGeometry(explicitLandscape: Boolean = isLandscapeNow()) {
        if (!isSupportedOnDevice() || isDestroyed) return
        val wm = windowManager ?: return
        val trigger = triggerView ?: return
        val lp = (trigger.layoutParams as? WindowManager.LayoutParams) ?: return
        val prefs = currentPrefs.value
        val geom = computeCurrentTriggerGeometry(prefs, isLandscape = explicitLandscape)
        triggerSlopMultiplier = geom.touchSlopMultiplier
        val compactNow = isFullscreenImmersive && prefs.shadeCompactInFullscreen
        val useFullWidth = prefs.statusBarEnabled && !compactNow
        val targetWidth = if (useFullWidth) WindowManager.LayoutParams.MATCH_PARENT else geom.widthPx
        val targetGravity = Gravity.TOP or if (useFullWidth) Gravity.START else Gravity.CENTER_HORIZONTAL
        if (lp.width == targetWidth && lp.height == geom.heightPx && lp.gravity == targetGravity) return
        lp.width = targetWidth
        lp.height = geom.heightPx
        lp.gravity = targetGravity
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Api30LayoutParams.applyEdgeToEdge(lp)
        }
        runCatching { wm.updateViewLayout(trigger, lp) }
    }

    private fun removeTriggerStrip() {
        attachRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        attachRetryRunnable = null
        triggerTelemetryJob?.cancel()
        triggerTelemetryJob = null
        if (useAccessibilityOverlay) {
            AkAccessibilityService.setGlobalStatusBarShowing(false)
            GlobalStatusOverlayCoordinator.updateAccessibilityOverlayVisible(false)
        } else {
            GlobalStatusOverlayCoordinator.updateAppOverlayVisible(false)
        }
        val wm = windowManager ?: return
        val view = triggerView ?: return
        triggerView = null
        triggerComposeView = null
        runCatching { wm.removeViewImmediate(view) }
        triggerLifecycleOwner?.destroy()
        triggerLifecycleOwner = null
    }

    private fun readStatusBarHeightPx(): Int {
        val density = serviceContext.resources.displayMetrics.density
        val resId = serviceContext.resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarPx = if (resId > 0) serviceContext.resources.getDimensionPixelSize(resId) else 0
        val metricsTopPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager?.let { Api30WindowMetrics.topStatusAndCutoutPx(it) } ?: 0
        } else {
            0
        }
        return maxOf(statusBarPx, metricsTopPx, measuredTopBarInsetPx, (24f * density).roundToInt())
    }

    private fun resolveScreenSizePx(): Pair<Int, Int> {
        val wm = windowManager
        if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Api30WindowMetrics.sizePx(wm)
        }
        val dm = serviceContext.resources.displayMetrics
        return dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
    }

    private fun resizeOpenPanelForOrientation(isLandscape: Boolean) {
        val wrapper = sheetWrapper ?: return
        if (panelRoot == null) return
        val (screenW, screenH) = resolveScreenSizePx()
        val density = serviceContext.resources.displayMetrics.density
        val nextHeight = GlobalShadeDragMath.computeSheetHeightPx(screenH, isLandscape)
        val nextWidth = GlobalShadeDragMath.computeSheetWidthPx(screenW, density, isLandscape)
        panelHeightPx = nextHeight.toFloat()
        wrapper.layoutParams = FrameLayout.LayoutParams(
            nextWidth,
            nextHeight,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL,
        )
        if (!isDismissing && wrapper.translationY > 0f) {
            applyPanelTranslation(0f)
        } else if (wrapper.translationY < -panelHeightPx) {
            applyPanelTranslation(-panelHeightPx)
        }
    }

    private fun showPanelWindow(initialTranslationFraction: Float) {
        if (!isSupportedOnDevice() || isDestroyed) return
        val wm = windowManager ?: return
        if (panelRoot != null) return
        isDismissing = false

        val isLandscape = isLandscapeNow()
        val (screenW, screenH) = resolveScreenSizePx()
        val density = serviceContext.resources.displayMetrics.density
        val sheetHeight = GlobalShadeDragMath.computeSheetHeightPx(screenH, isLandscape)
        val sheetWidth = GlobalShadeDragMath.computeSheetWidthPx(screenW, density, isLandscape)
        panelHeightPx = sheetHeight.toFloat()

        currentLockScreenActive.value = isDeviceLocked()
        notificationRepository.refreshAccessStatus()
        currentControls.value = systemPanelController.readSnapshot()
        currentMedia.value = mediaControlRepository.readState()

        val owner = OverlayLifecycleOwner()
        overlayLifecycleOwner = owner

        val root = ShadeRootFrameLayout(
            context = serviceContext,
            onBackPressed = ::dismissAnimated,
        ).apply {
            addOnAttachStateChangeListener(
                object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) = Unit

                    override fun onViewDetachedFromWindow(v: View) {
                        if (panelRoot === v) {
                            mainHandler.post { detachPanelImmediately() }
                        }
                    }
                },
            )
        }
        owner.attachTo(root)

        val scrim = View(serviceContext).apply {
            setBackgroundColor(android.graphics.Color.argb(185, 11, 12, 14))
            alpha = 0f
            setOnClickListener { dismissAnimated() }
            setOnTouchListener(
                object : View.OnTouchListener {
                    private var downY = 0f
                    private var draggingUp = false
                    private val slop = ViewConfiguration.get(serviceContext).scaledTouchSlop.toFloat()

                    override fun onTouch(v: View, event: MotionEvent): Boolean {
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downY = event.rawY
                                draggingUp = false
                                return true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dy = event.rawY - downY
                                if (dy < -slop) {
                                    draggingUp = true
                                    val nextY = GlobalShadeDragMath.computeSwipeUpTranslationY(dy, panelHeightPx)
                                    applyPanelTranslation(nextY)
                                }
                                return true
                            }
                            MotionEvent.ACTION_UP -> {
                                if (draggingUp) {
                                    val yNow = sheetWrapper?.translationY ?: 0f
                                    if (GlobalShadeDragMath.shouldDismissAfterSwipeUp(yNow, panelHeightPx)) {
                                        dismissAnimated()
                                    } else {
                                        animateSheetTo(0f, dismissOnEnd = false, interactiveWhenOpen = true)
                                    }
                                } else {
                                    v.performClick()
                                    dismissAnimated()
                                }
                                return true
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                if (draggingUp && !isDismissing) {
                                    animateSheetTo(0f, dismissOnEnd = false, interactiveWhenOpen = true)
                                }
                                draggingUp = false
                                return true
                            }
                        }
                        return false
                    }
                },
            )
        }

        val sheetContainer = FrameLayout(serviceContext).apply {
            layoutParams = FrameLayout.LayoutParams(
                sheetWidth,
                sheetHeight,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL,
            )
            translationY = initialTranslationFraction * panelHeightPx
        }

        val composeView = ComposeView(serviceContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val prefs by currentPrefs.collectAsStateWithLifecycle(initialValue = LauncherPreferences())
                val telemetry by currentTelemetry.collectAsStateWithLifecycle()
                val listenerEnabled by notificationRepository.listenerAccessEnabled.collectAsStateWithLifecycle()
                val rawGroups by notificationRepository.groups.collectAsStateWithLifecycle()
                val filterTab by currentFilterTab.collectAsStateWithLifecycle()
                val mutedPackages by notificationRepository.mutedPackages.collectAsStateWithLifecycle()
                val pinnedPackages by notificationRepository.pinnedPackages.collectAsStateWithLifecycle()
                val locallySnoozedKeys by notificationRepository.locallySnoozedKeys.collectAsStateWithLifecycle()
                val snoozedEntries by notificationRepository.snoozed.collectAsStateWithLifecycle()
                val historyEntries by notificationRepository.historyEntries.collectAsStateWithLifecycle(initialValue = emptyList<NotificationHistoryEntity>())
                val appRules by notificationRepository.appRules.collectAsStateWithLifecycle(initialValue = emptyList<AppNotificationRuleEntity>())
                val torchEnabled by actionController.torchEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
                val controls by currentControls.collectAsStateWithLifecycle()
                val mediaState by currentMedia.collectAsStateWithLifecycle()
                val isLocked by currentLockScreenActive.collectAsStateWithLifecycle()
                val quickNoteText by homeWidgetDao.observeQuickNote().map { it?.content.orEmpty() }
                    .collectAsStateWithLifecycle(initialValue = "")
                val pinnedApps by pinnedAppDao.observePinnedApps()
                    .collectAsStateWithLifecycle(initialValue = emptyList<PinnedAppEntity>())
                val activeQsTiles = QsTileSpecRegistry.parseTileIds(prefs.qsTileOrderSerialized)
                val activePanelActions = PanelActionSpecRegistry.parseActionIds(prefs.panelActionOrderSerialized)

                val summary = NotificationShadeLogic.summarizeGroups(
                    groups = rawGroups,
                    mutedPackages = mutedPackages,
                    pinnedPackages = pinnedPackages,
                    snoozedCount = snoozedEntries.size,
                    locallySnoozedKeys = locallySnoozedKeys,
                )
                val partition = NotificationShadeLogic.partitionGroups(
                    groups = rawGroups,
                    filterTab = filterTab,
                    mutedPackages = mutedPackages,
                    pinnedPackages = pinnedPackages,
                    locallySnoozedKeys = locallySnoozedKeys,
                )

                val effectivePrefs = prefs.copy(
                    accentPreset = prefs.shadeAccentPreset ?: prefs.accentPreset,
                )
                AkLauncherTheme(preferences = effectivePrefs) {
                    NotificationPanelSheet(
                        telemetry = telemetry,
                        listenerAccessEnabled = listenerEnabled,
                        groups = partition.primaryGroups,
                        silentGroups = partition.silentGroups,
                        snoozedEntries = snoozedEntries,
                        historyEntries = historyEntries,
                        appRules = appRules,
                        filterTab = filterTab,
                        mutedPackages = mutedPackages,
                        summary = summary,
                        torchEnabled = torchEnabled,
                        controlsSnapshot = controls,
                        activeQsTiles = activeQsTiles,
                        activePanelActions = activePanelActions,
                        panelActionBarPosition = prefs.panelActionBarPosition,
                        qsColumns = prefs.shadeQsColumns,
                        shadeTransparencyPercent = prefs.shadeTransparencyPercent,
                        mediaState = mediaState,
                        quickNoteText = quickNoteText,
                        pinnedApps = pinnedApps,
                        showSliders = prefs.notificationPanelShowSliders,
                        globalOverlayConnected = true,
                        isLockScreenMode = isLocked,
                        onClose = ::dismissAnimated,
                        onDragShadeVertical = { deltaY ->
                            val wrapper = sheetWrapper ?: return@NotificationPanelSheet
                            val anchor = root.activeDragAnchorRawY
                            val nextY = if (anchor != null) {
                                GlobalShadeDragMath.computeSwipeUpTranslationY(
                                    deltaYFromOpen = root.activeDragStartTranslationY + (root.lastRawY - anchor),
                                    panelHeightPx = panelHeightPx,
                                )
                            } else {
                                root.activeDragAnchorRawY = root.lastRawY
                                root.activeDragStartTranslationY = wrapper.translationY
                                GlobalShadeDragMath.computeSwipeUpTranslationY(
                                    deltaYFromOpen = wrapper.translationY + deltaY,
                                    panelHeightPx = panelHeightPx,
                                )
                            }
                            applyPanelTranslation(nextY)
                        },
                        onReleaseShadeVertical = { velocityY ->
                            root.activeDragAnchorRawY = null
                            val currentY = sheetWrapper?.translationY ?: 0f
                            val effectiveVel = minOf(velocityY, root.currentScreenVelocityY)
                            if (GlobalShadeDragMath.shouldDismissAfterSwipeUp(
                                    currentTranslationY = currentY,
                                    panelHeightPx = panelHeightPx,
                                    velocityYPxPerSec = effectiveVel,
                                )
                            ) {
                                dismissAnimated(fast = effectiveVel < -600f)
                            } else {
                                animateSheetTo(0f, dismissOnEnd = false, interactiveWhenOpen = true)
                            }
                        },
                        onHapticPulse = { longPress ->
                            val enabled = currentPrefs.value.shadeVibrationEnabled
                            if (longPress) akHaptics.longPress(enabled) else akHaptics.tap(enabled)
                        },
                        onOpenShadeSetup = {
                            detachPanelImmediately()
                            launchRoute(AkRoute.ShadeSetup.route)
                        },
                        onOpenLauncherSettings = {
                            detachPanelImmediately()
                            launchRoute(AkRoute.Settings.route)
                        },
                        onOpenSystemPanel = ::openNativeSystemPanelAfterClosing,
                        onHeaderClockClick = {
                            detachPanelImmediately()
                            systemPanelController.openClockAlarms()
                        },
                        onHeaderDateClick = {
                            detachPanelImmediately()
                            systemPanelController.openCalendarApp()
                        },
                        onHeaderBatteryClick = {
                            detachPanelImmediately()
                            systemPanelController.openBatteryUsage()
                        },
                        onQsTileTap = { tile ->
                            hostScope.launch {
                                val outcome = systemPanelController.executeQsTileTap(
                                    tile = tile,
                                    onShadeHiddenForGlobalAction = { detachPanelImmediately() },
                                )
                                when (outcome) {
                                    QsDispatchOutcome.UPDATED_LOCALLY -> {
                                        currentControls.value = systemPanelController.readSnapshot()
                                    }
                                    QsDispatchOutcome.OPENED_EXTERNAL_PAGE -> {
                                        detachPanelImmediately()
                                    }
                                    QsDispatchOutcome.CLOSE_SHADE_AND_WAIT -> Unit
                                }
                            }
                        },
                        onQsTileLongPress = { tile ->
                            detachPanelImmediately()
                            systemPanelController.openQsTileSettings(tile)
                        },
                        onMoveQsTile = { tile, delta ->
                            hostScope.launch {
                                val next = QsTileSpecRegistry.moveTile(activeQsTiles, tile, delta)
                                preferencesManager.setQsTileOrderSerialized(QsTileSpecRegistry.serializeTileIds(next))
                            }
                        },
                        onAddQsTile = { tile ->
                            hostScope.launch {
                                val next = QsTileSpecRegistry.addTile(activeQsTiles, tile)
                                preferencesManager.setQsTileOrderSerialized(QsTileSpecRegistry.serializeTileIds(next))
                            }
                        },
                        onRemoveQsTile = { tile ->
                            hostScope.launch {
                                val next = QsTileSpecRegistry.removeTile(activeQsTiles, tile)
                                preferencesManager.setQsTileOrderSerialized(QsTileSpecRegistry.serializeTileIds(next))
                            }
                        },
                        onResetQsTiles = {
                            hostScope.launch {
                                preferencesManager.setQsTileOrderSerialized("")
                            }
                        },
                        onMovePanelAction = { action, delta ->
                            hostScope.launch {
                                val next = PanelActionSpecRegistry.moveAction(activePanelActions, action, delta)
                                preferencesManager.setPanelActionOrderSerialized(
                                    PanelActionSpecRegistry.serializeActionIds(next),
                                )
                            }
                        },
                        onAddPanelAction = { action ->
                            hostScope.launch {
                                val next = PanelActionSpecRegistry.addAction(activePanelActions, action)
                                preferencesManager.setPanelActionOrderSerialized(
                                    PanelActionSpecRegistry.serializeActionIds(next),
                                )
                            }
                        },
                        onRemovePanelAction = { action ->
                            hostScope.launch {
                                val next = PanelActionSpecRegistry.removeAction(activePanelActions, action)
                                preferencesManager.setPanelActionOrderSerialized(
                                    PanelActionSpecRegistry.serializeActionIds(next),
                                )
                            }
                        },
                        onResetPanelActions = {
                            hostScope.launch {
                                preferencesManager.setPanelActionOrderSerialized("")
                            }
                        },
                        onChangePanelActionPosition = { pos ->
                            hostScope.launch {
                                preferencesManager.setPanelActionBarPosition(pos)
                            }
                        },
                        onSaveQuickNote = { content ->
                            hostScope.launch {
                                homeWidgetDao.saveQuickNote(
                                    QuickNoteEntity(
                                        id = 1,
                                        content = content.take(4000),
                                        updatedAtEpochMs = System.currentTimeMillis(),
                                    ),
                                )
                            }
                        },
                        onLaunchPinnedApp = { pkg ->
                            if (actionController.launchPackage(pkg)) {
                                detachPanelImmediately()
                            }
                        },
                        onRequestOrOpenShizuku = {
                            if (controls.shizukuStatus != ShizukuStatus.READY) {
                                detachPanelImmediately()
                            }
                            systemPanelController.requestOrOpenShizuku()
                        },
                        onToggleAutoBrightness = {
                            val changed = systemPanelController.toggleAutoBrightness()
                            if (!changed && !systemPanelController.readSnapshot().canWriteSystemSettings) {
                                detachPanelImmediately()
                            } else {
                                currentControls.value = systemPanelController.readSnapshot()
                            }
                        },
                        onOpenSystemSettings = {
                            detachPanelImmediately()
                            systemPanelController.openSystemSettings()
                        },
                        onOpenSystemQsShade = {
                            detachPanelImmediately()
                            mainHandler.postDelayed({
                                if (!AkAccessibilityService.openSystemQuickSettings()) {
                                    systemPanelController.openSystemSettings()
                                }
                            }, 90L)
                        },
                        onBrightnessChange = { fraction ->
                            systemPanelController.setSystemBrightness(fraction)
                            currentControls.value = currentControls.value.copy(
                                brightnessFraction = fraction.coerceIn(0.02f, 1f),
                                autoBrightnessEnabled = false,
                            )
                        },
                        onBrightnessLongPress = {
                            detachPanelImmediately()
                            systemPanelController.openDisplaySettings()
                        },
                        onGrantWriteSettings = {
                            detachPanelImmediately()
                            systemPanelController.openWriteSettingsPermission()
                        },
                        onVolumeChange = { fraction ->
                            systemPanelController.setMusicVolume(fraction)
                            currentControls.value = currentControls.value.copy(volumeFraction = fraction.coerceIn(0f, 1f))
                        },
                        onVolumeLongPress = {
                            detachPanelImmediately()
                            systemPanelController.openVolumeOrSoundSettings()
                        },
                        onRingVolumeChange = { fraction ->
                            systemPanelController.setRingVolume(fraction)
                            currentControls.value = currentControls.value.copy(ringVolumeFraction = fraction.coerceIn(0f, 1f))
                        },
                        onNotificationVolumeChange = { fraction ->
                            systemPanelController.setNotificationVolume(fraction)
                            currentControls.value = currentControls.value.copy(
                                notificationVolumeFraction = fraction.coerceIn(0f, 1f),
                            )
                        },
                        onAlarmVolumeChange = { fraction ->
                            systemPanelController.setAlarmVolume(fraction)
                            currentControls.value = currentControls.value.copy(alarmVolumeFraction = fraction.coerceIn(0f, 1f))
                        },
                        onMediaPrev = {
                            mediaControlRepository.previous()
                            currentMedia.value = mediaControlRepository.readState()
                        },
                        onMediaPlayPause = {
                            mediaControlRepository.playPause()
                            currentMedia.value = mediaControlRepository.readState()
                        },
                        onMediaNext = {
                            mediaControlRepository.next()
                            currentMedia.value = mediaControlRepository.readState()
                        },
                        onMediaSeekTo = { posMs ->
                            mediaControlRepository.seekTo(posMs)
                            currentMedia.value = mediaControlRepository.readState()
                        },
                        onMediaOpenApp = {
                            if (mediaControlRepository.openActiveMediaApp()) {
                                detachPanelImmediately()
                            } else {
                                detachPanelImmediately()
                                notificationRepository.openNotificationListenerSettings()
                            }
                        },
                        onSelectFilterTab = { tab -> currentFilterTab.value = tab },
                        onTogglePinPackage = { pkg, appName ->
                            notificationRepository.togglePinPackage(pkg, appName)
                        },
                        onToggleHidePackage = { pkg, appName ->
                            notificationRepository.toggleMutePackage(pkg, appName)
                        },
                        onToggleMutePackage = { pkg -> notificationRepository.toggleMutePackage(pkg) },
                        onClearMutedPackages = notificationRepository::clearMutedPackages,
                        onDeleteAppRule = notificationRepository::deleteAppRule,
                        onSnoozeNotification = { entry, durationMs ->
                            notificationRepository.snoozeNotification(entry, durationMs)
                        },
                        onReleaseLocalSnooze = notificationRepository::releaseLocalSnooze,
                        onCopyHistoryItem = { item -> notificationRepository.copyHistoryItem(item) },
                        onClearHistory = notificationRepository::clearHistory,
                        onOpenAppNotificationSettings = { pkg ->
                            detachPanelImmediately()
                            notificationRepository.openAppNotificationSettings(pkg)
                        },
                        onTriggerNotificationAction = notificationRepository::triggerActionButton,
                        onCopyNotificationText = ::copyNotificationToClipboard,
                        onOpenListenerSettings = {
                            detachPanelImmediately()
                            notificationRepository.openNotificationListenerSettings()
                        },
                        onOpenNotification = { entry ->
                            if (notificationRepository.openNotification(entry)) {
                                detachPanelImmediately()
                            }
                        },
                        onDismissNotification = notificationRepository::dismissNotification,
                        onClearAll = notificationRepository::clearAllNotifications,
                        onInlineReply = notificationRepository::sendInlineReply,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        sheetContainer.addView(
            composeView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        root.addView(
            scrim,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        root.addView(sheetContainer)

        val params = Api22OverlayParams.createPanelParams(
            interactive = false,
            useAccessibilityOverlay = useAccessibilityOverlay,
        )
        panelLayoutParams = params
        scrimView = scrim
        sheetWrapper = sheetContainer
        panelRoot = root

        owner.moveToResumed()
        startPanelLiveCollectors()

        val added = runCatching {
            wm.addView(root, params)
            true
        }.getOrDefault(false)

        if (!added) {
            detachPanelImmediately()
        }
    }

    private fun startPanelLiveCollectors() {
        panelCollectorsJob?.cancel()
        panelCollectorsJob = hostScope.launch {
            launch {
                telemetryRepository.telemetryFlow.collectLatest { t ->
                    currentTelemetry.value = t
                }
            }
            launch {
                systemPanelController.snapshotChangesFlow.collectLatest { snap ->
                    currentControls.value = snap
                }
            }
            launch {
                mediaControlRepository.stateChangesFlow.collectLatest { media ->
                    currentMedia.value = media
                }
            }
        }
    }

    private fun applyPanelTranslation(translationY: Float) {
        val wrapper = sheetWrapper ?: return
        val scrim = scrimView ?: return
        wrapper.translationY = translationY
        val maxScrim = GlobalShadeDragMath.scrimMaxAlpha(currentPrefs.value.shadeTransparencyPercent)
        scrim.alpha = GlobalShadeDragMath.computeScrimAlpha(translationY, panelHeightPx, maxAlpha = maxScrim)
    }

    private fun animateSheetTo(
        targetTranslationY: Float,
        dismissOnEnd: Boolean,
        interactiveWhenOpen: Boolean,
        durationMs: Long? = null,
    ) {
        val wrapper = sheetWrapper ?: return
        val token = ++animationToken
        activeAnimator?.cancel()
        val startY = wrapper.translationY
        val animator = ValueAnimator.ofFloat(startY, targetTranslationY).apply {
            duration = durationMs ?: if (dismissOnEnd) 170L else 190L
            interpolator = if (dismissOnEnd) AccelerateInterpolator() else DecelerateInterpolator()
            addUpdateListener { anim ->
                if (token == animationToken) {
                    applyPanelTranslation(anim.animatedValue as Float)
                }
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationCancel(animation: Animator) {
                        if (token == animationToken && dismissOnEnd) {
                            detachPanelImmediately()
                        }
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (token != animationToken) return
                        if (dismissOnEnd) {
                            detachPanelImmediately()
                        } else if (interactiveWhenOpen) {
                            makePanelInteractive()
                        }
                    }
                },
            )
        }
        activeAnimator = animator
        animator.start()
    }

    private fun makePanelInteractive() {
        if (!isSupportedOnDevice()) return
        val wm = windowManager ?: return
        val root = panelRoot ?: return
        val lp = panelLayoutParams ?: return
        lp.flags = Api22OverlayParams.interactivePanelFlags()
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        runCatching {
            wm.updateViewLayout(root, lp)
            root.requestFocus()
        }
    }

    private fun dismissAnimated() {
        dismissAnimated(fast = false)
    }

    private fun dismissAnimated(fast: Boolean) {
        if (panelRoot == null) return
        if (isDismissing) {
            // Second Back/tap immediately clears any stuck closing animation
            detachPanelImmediately()
            return
        }
        isDismissing = true
        animateSheetTo(
            targetTranslationY = -panelHeightPx,
            dismissOnEnd = true,
            interactiveWhenOpen = false,
            durationMs = if (fast) 115L else 165L,
        )
    }

    private fun detachPanelImmediately() {
        animationToken++
        activeAnimator?.cancel()
        activeAnimator = null
        panelCollectorsJob?.cancel()
        panelCollectorsJob = null
        val root = panelRoot
        panelRoot = null
        scrimView = null
        sheetWrapper = null
        panelLayoutParams = null
        isDismissing = false
        if (root != null) {
            runCatching { windowManager?.removeViewImmediate(root) }
        }
        overlayLifecycleOwner?.destroy()
        overlayLifecycleOwner = null
    }

    private fun openNativeSystemPanelAfterClosing() {
        detachPanelImmediately()
        mainHandler.postDelayed({
            if (!actionController.expandSystemNotificationShade()) {
                systemPanelController.openSystemSettings()
            }
        }, 90L)
    }

    private fun launchRoute(route: String) {
        val intent = Intent(serviceContext, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_ROUTE, route)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { serviceContext.startActivity(intent) }
    }

    private fun copyNotificationToClipboard(entry: NotificationEntryModel) {
        notificationRepository.copyNotificationText(entry)
    }

    private class ShadeRootFrameLayout(
        context: Context,
        private val onBackPressed: () -> Unit,
    ) : FrameLayout(context) {
        private var backCallback: Any? = null
        private var rawVelocityTracker: VelocityTracker? = null

        var lastRawY: Float = 0f
            private set
        var currentScreenVelocityY: Float = 0f
            private set
        var activeDragAnchorRawY: Float? = null
        var activeDragStartTranslationY: Float = 0f

        init {
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastRawY = ev.rawY
                    currentScreenVelocityY = 0f
                    activeDragAnchorRawY = null
                    rawVelocityTracker?.recycle()
                    rawVelocityTracker = VelocityTracker.obtain().apply { addMovement(ev) }
                }
                MotionEvent.ACTION_MOVE -> {
                    lastRawY = ev.rawY
                    rawVelocityTracker?.addMovement(ev)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    lastRawY = ev.rawY
                    rawVelocityTracker?.addMovement(ev)
                    rawVelocityTracker?.computeCurrentVelocity(1000)
                    currentScreenVelocityY = rawVelocityTracker?.yVelocity ?: 0f
                    rawVelocityTracker?.recycle()
                    rawVelocityTracker = null
                }
            }
            return super.dispatchTouchEvent(ev)
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    onBackPressed()
                }
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                backCallback = Api33BackSupport.register(this, onBackPressed)
            }
        }

        override fun onDetachedFromWindow() {
            rawVelocityTracker?.recycle()
            rawVelocityTracker = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Api33BackSupport.unregister(this, backCallback)
                backCallback = null
            }
            super.onDetachedFromWindow()
        }
    }

    private object Api22OverlayParams {
        private fun windowTypeFor(useAccessibilityOverlay: Boolean): Int {
            return when {
                useAccessibilityOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 ->
                    Api22WindowType.accessibilityOverlayType()
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                    Api26WindowType.applicationOverlayType()
                else -> {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
            }
        }

        fun createTriggerParams(
            widthPx: Int,
            heightPx: Int,
            useFullWidth: Boolean,
            useAccessibilityOverlay: Boolean,
        ): WindowManager.LayoutParams {
            return WindowManager.LayoutParams(
                if (useFullWidth) WindowManager.LayoutParams.MATCH_PARENT else widthPx.coerceAtLeast(1),
                heightPx.coerceAtLeast(1),
                windowTypeFor(useAccessibilityOverlay),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or if (useFullWidth) Gravity.START else Gravity.CENTER_HORIZONTAL
                x = 0
                y = 0
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Api30LayoutParams.applyEdgeToEdge(this)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Api28CutoutSupport.allowShortEdges(this)
                }
            }
        }

        fun createPanelParams(
            interactive: Boolean,
            useAccessibilityOverlay: Boolean,
        ): WindowManager.LayoutParams {
            return WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                windowTypeFor(useAccessibilityOverlay),
                if (interactive) interactivePanelFlags() else draggingPanelFlags(),
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Api30LayoutParams.applyEdgeToEdge(this)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Api28CutoutSupport.allowShortEdges(this)
                }
            }
        }

        fun draggingPanelFlags(): Int {
            return WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
        }

        fun interactivePanelFlags(): Int {
            return WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
        }
    }

    @RequiresApi(Build.VERSION_CODES.LOLLIPOP_MR1)
    private object Api22WindowType {
        fun accessibilityOverlayType(): Int = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private object Api26WindowType {
        fun applicationOverlayType(): Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private object Api28CutoutSupport {
        fun allowShortEdges(params: WindowManager.LayoutParams) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        fun safeInsetTop(insets: WindowInsets): Int {
            return runCatching { insets.displayCutout?.safeInsetTop ?: 0 }.getOrDefault(0)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private object Api30LayoutParams {
        fun applyEdgeToEdge(params: WindowManager.LayoutParams) {
            params.fitInsetsTypes = 0
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private object Api30WindowMetrics {
        fun sizePx(wm: WindowManager): Pair<Int, Int> {
            val b = wm.currentWindowMetrics.bounds
            return b.width().coerceAtLeast(1) to b.height().coerceAtLeast(1)
        }

        fun topStatusAndCutoutPx(wm: WindowManager): Int {
            return runCatching {
                val wi = wm.currentWindowMetrics.windowInsets
                maxOf(
                    wi.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top,
                    wi.displayCutout?.safeInsetTop ?: 0,
                )
            }.getOrDefault(0)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private object Api30Insets {
        fun isFullSystemBarsHidden(insets: WindowInsets): Boolean {
            return !insets.isVisible(WindowInsets.Type.statusBars()) &&
                !insets.isVisible(WindowInsets.Type.navigationBars())
        }

        fun ignoringVisibilityStatusTop(insets: WindowInsets): Int {
            return runCatching {
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
            }.getOrDefault(0)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object Api33BackSupport {
        fun register(view: View, onBack: () -> Unit): Any? {
            val dispatcher = view.findOnBackInvokedDispatcher() ?: return null
            val cb = OnBackInvokedCallback { onBack() }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, cb)
            return cb
        }

        fun unregister(view: View, token: Any?) {
            val cb = token as? OnBackInvokedCallback ?: return
            view.findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(cb)
        }
    }
}
