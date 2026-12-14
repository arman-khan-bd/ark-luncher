package com.ak.launcher.feature.notifications

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

enum class ShizukuStatus(val label: String) {
    UNSUPPORTED("ANDROID 6+ ONLY"),
    NOT_INSTALLED("NOT INSTALLED"),
    NOT_RUNNING("SERVICE STOPPED"),
    PERMISSION_REQUIRED("GRANT SHIZUKU"),
    READY("SHIZUKU ACTIVE"),
}

/**
 * Optional Shizuku integration allowing direct switching of protected Android system settings
 * (Wi-Fi, Mobile Data, Bluetooth, Airplane Mode, Location, NFC, Battery Saver, Dark Mode)
 * when the user installs & authorizes Shizuku. Falls back cleanly to system settings when absent.
 */
@Singleton
class ShizukuBridge @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Shizuku.registerListeners(
                onBinderChanged = { _status.value = computeStatus() },
                onPermissionResult = { _status.value = computeStatus() },
            )
        }
    }

    fun refreshStatus(): ShizukuStatus {
        val next = computeStatus()
        _status.value = next
        return next
    }

    fun isReady(): Boolean = refreshStatus() == ShizukuStatus.READY

    @Volatile
    private var lastInstallCheckElapsedMs = 0L
    @Volatile
    private var cachedManagerInstalled = false

    fun isManagerInstalled(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (lastInstallCheckElapsedMs > 0L && now - lastInstallCheckElapsedMs < 10_000L) {
            return cachedManagerInstalled
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Api33Pm.hasPackage(context.packageManager, SHIZUKU_PACKAGE)
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
                true
            }
        }.getOrDefault(false).also {
            cachedManagerInstalled = it
            lastInstallCheckElapsedMs = now
        }
    }

    fun requestPermissionOrOpenManager(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
        val current = refreshStatus()
        if (current == ShizukuStatus.PERMISSION_REQUIRED) {
            val requested = Api23Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            if (requested) return true
        }
        return openShizukuApp()
    }

    fun openShizukuApp(): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launch != null) {
            return runCatching { context.startActivity(launch); true }.getOrDefault(false)
        }
        val market = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://shizuku.rikka.app/"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(market); true }.getOrDefault(false)
    }

    suspend fun runShellCommand(command: String): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return@withContext false
        if (!isReady()) return@withContext false
        Api23Shizuku.runCommand(command)
    }

    private fun computeStatus(): ShizukuStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return ShizukuStatus.UNSUPPORTED
        }
        if (!Api23Shizuku.pingBinder()) {
            return if (isManagerInstalled()) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
        }
        return if (Api23Shizuku.isPermissionGranted()) {
            ShizukuStatus.READY
        } else {
            ShizukuStatus.PERMISSION_REQUIRED
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private object Api23Shizuku {
        fun registerListeners(
            onBinderChanged: () -> Unit,
            onPermissionResult: () -> Unit,
        ) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky { onBinderChanged() }
                Shizuku.addBinderDeadListener { onBinderChanged() }
                Shizuku.addRequestPermissionResultListener { requestCode, _ ->
                    if (requestCode == SHIZUKU_REQUEST_CODE) {
                        onPermissionResult()
                    }
                }
            }
        }

        fun pingBinder(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        fun isPermissionGranted(): Boolean = runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        fun requestPermission(requestCode: Int): Boolean {
            return runCatching {
                if (!pingBinder() || Shizuku.isPreV11()) return false
                Shizuku.requestPermission(requestCode)
                true
            }.getOrDefault(false)
        }

        fun runCommand(command: String): Boolean {
            return runCatching {
                val binder = Shizuku.getBinder() ?: return false
                val service = IShizukuService.Stub.asInterface(binder) ?: return false
                val proc = service.newProcess(arrayOf("sh", "-c", command), null, null) ?: return false
                runCatching { proc.outputStream?.close() }
                runCatching {
                    proc.inputStream?.let { pfd ->
                        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
                    }
                }
                runCatching {
                    proc.errorStream?.let { pfd ->
                        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
                    }
                }
                val finished = runCatching { proc.waitForTimeout(3L, TimeUnit.SECONDS.name) }.getOrDefault(false)
                val exit = if (finished) runCatching { proc.exitValue() }.getOrDefault(-1) else -1
                if (!finished) runCatching { proc.destroy() }
                exit == 0
            }.getOrDefault(false)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object Api33Pm {
        fun hasPackage(pm: PackageManager, packageName: String): Boolean {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            return true
        }
    }

    private companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_REQUEST_CODE = 9042
    }
}
