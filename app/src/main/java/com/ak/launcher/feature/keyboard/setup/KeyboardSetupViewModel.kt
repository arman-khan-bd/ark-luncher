package com.ak.launcher.feature.keyboard.setup

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.model.SecondLanguage
import com.ak.launcher.feature.keyboard.KeyboardClipboardStore
import com.ak.launcher.feature.keyboard.KeyboardDictionaryRepository
import com.ak.launcher.feature.keyboard.ime.AkInputMethodService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KeyboardSetupUiState(
    val isImeEnabledInSystem: Boolean = false,
    val isImeSelectedAsDefault: Boolean = false,
    val preferences: LauncherPreferences = LauncherPreferences(),
)

@HiltViewModel
class KeyboardSetupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val dictionaryRepository: KeyboardDictionaryRepository,
    private val clipboardStore: KeyboardClipboardStore,
) : ViewModel() {

    private val imeStatus = MutableStateFlow(false to false)

    val uiState: StateFlow<KeyboardSetupUiState> = combine(
        imeStatus,
        preferencesManager.preferencesFlow,
    ) { (enabled, selected), prefs ->
        KeyboardSetupUiState(
            isImeEnabledInSystem = enabled,
            isImeSelectedAsDefault = selected,
            preferences = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KeyboardSetupUiState(),
    )

    init {
        refreshSystemImeStatus()
    }

    fun refreshSystemImeStatus() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val expectedComponent = ComponentName(context, AkInputMethodService::class.java)
        val enabled = imm?.enabledInputMethodList?.any {
            it.component == expectedComponent || it.packageName == context.packageName
        } ?: false

        val currentDefault = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull()
        val selected = currentDefault == expectedComponent.flattenToShortString() ||
            currentDefault == expectedComponent.flattenToString()

        imeStatus.value = enabled to selected
    }

    fun setSecondLanguage(language: SecondLanguage) {
        viewModelScope.launch { preferencesManager.setKeyboardSecondLanguage(language) }
    }

    fun setKeyHeightDp(heightDp: Int) {
        viewModelScope.launch { preferencesManager.setKeyboardHeightDp(heightDp) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setKeyboardVibrationEnabled(enabled) }
    }

    fun setCircleKeys(circle: Boolean) {
        viewModelScope.launch { preferencesManager.setKeyboardCircleKeys(circle) }
    }

    fun setLearningEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setKeyboardLearningEnabled(enabled) }
    }

    fun clearLocalKeyboardData() {
        viewModelScope.launch {
            dictionaryRepository.clearLearnedWords()
            clipboardStore.clearAll()
        }
    }
}
