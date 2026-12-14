package com.ak.launcher.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ak.launcher.core.designsystem.components.AkArcWallpaper
import com.ak.launcher.core.designsystem.preview.DesignSystemPreviewScreen
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.feature.appmenu.AppMenuScreen
import com.ak.launcher.feature.contacts.ContactsScreen
import com.ak.launcher.feature.home.HomeScreen
import com.ak.launcher.feature.keyboard.setup.KeyboardSetupScreen
import com.ak.launcher.feature.notifications.setup.SystemShadeSetupScreen
import com.ak.launcher.feature.settings.AdvancedSettingsScreen
import com.ak.launcher.feature.widgets.WidgetsScreen

@Composable
fun AkNavHost(
    themeMode: LauncherThemeMode,
    pendingRoute: String? = null,
    onPendingRouteConsumed: () -> Unit = {},
    extraTopPaddingDp: Int = 0,
    openShadeSignal: Int = 0,
    navigateHomeForShadeSignal: Int = 0,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()

    fun navigateOnce(route: String) {
        if (navController.currentDestination?.route == route) return
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    fun safePopFrom(expectedRoute: String) {
        if (navController.currentDestination?.route == expectedRoute) {
            navController.popBackStack()
        }
    }

    LaunchedEffect(navigateHomeForShadeSignal) {
        if (navigateHomeForShadeSignal > 0 && navController.currentDestination?.route != AkRoute.Home.route) {
            navController.popBackStack(AkRoute.Home.route, inclusive = false)
        }
    }

    LaunchedEffect(pendingRoute) {
        if (!pendingRoute.isNullOrBlank()) {
            navigateOnce(pendingRoute)
            onPendingRouteConsumed()
        }
    }

    AkArcWallpaper(modifier = modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = AkRoute.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = extraTopPaddingDp.dp),
        ) {
            composable(AkRoute.Home.route) {
                HomeScreen(
                    themeMode = themeMode,
                    openShadeSignal = openShadeSignal,
                    onOpenAppMenu = { navigateOnce(AkRoute.AppMenu.route) },
                    onOpenWidgets = { navigateOnce(AkRoute.Widgets.route) },
                    onOpenContacts = { navigateOnce(AkRoute.Contacts.route) },
                    onOpenSettings = { navigateOnce(AkRoute.Settings.route) },
                    onOpenDesignPreview = { navigateOnce(AkRoute.DesignPreview.route) },
                    onOpenKeyboardSetup = { navigateOnce(AkRoute.KeyboardSetup.route) },
                    onOpenShadeSetup = { navigateOnce(AkRoute.ShadeSetup.route) },
                )
            }
            composable(
                route = AkRoute.AppMenu.route,
                enterTransition = { slideInVertically { it } + fadeIn() },
                exitTransition = { slideOutVertically { it } + fadeOut() },
                popEnterTransition = { slideInVertically { it } + fadeIn() },
                popExitTransition = { slideOutVertically { it } + fadeOut() },
            ) {
                AppMenuScreen(onBack = { safePopFrom(AkRoute.AppMenu.route) })
            }
            composable(AkRoute.Widgets.route) {
                WidgetsScreen(onBack = { safePopFrom(AkRoute.Widgets.route) })
            }
            composable(AkRoute.Contacts.route) {
                ContactsScreen(onBack = { safePopFrom(AkRoute.Contacts.route) })
            }
            composable(AkRoute.Settings.route) {
                AdvancedSettingsScreen(
                    onBack = { safePopFrom(AkRoute.Settings.route) },
                    onOpenShadeSetup = { navigateOnce(AkRoute.ShadeSetup.route) },
                )
            }
            composable(AkRoute.ShadeSetup.route) {
                SystemShadeSetupScreen(onBack = { safePopFrom(AkRoute.ShadeSetup.route) })
            }
            composable(AkRoute.DesignPreview.route) {
                DesignSystemPreviewScreen(onBack = { safePopFrom(AkRoute.DesignPreview.route) })
            }
            composable(AkRoute.KeyboardSetup.route) {
                KeyboardSetupScreen(onBack = { safePopFrom(AkRoute.KeyboardSetup.route) })
            }
        }
    }
}
