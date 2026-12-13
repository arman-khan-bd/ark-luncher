package com.ak.launcher.feature.keyboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only clipboard cache for non-sensitive input sessions.
 * Never reads or records clipboard text while [isSensitiveSession] is active.
 */
@Singleton
class KeyboardClipboardStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val clipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    private val _items = MutableStateFlow<List<String>>(emptyList())
    val items: StateFlow<List<String>> = _items.asStateFlow()

    fun refreshFromSystem(isSensitiveSession: Boolean) {
        if (isSensitiveSession) return
        val clip = clipboardManager?.primaryClip ?: return
        if (clip.itemCount <= 0) return

        // Respect Android 13+ sensitive clip flag if present
        val isMarkedSensitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            ClipboardSensitivityApi24.isMarkedSensitive(clip.description)
        } else {
            false
        }
        if (isMarkedSensitive) return

        val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (text.isBlank()) return
        addNonSensitiveEntry(text)
    }

    fun addNonSensitiveEntry(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + _items.value.filterNot { it == clean }).take(12)
        _items.value = updated
    }

    fun clearAll() {
        _items.value = emptyList()
        runCatching {
            clipboardManager?.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private object ClipboardSensitivityApi24 {
        fun isMarkedSensitive(description: ClipDescription?): Boolean {
            return description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
        }
    }
}
