package dev.pukan.metroprague.data.preferences

import android.app.LocaleManager
import android.os.LocaleList
import dev.pukan.metroprague.domain.model.AppLanguage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocaleManagerAppLanguageRepository @Inject constructor(
    private val localeManager: LocaleManager,
) : AppLanguageRepository {

    override fun getLanguage(): AppLanguage =
        AppLanguage.fromLanguageTags(localeManager.applicationLocales.toLanguageTags().split(','))

    override fun setLanguage(language: AppLanguage) {
        localeManager.applicationLocales = LocaleList.forLanguageTags(language.languageTag.orEmpty())
    }
}
