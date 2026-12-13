package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

object HomeWidgetKind {
    const val BUILTIN = "BUILTIN"
    const val APP_WIDGET = "APP_WIDGET"
}

@Entity(tableName = "home_widgets")
data class HomeWidgetEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val builtinType: String? = null,
    val appWidgetId: Int? = null,
    val providerPackage: String? = null,
    val providerClass: String? = null,
    val label: String,
    val colSpan: Int = 1,
    val heightDp: Int = 140,
    val sortOrder: Int = 0,
)
