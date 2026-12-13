package com.ak.launcher.feature.contacts

import androidx.compose.ui.graphics.ImageBitmap

data class ContactEntry(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val phoneNumbers: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val photoUri: String? = null,
    val avatar: ImageBitmap? = null,
) {
    val primaryNumber: String? get() = phoneNumbers.firstOrNull()

    val initials: String
        get() {
            val parts = displayName.trim().split(" ").filter { it.isNotEmpty() }
            return when {
                parts.isEmpty() -> "?"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts.first().first()}${parts.last().first()}".uppercase()
            }
        }
}
