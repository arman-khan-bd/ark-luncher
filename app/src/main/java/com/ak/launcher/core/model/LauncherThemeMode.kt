package com.ak.launcher.core.model

enum class LauncherThemeMode(val label: String) {
    CONSOLE("Console"),
    GRID("Grid"),
}

enum class SecondLanguage(
    val code: String,
    val displayName: String,
) {
    NONE("OFF", "None"),
    SPANISH("ES", "Spanish"),
    FRENCH("FR", "French"),
    GERMAN("DE", "German"),
    RUSSIAN("RU", "Russian"),
    ARABIC("AR", "Arabic"),
}

enum class AccentPreset(val label: String, val colorHex: Long) {
    CYAN("Cyan", 0xFF02C2DB),
    ICE("Ice Teal", 0xFF5CE1E6),
    EMERALD("Emerald", 0xFF2EE6A6),
    AMBER("Amber", 0xFFFFA928),
    CRIMSON("Crimson", 0xFFFF4D5E),
}

enum class WallpaperStyle(val label: String) {
    BLURRED_ARCS("Blurred Arcs"),
    TECH_GRID("Tech Grid"),
    PURE_VOID("Pure Void"),
}

enum class FontPreset(val label: String) {
    RAJDHANI_MONO("Rajdhani + Mono"),
    MONO_ONLY("Mono Terminal"),
    SANS_MONO("Clean Sans + Mono"),
}

enum class AnimationSpeed(val label: String, val durationMultiplier: Float) {
    OFF("Paused", 0f),
    SLOW("Slow", 1.7f),
    NORMAL("Normal", 1.0f),
    FAST("Fast", 0.55f),
}

enum class GaugeStyle(val label: String) {
    RING("Solid Ring"),
    DASHED("Dashed Ring"),
    MINIMAL("Numeric"),
}

enum class GestureAction(val label: String) {
    NONE("Disabled"),
    SYSTEM_LOG("System Log"),
    APP_MENU("App Menu"),
    WIDGETS("Widgets"),
    UNIVERSAL_SEARCH("Universal Search"),
    TORCH("Toggle Torch"),
    LOCK_SCREEN("Lock Screen"),
    FOCUS_MODE("Focus Mode"),
    TOGGLE_THEME("Switch Theme"),
}
