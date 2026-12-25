package dev.vitalab.snapclean.data.local

import androidx.annotation.StringRes
import dev.vitalab.snapclean.R

enum class ScreenshotStatus {
    NEW,
    SCHEDULED,
    KEPT
}

enum class TimerOption(
    val durationMillis: Long,
    @StringRes val labelRes: Int
) {
    ONE_HOUR(60L * 60L * 1000L, R.string.timer_1h),
    ONE_DAY(24L * 60L * 60L * 1000L, R.string.timer_1d),
    THREE_DAYS(3L * 24L * 60L * 60L * 1000L, R.string.timer_3d),
    SEVEN_DAYS(7L * 24L * 60L * 60L * 1000L, R.string.timer_7d);

    companion object {
        fun fromDefaultDays(days: Int): TimerOption = when (days) {
            1 -> ONE_DAY
            7 -> SEVEN_DAYS
            else -> THREE_DAYS
        }
    }
}

enum class ThemeMode(
    @StringRes val labelRes: Int
) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark)
}

enum class AppLanguage(
    @StringRes val labelRes: Int,
    val languageTag: String?
) {
    SYSTEM(R.string.language_system, null),
    RU(R.string.language_ru, "ru"),
    EN(R.string.language_en, "en")
}

enum class ScreenshotSortMode(
    @StringRes val labelRes: Int
) {
    NEWEST(R.string.sort_newest),
    OLDEST(R.string.sort_oldest),
    LARGEST(R.string.sort_largest)
}


