package dev.pukan.metroprague

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.os.Bundle
import android.os.LocaleList
import androidx.test.runner.AndroidJUnitRunner
import dagger.hilt.android.testing.HiltTestApplication

class HiltTestRunner : AndroidJUnitRunner() {
    private val localeManager get() = targetContext.getSystemService(LocaleManager::class.java)
    private var originalLocales = LocaleList.getEmptyLocaleList()

    override fun newApplication(cl: ClassLoader?, name: String?, context: Context?): Application =
        super.newApplication(cl, HiltTestApplication::class.java.name, context)

    /** The UI tests match English text, so they pin the app's language whatever the device uses. */
    override fun onCreate(arguments: Bundle?) {
        originalLocales = localeManager.applicationLocales
        localeManager.applicationLocales = LocaleList.forLanguageTags("en")
        super.onCreate(arguments)
    }

    override fun finish(resultCode: Int, results: Bundle?) {
        localeManager.applicationLocales = originalLocales
        super.finish(resultCode, results)
    }
}
