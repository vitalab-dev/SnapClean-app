package dev.vitalab.snapclean.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import dev.vitalab.snapclean.data.local.AppLanguage
import java.util.Locale

object LocaleHelper {

    private const val PREFS_NAME = "snapclean_locale_cache"
    private const val KEY_LANGUAGE = "app_language"

    fun saveCachedLanguage(context: Context, language: AppLanguage) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, language.name)
                .commit()
        }
    }

    fun getCachedLanguage(context: Context): AppLanguage {
        val stored = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, null)
        }.getOrNull()
        return AppLanguage.entries.firstOrNull { it.name == stored } ?: AppLanguage.SYSTEM
    }

    fun readPlatformAppLanguage(context: Context): AppLanguage? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val locales = runCatching {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales
        }.getOrNull() ?: return null
        if (locales.isEmpty) return AppLanguage.SYSTEM
        val tag = locales[0]?.language?.lowercase(Locale.ROOT) ?: return AppLanguage.SYSTEM
        return when (tag) {
            "ru" -> AppLanguage.RU
            "en" -> AppLanguage.EN
            else -> AppLanguage.SYSTEM
        }
    }

    fun applyPlatformLocale(context: Context, language: AppLanguage) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = runCatching {
            context.getSystemService(LocaleManager::class.java)
        }.getOrNull() ?: return

        val targetList = when (language) {
            AppLanguage.SYSTEM -> LocaleList.getEmptyLocaleList()
            AppLanguage.RU -> LocaleList.forLanguageTags("ru")
            AppLanguage.EN -> LocaleList.forLanguageTags("en")
        }
        val currentTags = manager.applicationLocales.toLanguageTags()
        val targetTags = targetList.toLanguageTags()
        if (currentTags != targetTags) {
            runCatching { manager.applicationLocales = targetList }
        }
    }

    fun resolveLocale(language: AppLanguage): Locale {
        return when (language) {
            AppLanguage.RU -> Locale.Builder().setLanguage("ru").setRegion("RU").build()
            AppLanguage.EN -> Locale.ENGLISH
            AppLanguage.SYSTEM -> {
                val systemLocales = Resources.getSystem().configuration.locales
                if (!systemLocales.isEmpty) {
                    systemLocales[0] ?: Locale.getDefault()
                } else {
                    Locale.getDefault()
                }
            }
        }
    }

    fun activeLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (!locales.isEmpty) {
            locales[0] ?: Locale.getDefault()
        } else {
            Locale.getDefault()
        }
    }

    fun wrapBaseContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val cached = getCachedLanguage(base)
        if (cached == AppLanguage.SYSTEM) {
            return base
        }
        return localizedContext(base, cached)
    }

    fun localizedContext(context: Context, language: AppLanguage): Context {
        val locale = resolveLocale(language)
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return context.createConfigurationContext(config)
    }
}
