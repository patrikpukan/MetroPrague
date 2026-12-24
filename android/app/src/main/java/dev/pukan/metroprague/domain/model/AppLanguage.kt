package dev.pukan.metroprague.domain.model

import java.util.Locale

/** The app's language choices. [languageTag] is the BCP 47 tag, or null to follow the system. */
enum class AppLanguage(val languageTag: String?) {
    System(null),
    English("en"),
    Czech("cs"),
    Slovak("sk"),
    German("de");

    companion object {
        /**
         * Resolves the app-specific locales to the first supported language, ignoring region and
         * script ("de-AT" is [German]). Without a supported locale the app follows the system.
         */
        fun fromLanguageTags(tags: List<String>): AppLanguage =
            tags.firstNotNullOfOrNull { tag ->
                val language = Locale.forLanguageTag(tag).language
                entries.firstOrNull { it.languageTag == language }
            } ?: System
    }
}
