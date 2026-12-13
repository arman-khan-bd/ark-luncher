package com.ak.launcher.core.system

import android.os.Build
import rikka.shizuku.ShizukuProvider

/**
 * Safely hosts Shizuku's binder ContentProvider while keeping Android 5.0/5.1 (API 21-22) devices
 * free of API 23+ startup calls.
 */
class AkShizukuProvider : ShizukuProvider() {
    override fun onCreate(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            disableAutomaticSuiInitialization()
            return true
        }
        return runCatching { super.onCreate() }.getOrDefault(true)
    }
}
