package com.melo.music.util

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

object LocaleHelper {

    private const val PREFS = "melo_settings"
    private const val KEY_APP_LANGUAGE = "app_language"

    const val LANG_SYSTEM = "system"
    const val LANG_EN = "en"
    const val LANG_RU = "ru"
    const val LANG_ES = "es"
    const val LANG_FR = "fr"
    const val LANG_HI = "hi"

    val SUPPORTED_LANGS = setOf(LANG_EN, LANG_RU, LANG_ES, LANG_FR, LANG_HI)

    fun getSavedLanguage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_APP_LANGUAGE, LANG_SYSTEM) ?: LANG_SYSTEM

    fun resolveLangCode(context: Context? = null): String {
        val saved = context?.let { getSavedLanguage(it) } ?: com.melo.music.settings.AppSettings.appLanguage
        if (saved in SUPPORTED_LANGS) return saved
        val sys = Locale.getDefault().language.lowercase()
        return if (sys in SUPPORTED_LANGS) sys else LANG_EN
    }

    fun wrap(base: Context): Context {
        val lang = getSavedLanguage(base)
        if (lang == LANG_SYSTEM) return base
        val locale = Locale.forLanguageTag(lang)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
