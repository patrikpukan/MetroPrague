package dev.pukan.metroprague.ui.screens.settings

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.intl.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pukan.metroprague.domain.repository.MetroDataStatus
import dev.pukan.metroprague.ui.theme.MetroPragueTheme
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsLocalizationTest {

    @Test
    fun czech_usesOneFewAndOtherForms() {
        assertCounts("cs", stations = 1, departures = 2, "1 stanice · 2 uložené odjezdy")
        assertCounts("cs", stations = 4, departures = 5, "4 stanice · 5 uložených odjezdů")
        assertCounts("cs", stations = 58, departures = 1, "58 stanic · 1 uložený odjezd")
    }

    @Test
    fun slovak_usesOneFewAndOtherForms() {
        assertCounts("sk", stations = 1, departures = 2, "1 stanica · 2 uložené odchody")
        assertCounts("sk", stations = 58, departures = 900, "58 staníc · 900 uložených odchodov")
    }

    @Test
    fun german_usesOneAndOtherFormsAndGroupsThousands() {
        assertCounts("de", stations = 1, departures = 1, "1 Station · 1 gespeicherte Abfahrt")
        assertCounts("de", stations = 58, departures = 1500, "58 Stationen · 1.500 gespeicherte Abfahrten")
    }

    @Test
    fun loadingProgress_isDeclinedByTheTotal() {
        assertText("cs", loading(1, 58), "Načítání odjezdů: 1 z 58 stanic…")
        assertText("sk", loading(0, 1), "Načítavanie odchodov: 0 z 1 stanice…")
        assertText("de", loading(1, 58), "Abfahrten werden geladen: 1 von 58 Stationen…")
    }

    @Test
    fun unsupportedLanguage_fallsBackToEnglish() {
        assertText("fr", loading(7, 58), "Loading departures: 7 of 58 stations…")
    }

    private fun loading(completed: Int, total: Int) =
        MetroDataStatus(canReload = true, isReloading = true, completedStations = completed, totalStations = total)

    private fun assertCounts(language: String, stations: Int, departures: Int, expected: String) = assertText(
        language,
        MetroDataStatus(stationCount = stations, departureCount = departures, reloadedAtMillis = 1_000),
        expected,
    )

    private fun assertText(language: String, status: MetroDataStatus, expected: String) = runComposeUiTest {
        setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(language))) {
                MetroPragueTheme { MetroDataSettings(status, onReload = {}) }
            }
        }
        onNodeWithText(expected).assertIsDisplayed()
    }
}
