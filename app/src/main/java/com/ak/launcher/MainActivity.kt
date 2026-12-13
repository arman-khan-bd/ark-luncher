package com.ak.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.designsystem.AkLauncherTheme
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

    private var pendingRoute by mutableStateOf<String?>(null)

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
            AkLauncherTheme(preferences = prefs) {
                AkNavHost(
                    themeMode = prefs.themeMode,
                    pendingRoute = pendingRoute,
                    onPendingRouteConsumed = { pendingRoute = null },
                )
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
