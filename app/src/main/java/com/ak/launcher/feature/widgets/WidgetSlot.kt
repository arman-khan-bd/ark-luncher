package com.ak.launcher.feature.widgets

enum class BuiltinWidgetType(val displayName: String, val defaultColSpan: Int, val defaultHeightDp: Int) {
    HUD_CLOCK("HUD Clock", 1, 136),
    DATE_RING("Date Ring", 1, 136),
    BATTERY("Battery", 1, 140),
    STORAGE("Storage", 1, 140),
    MEMORY("Memory", 2, 136),
    APP_USAGE("App Usage Gauge", 2, 156),
    WEATHER("Weather (Open-Meteo)", 2, 144),
    CALENDAR("Calendar", 2, 152),
    MUSIC("Music Controls", 2, 136),
    QUICK_NOTES("Quick Notes", 2, 144);

    companion object {
        fun fromName(raw: String?): BuiltinWidgetType? =
            entries.firstOrNull { it.name == raw }
    }
}
