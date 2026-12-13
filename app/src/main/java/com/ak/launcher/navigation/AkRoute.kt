package com.ak.launcher.navigation

sealed class AkRoute(val route: String) {
    data object Home : AkRoute("home")
    data object AppMenu : AkRoute("app_menu")
    data object Widgets : AkRoute("widgets")
    data object Contacts : AkRoute("contacts")
    data object Settings : AkRoute("settings")
    data object ShadeSetup : AkRoute("shade_setup")
    data object DesignPreview : AkRoute("design_preview")
    data object KeyboardSetup : AkRoute("keyboard_setup")
}
