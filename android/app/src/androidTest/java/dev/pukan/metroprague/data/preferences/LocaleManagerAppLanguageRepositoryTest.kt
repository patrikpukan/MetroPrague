package dev.pukan.metroprague.data.preferences

import android.app.LocaleManager
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.pukan.metroprague.domain.model.AppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs against the device's real [LocaleManager]. */
@RunWith(AndroidJUnit4::class)
class LocaleManagerAppLanguageRepositoryTest {

    private val localeManager = InstrumentationRegistry.getInstrumentation().targetContext
        .getSystemService(LocaleManager::class.java)
    private val repository = LocaleManagerAppLanguageRepository(localeManager)
    private lateinit var originalLocales: LocaleList

    @Before
    fun setUp() {
        originalLocales = localeManager.applicationLocales
    }

    @After
    fun tearDown() {
        localeManager.applicationLocales = originalLocales
    }

    @Test
    fun setLanguage_storesEveryLanguageInTheFramework() {
        AppLanguage.entries.forEach { language ->
            repository.setLanguage(language)

            assertEquals(language, repository.getLanguage())
            assertEquals(language.languageTag.orEmpty(), localeManager.applicationLocales.toLanguageTags())
        }
    }

    @Test
    fun setLanguage_systemClearsTheAppLocale() {
        repository.setLanguage(AppLanguage.Czech)
        repository.setLanguage(AppLanguage.System)

        assertTrue(localeManager.applicationLocales.isEmpty)
    }

    @Test
    fun getLanguage_readsRegionQualifiedLocaleSetOutsideTheApp() {
        localeManager.applicationLocales = LocaleList.forLanguageTags("de-AT")

        assertEquals(AppLanguage.German, repository.getLanguage())
    }
}
