package dev.pukan.metroprague.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pukan.metroprague.data.preferences.AppLanguageRepository
import dev.pukan.metroprague.data.preferences.UserPreferencesRepository
import dev.pukan.metroprague.domain.model.AppLanguage
import dev.pukan.metroprague.domain.model.AppVersion
import dev.pukan.metroprague.domain.model.ThemePreference
import dev.pukan.metroprague.domain.repository.MetroDataRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: UserPreferencesRepository,
    private val appLanguageRepository: AppLanguageRepository,
    private val metroDataRepository: MetroDataRepository,
    private val appVersion: AppVersion,
) : ViewModel() {

    private data class TransientState(
        val language: AppLanguage,
        val activeDialog: SettingsDialog = SettingsDialog.None,
    )

    private val transient = MutableStateFlow(TransientState(language = appLanguageRepository.getLanguage()))

    val uiState: StateFlow<SettingsUiState> =
        combine(repository.themePreference, transient, metroDataRepository.status) { theme, tr, data ->
            SettingsUiState(
                theme = theme,
                language = tr.language,
                activeDialog = tr.activeDialog,
                metroData = data,
                versionName = appVersion.name,
                versionCode = appVersion.code,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(
                language = transient.value.language,
                versionName = appVersion.name,
                versionCode = appVersion.code,
            ),
        )

    fun openThemeSelection() {
        transient.update { it.copy(activeDialog = SettingsDialog.ThemeSelection) }
    }

    fun selectTheme(theme: ThemePreference) {
        transient.update { it.copy(activeDialog = SettingsDialog.None) }
        viewModelScope.launch { repository.setThemePreference(theme) }
    }

    fun openLanguageSelection() {
        transient.update { it.copy(activeDialog = SettingsDialog.LanguageSelection) }
    }

    fun selectLanguage(language: AppLanguage) {
        transient.update { it.copy(activeDialog = SettingsDialog.None) }
        appLanguageRepository.setLanguage(language)
        refreshLanguage()
    }

    /** Picks up a change made outside the app, in the system's App languages settings. */
    fun refreshLanguage() {
        val language = appLanguageRepository.getLanguage()
        transient.update { it.copy(language = language) }
    }

    fun openChangelog() {
        transient.update { it.copy(activeDialog = SettingsDialog.Changelog) }
    }

    fun dismissDialog() {
        transient.update { it.copy(activeDialog = SettingsDialog.None) }
    }

    fun reloadData() {
        viewModelScope.launch { metroDataRepository.reload() }
    }
}
