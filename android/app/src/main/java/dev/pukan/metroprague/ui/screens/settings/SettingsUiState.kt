package dev.pukan.metroprague.ui.screens.settings

import androidx.annotation.StringRes
import dev.pukan.metroprague.R
import dev.pukan.metroprague.domain.model.AppLanguage
import dev.pukan.metroprague.domain.model.ThemePreference
import dev.pukan.metroprague.domain.repository.MetroDataStatus

sealed interface SettingsDialog {
    data object None : SettingsDialog
    data object ThemeSelection : SettingsDialog
    data object LanguageSelection : SettingsDialog
    data object Changelog : SettingsDialog
}

data class ChangelogEntry(
    val version: String,
    @param:StringRes val notes: List<Int>,
)

data class SettingsUiState(
    val theme: ThemePreference = ThemePreference.System,
    val language: AppLanguage = AppLanguage.System,
    val metroData: MetroDataStatus = MetroDataStatus(),
    val activeDialog: SettingsDialog = SettingsDialog.None,
    // Preview and test defaults; SettingsViewModel fills these from BuildConfig.
    val versionName: String = "1.0.0",
    val versionCode: Int = 1,
    val changelogEntries: List<ChangelogEntry> = listOf(
        ChangelogEntry(
            version = "1.0.0",
            notes = listOf(
                R.string.settings_changelog_1_0_note_1,
                R.string.settings_changelog_1_0_note_2,
                R.string.settings_changelog_1_0_note_3,
            ),
        ),
    ),
)
