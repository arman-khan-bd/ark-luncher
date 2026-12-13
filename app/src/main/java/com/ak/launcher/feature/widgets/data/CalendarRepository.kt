package com.ak.launcher.feature.widgets.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CalendarEventItem(
    val id: Long,
    val title: String,
    val beginMillis: Long,
    val allDay: Boolean,
)

sealed interface CalendarUiState {
    data object PermissionRequired : CalendarUiState
    data class Loaded(val events: List<CalendarEventItem>) : CalendarUiState
}

@Singleton
class CalendarRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CALENDAR,
    ) == PackageManager.PERMISSION_GRANTED

    suspend fun loadUpcomingEvents(): CalendarUiState = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext CalendarUiState.PermissionRequired

        val now = System.currentTimeMillis()
        val end = now + 7L * 24L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, now)
        ContentUris.appendId(builder, end)

        val events = mutableListOf<CalendarEventItem>()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY,
        )

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)

                while (cursor.moveToNext() && events.size < 6) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isNotEmpty()) {
                        events.add(
                            CalendarEventItem(
                                id = cursor.getLong(idIdx),
                                title = title,
                                beginMillis = cursor.getLong(beginIdx),
                                allDay = cursor.getInt(allDayIdx) == 1,
                            ),
                        )
                    }
                }
            }
        }

        CalendarUiState.Loaded(events)
    }
}
