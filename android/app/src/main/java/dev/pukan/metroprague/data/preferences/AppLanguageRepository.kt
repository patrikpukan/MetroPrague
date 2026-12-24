package dev.pukan.metroprague.data.preferences

import dev.pukan.metroprague.domain.model.AppLanguage

/**
 * The app's own language. The platform stores it and can change it at any time from the system
 * settings, so read it again whenever the app returns to the foreground.
 */
interface AppLanguageRepository {
    fun getLanguage(): AppLanguage
    fun setLanguage(language: AppLanguage)
}
