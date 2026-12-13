package com.ak.launcher.feature.widgets.data

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages third-party Android AppWidgets: listing providers, allocating IDs,
 * requesting bind permission, launching non-exported configure activities, resizing, and deleting.
 */
@Singleton
class AppWidgetHostManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val appWidgetManager: AppWidgetManager? = AppWidgetManager.getInstance(context)
    private val appWidgetHost = AppWidgetHost(context, HOST_ID)

    @Volatile
    private var pendingConfigureCallback: ((Boolean) -> Unit)? = null

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun getInstalledProviders(): List<AppWidgetProviderInfo> {
        return appWidgetManager?.installedProviders.orEmpty()
            .sortedBy { it.loadLabel(context.packageManager).lowercase(Locale.US) }
    }

    fun getProviderLabel(info: AppWidgetProviderInfo): String {
        return info.loadLabel(context.packageManager)
    }

    fun allocateAppWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteAppWidgetId(appWidgetId: Int) {
        runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
    }

    fun tryBindWidget(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean {
        val manager = appWidgetManager ?: return false
        return runCatching {
            manager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider)
        }.getOrDefault(false)
    }

    fun createBindPermissionIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        }
    }

    fun needsConfiguration(info: AppWidgetProviderInfo): Boolean = info.configure != null

    fun launchConfigureActivity(
        activity: Activity,
        appWidgetId: Int,
        onResult: (configuredOk: Boolean) -> Unit,
    ) {
        pendingConfigureCallback = onResult
        runCatching {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                activity,
                appWidgetId,
                0,
                REQUEST_CODE_CONFIGURE_WIDGET,
                null,
            )
        }.onFailure {
            pendingConfigureCallback = null
            onResult(false)
        }
    }

    fun onActivityResult(requestCode: Int, resultCode: Int): Boolean {
        if (requestCode != REQUEST_CODE_CONFIGURE_WIDGET) return false
        val cb = pendingConfigureCallback
        pendingConfigureCallback = null
        cb?.invoke(resultCode == Activity.RESULT_OK)
        return true
    }

    fun createHostView(appWidgetId: Int): AppWidgetHostView? {
        val info = appWidgetManager?.getAppWidgetInfo(appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(context, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        }.getOrNull()
    }

    fun updateWidgetSize(hostView: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hostView.updateAppWidgetSize(
                    Bundle.EMPTY,
                    listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())),
                )
            } else {
                @Suppress("DEPRECATION")
                hostView.updateAppWidgetSize(Bundle.EMPTY, widthDp, heightDp, widthDp, heightDp)
            }
        }
    }

    companion object {
        const val HOST_ID = 0x414B
        const val REQUEST_CODE_CONFIGURE_WIDGET = 4109
    }
}
