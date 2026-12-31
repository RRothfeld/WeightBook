package de.weightbook.app.data.prefs

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object LocaleHelper {

    fun applyAppLanguage(language: AppLanguage) {
        val locales = if (language.languageTag == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.languageTag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun resolveLocale(language: AppLanguage): Locale {
        val tag = language.languageTag
        return if (tag != null) Locale.forLanguageTag(tag) else Locale.getDefault()
    }

    fun localizedContext(context: Context, language: AppLanguage): Context {
        val tag = language.languageTag ?: return context
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
