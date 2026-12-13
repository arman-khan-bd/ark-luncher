package com.ak.launcher.feature.home

import java.util.Locale

object FocusPolicy {
    fun isPackageBlocked(
        focusModeEnabled: Boolean,
        packageName: String,
        blockedPackages: Set<String>,
    ): Boolean {
        if (!focusModeEnabled) return false
        return packageName in blockedPackages
    }

    fun formatElapsed(startedAtEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
        if (startedAtEpochMs <= 0L || nowEpochMs <= startedAtEpochMs) return "00:00"
        val totalSec = (nowEpochMs - startedAtEpochMs) / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
