package dev.pukan.metroprague.ui.screens.settings

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dev.pukan.metroprague.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Switches the language of the real app through the framework's [LocaleManager]. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class LanguageSwitchTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createEmptyComposeRule()

    private val localeManager = InstrumentationRegistry.getInstrumentation().targetContext
        .getSystemService(LocaleManager::class.java)
    private lateinit var originalLocales: LocaleList
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        originalLocales = localeManager.applicationLocales
        localeManager.applicationLocales = LocaleList.forLanguageTags("en")
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario.close()
        localeManager.applicationLocales = originalLocales
    }

    @Test
    fun choosingALanguage_translatesTheApp() {
        waitForClickable("Settings")
        composeRule.onNode(hasText("Settings") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Language") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Čeština") and hasClickAction()).performClick()

        // The bottom navigation and the Language row, after the activity is recreated.
        waitForClickable("Nastavení")
        composeRule.onNode(hasText("Jazyk") and hasText("Čeština") and hasClickAction()).assertIsDisplayed()
        assertEquals("cs", localeManager.applicationLocales.toLanguageTags())
    }

    @Test
    fun changeMadeWhileTheAppIsStopped_showsOnReturn() {
        waitForClickable("Settings")
        composeRule.onNode(hasText("Settings") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Language") and hasText("English") and hasClickAction()).assertIsDisplayed()

        scenario.moveToState(Lifecycle.State.CREATED)
        localeManager.applicationLocales = LocaleList.forLanguageTags("de")
        scenario.moveToState(Lifecycle.State.RESUMED)

        waitForClickable("Einstellungen")
        composeRule.onNode(hasText("Sprache") and hasText("Deutsch") and hasClickAction()).assertIsDisplayed()
    }

    private fun waitForClickable(text: String) =
        composeRule.waitUntilAtLeastOneExists(hasText(text) and hasClickAction(), timeoutMillis = 10_000)
}
