package dev.pukan.metroprague.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    private fun resolve(vararg tags: String) = AppLanguage.fromLanguageTags(tags.toList())

    @Test
    fun `every language resolves from its own tag`() {
        AppLanguage.entries.forEach { language ->
            assertEquals(language, resolve(language.languageTag.orEmpty()))
        }
    }

    @Test
    fun `no app locale follows the system`() {
        assertEquals(AppLanguage.System, resolve())
    }

    @Test
    fun `region and script qualifiers are ignored`() {
        assertEquals(AppLanguage.German, resolve("de-AT"))
        assertEquals(AppLanguage.Czech, resolve("cs-CZ"))
        assertEquals(AppLanguage.Slovak, resolve("sk-Latn-SK"))
        assertEquals(AppLanguage.English, resolve("en-GB-u-hc-h23"))
    }

    @Test
    fun `unsupported or malformed locale follows the system`() {
        assertEquals(AppLanguage.System, resolve("fr-FR"))
        assertEquals(AppLanguage.System, resolve("not a tag"))
        assertEquals(AppLanguage.System, resolve("und"))
    }

    @Test
    fun `first supported locale wins, as in resource resolution`() {
        assertEquals(AppLanguage.Slovak, resolve("fr-FR", "sk-SK", "de-DE"))
    }
}
