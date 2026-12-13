package com.ak.launcher.feature.keyboard

import com.ak.launcher.core.database.dao.LearnedWordDao
import com.ak.launcher.core.database.entity.LearnedWordEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Local on-device suggestion & learning engine.
 * Strictly skips both reading learned words and writing new words during password/incognito input.
 */
@Singleton
class KeyboardDictionaryRepository @Inject constructor(
    private val learnedWordDao: LearnedWordDao,
) {
    private val builtInConsoleCommands = listOf(
        "apps",
        "contacts",
        "settings",
        "theme console",
        "theme grid",
        "keyboard",
        "clear",
        "help",
        "status",
    )

    fun suggestionsFor(
        prefix: String,
        mode: KeyboardMode,
        isSensitiveSession: Boolean,
        learningEnabled: Boolean,
    ): Flow<List<String>> {
        val cleanPrefix = prefix.trim()
        if (isSensitiveSession) return flowOf(emptyList())

        if (mode == KeyboardMode.HOME_CONSOLE) {
            val matches = if (cleanPrefix.isEmpty()) {
                builtInConsoleCommands.take(5)
            } else {
                builtInConsoleCommands.filter {
                    it.startsWith(cleanPrefix, ignoreCase = true)
                }.take(5)
            }
            return flowOf(matches)
        }

        if (!learningEnabled || cleanPrefix.isEmpty()) {
            return flowOf(emptyList())
        }

        return learnedWordDao.suggestByPrefix(cleanPrefix.lowercase(), limit = 5)
            .map { entities -> entities.map { it.word } }
    }

    suspend fun recordCommittedWord(
        rawWord: String,
        isSensitiveSession: Boolean,
        learningEnabled: Boolean,
    ) {
        if (isSensitiveSession || !learningEnabled) return
        val word = rawWord.trim()
        if (word.length < 2 || word.length > 32) return
        if (word.any { !it.isLetterOrDigit() && it != '_' && it != '-' }) return

        val normalized = word.lowercase()
        val existing = learnedWordDao.getWord(normalized)
        learnedWordDao.upsert(
            LearnedWordEntity(
                word = normalized,
                usageCount = (existing?.usageCount ?: 0) + 1,
                lastUsedEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun clearLearnedWords() {
        learnedWordDao.clearAll()
    }
}
