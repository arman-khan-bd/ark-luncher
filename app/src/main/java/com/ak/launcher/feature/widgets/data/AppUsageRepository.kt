package com.ak.launcher.feature.widgets.data

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.ak.launcher.core.database.dao.AppLaunchStatDao
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class AppUsageEntry(
    val packageName: String,
    val label: String,
    val minutesToday: Int,
)

sealed interface AppUsageUiState {
    data class AccessRequired(val localLaunchCounts: List<Pair<String, Int>>) : AppUsageUiState
    data class Ready(
        val totalMinutesToday: Int,
        val topApps: List<AppUsageEntry>,
    ) : AppUsageUiState
}

object AppUsageFormatter {
    fun formatMinutes(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hrs = safe / 60
        val mins = safe % 60
        return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
    }

    fun gaugeFraction(minutes: Int, dailyReferenceMinutes: Int = 240): Float {
        if (dailyReferenceMinutes <= 0) return 0f
        return (minutes.toFloat() / dailyReferenceMinutes.toFloat()).coerceIn(0f, 1f)
    }
}

@Singleton
class AppUsageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLaunchStatDao: AppLaunchStatDao,
) {
    @SuppressLint("WrongConstant")
    private val usageStatsManager: UsageStatsManager? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    } else {
        context.getSystemService("usagestats") as? UsageStatsManager
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    suspend fun loadTodayUsage(): AppUsageUiState = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || usageStatsManager == null) {
            val local = appLaunchStatDao.observeRecentApps(limit = 4).first()
                .map { resolveLabel(it.packageName) to it.launchCount }
            return@withContext AppUsageUiState.AccessRequired(local)
        }

        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val stats = runCatching {
            usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now).orEmpty()
        }.getOrDefault(emptyList())

        val aggregated = stats
            .filter { it.packageName != context.packageName && it.totalTimeInForeground >= 60_000L }
            .groupBy { it.packageName }
            .mapValues { (_, list) -> list.maxOf { it.totalTimeInForeground } }
            .entries
            .sortedByDescending { it.value }

        val totalMinutes = (aggregated.sumOf { it.value } / 60_000L).toInt()
        val top = aggregated.take(4).map { (pkg, ms) ->
            AppUsageEntry(
                packageName = pkg,
                label = resolveLabel(pkg),
                minutesToday = (ms / 60_000L).toInt(),
            )
        }
        AppUsageUiState.Ready(
            totalMinutesToday = totalMinutes,
            topApps = top,
        )
    }

    private fun resolveLabel(packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString().trim()
        }.getOrDefault(packageName.substringAfterLast('.').replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        })
    }
}
