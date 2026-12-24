package dev.vitalab.snapclean.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.vitalab.snapclean.ui.theme.AccentColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.snapCleanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "snapclean_settings"
)

data class UserPreferences(
    val defaultTimerDays: Int = 3,
    val remindersEnabled: Boolean = false,
    val instantTriageEnabled: Boolean = false,
    val overlayEnabled: Boolean = false,
    val popupDelaySeconds: Int = 1,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.TEAL,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val totalBytesFreed: Long = 0L
)

typealias AppSettings = UserPreferences

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_TIMER_DAYS = intPreferencesKey("default_timer_days")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val INSTANT_TRIAGE_ENABLED = booleanPreferencesKey("instant_triage_enabled")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val POPUP_DELAY_SECONDS = intPreferencesKey("popup_delay_seconds")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val TOTAL_BYTES_FREED = longPreferencesKey("total_bytes_freed")
    }

    val preferences: Flow<UserPreferences> = context.snapCleanDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        val accentName = prefs[Keys.ACCENT_COLOR] ?: AccentColor.TEAL.name
        val accentColor = AccentColor.entries.firstOrNull { it.name == accentName } ?: AccentColor.TEAL
        val languageName = prefs[Keys.APP_LANGUAGE] ?: AppLanguage.SYSTEM.name
        val appLanguage = AppLanguage.entries.firstOrNull { it.name == languageName } ?: AppLanguage.SYSTEM
        val defaultDays = prefs[Keys.DEFAULT_TIMER_DAYS] ?: 3
        val validDays = if (defaultDays in listOf(1, 3, 7)) defaultDays else 3
        val rawDelay = prefs[Keys.POPUP_DELAY_SECONDS] ?: 1
        val validDelay = if (rawDelay in listOf(0, 1, 2, 5)) rawDelay else 1
        UserPreferences(
            defaultTimerDays = validDays,
            remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
            instantTriageEnabled = prefs[Keys.INSTANT_TRIAGE_ENABLED] ?: false,
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
            popupDelaySeconds = validDelay,
            themeMode = themeMode,
            accentColor = accentColor,
            appLanguage = appLanguage,
            totalBytesFreed = (prefs[Keys.TOTAL_BYTES_FREED] ?: 0L).coerceAtLeast(0L)
        )
    }

    suspend fun setDefaultTimerDays(days: Int) {
        val normalized = if (days in listOf(1, 3, 7)) days else 3
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_TIMER_DAYS] = normalized
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.REMINDERS_ENABLED] = enabled
        }
    }

    suspend fun setInstantTriageEnabled(enabled: Boolean) {
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.INSTANT_TRIAGE_ENABLED] = enabled
        }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.OVERLAY_ENABLED] = enabled
        }
    }

    suspend fun setPopupDelaySeconds(seconds: Int) {
        val normalized = if (seconds in listOf(0, 1, 2, 5)) seconds else 1
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.POPUP_DELAY_SECONDS] = normalized
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setAccentColor(accentColor: AccentColor) {
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.ACCENT_COLOR] = accentColor.name
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.snapCleanDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.name
        }
    }

    suspend fun addBytesFreed(bytes: Long) {
        if (bytes <= 0L) return
        context.snapCleanDataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_BYTES_FREED] ?: 0L
            prefs[Keys.TOTAL_BYTES_FREED] = current + bytes
        }
    }
}
