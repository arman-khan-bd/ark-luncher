package com.ak.launcher.core.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.ak.launcher.feature.appmenu.InstalledApp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

sealed interface CallResult {
    data class Dialing(val displayName: String, val number: String) : CallResult
    data object PermissionRequired : CallResult
    data class NotFound(val query: String) : CallResult
}

sealed interface LocateResult {
    data class Coordinates(val lat: Double, val lon: Double, val provider: String, val accuracyM: Float) : LocateResult
    data object PermissionRequired : LocateResult
    data object Unavailable : LocateResult
}

@Singleton
class DeviceActionController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    @Volatile
    private var currentTorchState: Boolean = false

    val torchEnabledFlow: Flow<Boolean> = callbackFlow {
        val cm = cameraManager
        if (cm == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            trySend(false)
            awaitClose { }
            return@callbackFlow
        }
        val callback = TorchApi23.createCallback(
            onChanged = { enabled ->
                currentTorchState = enabled
                trySend(enabled)
            },
        )
        TorchApi23.register(cm, callback, Handler(Looper.getMainLooper()))
        awaitClose {
            TorchApi23.unregister(cm, callback)
        }
    }

    fun isDefaultHomeLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return HomeRoleApi29.isRoleHeld(context)
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun createRequestHomeRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return HomeRoleApi29.createIntent(context)
        }
        val homeSettings = Intent(Settings.ACTION_HOME_SETTINGS)
        return if (homeSettings.resolveActivity(context.packageManager) != null) {
            homeSettings
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
    }

    fun toggleTorch(explicitState: Boolean? = null): Result<Boolean> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return Result.failure(IllegalStateException("Torch control requires Android 6.0 or newer"))
        }
        val cm = cameraManager ?: return Result.failure(IllegalStateException("Camera hardware unavailable"))
        return TorchApi23.toggle(cm, currentTorchState, explicitState)
            .onSuccess { currentTorchState = it }
    }

    fun openWifiPanel(): Boolean {
        val primaryIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiPanelApi29.createPanelIntent()
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(fallbackIntent)
                true
            }.getOrDefault(false)
        }
    }

    fun openBluetoothPanel(): Boolean {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openPowerMenu(): Boolean = AkAccessibilityService.openPowerMenu()

    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandSystemNotificationShade(): Boolean {
        if (AkAccessibilityService.openSystemNotifications()) return true
        return runCatching {
            val service = context.getSystemService("statusbar") ?: return false
            val statusbarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusbarManager.getMethod("expandNotificationsPanel")
            expand.invoke(service)
            true
        }.getOrDefault(false)
    }

    fun isLockScreenSupported(): Boolean = AkAccessibilityService.isLockScreenSupported()

    fun lockScreen(): Boolean = AkAccessibilityService.lockScreen()

    fun isPowerAccessibilityEnabled(): Boolean = AkAccessibilityService.isConnected()

    fun openAccessibilitySettings(): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun loadLaunchableApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val queryFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PackageManager.MATCH_ALL else 0
        val resolved = pm.queryIntentActivities(intent, queryFlags)
        resolved
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                InstalledApp(
                    packageName = info.activityInfo.packageName,
                    label = info.loadLabel(pm).toString().trim(),
                    activityName = info.activityInfo.name,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.US) }
            .toList()
    }

    suspend fun findAndLaunchApp(query: String): InstalledApp? {
        val clean = query.trim()
        if (clean.isEmpty()) return null
        val apps = loadLaunchableApps()
        val match = apps.firstOrNull { it.label.equals(clean, ignoreCase = true) }
            ?: apps.firstOrNull { it.label.startsWith(clean, ignoreCase = true) }
            ?: apps.firstOrNull { it.label.contains(clean, ignoreCase = true) }
            ?: return null

        val launchIntent = context.packageManager.getLaunchIntentForPackage(match.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return null

        return runCatching {
            context.startActivity(launchIntent)
            match
        }.getOrNull()
    }

    fun launchPackage(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun requestUninstall(packageName: String): Boolean {
        val intent = Intent(
            Intent.ACTION_DELETE,
            Uri.fromParts("package", packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun callByQuery(query: String): CallResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext CallResult.NotFound(query)

        // Direct phone number requires no READ_CONTACTS permission
        if (clean.all { it.isDigit() || it in setOf('+', '-', '*', '#', ' ') } && clean.any { it.isDigit() }) {
            openDialer(clean)
            return@withContext CallResult.Dialing(clean, clean)
        }

        if (!hasContactsPermission()) {
            return@withContext CallResult.PermissionRequired
        }

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$clean%")

        var bestName: String? = null
        var bestNumber: String? = null

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                null,
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val num = cursor.getString(numIdx)?.trim().orEmpty()
                    if (num.isNotEmpty()) {
                        bestName = name
                        bestNumber = num
                        if (name.equals(clean, ignoreCase = true)) break
                    }
                }
            }
        }

        val finalNumber = bestNumber
        val finalName = bestName
        if (finalNumber != null && finalName != null) {
            withContext(Dispatchers.Main) { openDialer(finalNumber) }
            CallResult.Dialing(finalName, finalNumber)
        } else {
            CallResult.NotFound(clean)
        }
    }

    private fun openDialer(number: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun readLastKnownLocation(): LocateResult {
        if (!hasLocationPermission()) return LocateResult.PermissionRequired
        val lm = locationManager ?: return LocateResult.Unavailable

        return try {
            val providers = lm.getProviders(true)
            var best: Location? = null
            for (provider in providers) {
                val loc = lm.getLastKnownLocation(provider) ?: continue
                if (best == null || loc.accuracy < best.accuracy) {
                    best = loc
                }
            }
            if (best != null) {
                LocateResult.Coordinates(
                    lat = best.latitude,
                    lon = best.longitude,
                    provider = best.provider ?: "system",
                    accuracyM = best.accuracy,
                )
            } else {
                LocateResult.Unavailable
            }
        } catch (_: SecurityException) {
            LocateResult.PermissionRequired
        }
    }

    fun formatTimestamp(epochMs: Long = System.currentTimeMillis()): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = epochMs }
        return String.format(
            Locale.US,
            "%02d:%02d:%02d",
            cal.get(java.util.Calendar.HOUR_OF_DAY),
            cal.get(java.util.Calendar.MINUTE),
            cal.get(java.util.Calendar.SECOND),
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private object HomeRoleApi29 {
        fun isRoleHeld(context: Context): Boolean {
            return context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true
        }

        fun createIntent(context: Context): Intent? {
            val rm = context.getSystemService(RoleManager::class.java) ?: return null
            if (!rm.isRoleAvailable(RoleManager.ROLE_HOME)) return null
            return rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private object WifiPanelApi29 {
        fun createPanelIntent(): Intent = Intent(Settings.Panel.ACTION_WIFI)
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private object TorchApi23 {
        fun createCallback(onChanged: (Boolean) -> Unit): CameraManager.TorchCallback {
            return object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) = onChanged(enabled)
                override fun onTorchModeUnavailable(cameraId: String) = onChanged(false)
            }
        }

        fun register(cm: CameraManager, callback: CameraManager.TorchCallback, handler: Handler) {
            runCatching { cm.registerTorchCallback(callback, handler) }
        }

        fun unregister(cm: CameraManager, callback: CameraManager.TorchCallback) {
            runCatching { cm.unregisterTorchCallback(callback) }
        }

        fun toggle(cm: CameraManager, current: Boolean, explicit: Boolean?): Result<Boolean> {
            return runCatching {
                val flashCameraId = cm.cameraIdList.firstOrNull { id ->
                    cm.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } ?: error("No hardware flash detected")

                val target = explicit ?: !current
                cm.setTorchMode(flashCameraId, target)
                target
            }
        }
    }
}
