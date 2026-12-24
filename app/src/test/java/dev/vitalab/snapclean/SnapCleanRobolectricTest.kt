package dev.vitalab.snapclean

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.vitalab.snapclean.data.local.AppLanguage
import dev.vitalab.snapclean.data.local.ScreenshotRuleEntity
import dev.vitalab.snapclean.data.local.ScreenshotStatus
import dev.vitalab.snapclean.data.local.SnapCleanDatabase
import dev.vitalab.snapclean.data.local.UserPreferencesRepository
import dev.vitalab.snapclean.ui.theme.AccentColor
import dev.vitalab.snapclean.util.Formatters
import dev.vitalab.snapclean.util.LocaleHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SnapCleanRobolectricTest {

    @Test
    fun appNameMatchesSnapClean() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SnapClean", context.getString(R.string.app_name))
    }

    @Test
    fun formatRemainingTimeAndBytesInEnglish() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = LocaleHelper.localizedContext(baseContext, AppLanguage.EN)
        val now = 1_000_000_000L

        assertEquals("Expired", Formatters.formatRemainingTime(enContext, now - 1000L, now))
        assertEquals(
            "In 2 d",
            Formatters.formatRemainingTime(enContext, now + 2L * 24L * 3600L * 1000L + 1000L, now)
        )
        assertEquals(
            "In 5 h",
            Formatters.formatRemainingTime(enContext, now + 5L * 3600L * 1000L + 1000L, now)
        )

        assertEquals("512 B", Formatters.formatBytes(enContext, 512L))
        assertEquals("2 KB", Formatters.formatBytes(enContext, 2048L))
        assertEquals("1.5 MB", Formatters.formatBytes(enContext, 1_572_864L))
    }

    @Test
    fun formatRemainingTimeAndBytesInRussian() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val ruContext = LocaleHelper.localizedContext(baseContext, AppLanguage.RU)
        val now = 1_000_000_000L

        assertEquals("Просрочен", Formatters.formatRemainingTime(ruContext, now - 1000L, now))
        assertEquals(
            "Через 2 д",
            Formatters.formatRemainingTime(ruContext, now + 2L * 24L * 3600L * 1000L + 1000L, now)
        )
        assertEquals(
            "Через 5 ч",
            Formatters.formatRemainingTime(ruContext, now + 5L * 3600L * 1000L + 1000L, now)
        )

        assertEquals("512 Б", Formatters.formatBytes(ruContext, 512L))
        assertEquals("2 КБ", Formatters.formatBytes(ruContext, 2048L))
        assertEquals("1,5 МБ", Formatters.formatBytes(ruContext, 1_572_864L))
    }

    @Test
    fun pluralFormsEnglishAndRussianMatchGrammarRules() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = LocaleHelper.localizedContext(baseContext, AppLanguage.EN)
        val ruContext = LocaleHelper.localizedContext(baseContext, AppLanguage.RU)

        assertEquals(
            "1 expired screenshot · 1.5 MB",
            enContext.resources.getQuantityString(R.plurals.notification_expired_body, 1, 1, "1.5 MB")
        )
        assertEquals(
            "2 expired screenshots · 3 MB",
            enContext.resources.getQuantityString(R.plurals.notification_expired_body, 2, 2, "3 MB")
        )

        assertEquals(
            "Просрочен 1 скриншот · 1,5 МБ",
            ruContext.resources.getQuantityString(R.plurals.notification_expired_body, 1, 1, "1,5 МБ")
        )
        assertEquals(
            "Просрочено 2 скриншота · 3 МБ",
            ruContext.resources.getQuantityString(R.plurals.notification_expired_body, 2, 2, "3 МБ")
        )
        assertEquals(
            "Просрочено 5 скриншотов · 8 МБ",
            ruContext.resources.getQuantityString(R.plurals.notification_expired_body, 5, 5, "8 МБ")
        )
        assertEquals(
            "21 скриншот",
            ruContext.resources.getQuantityString(R.plurals.screenshots_count, 21, 21)
        )
    }

    @Test
    fun roomInsertIfAbsentDeduplicatesAndUpdatesStatus() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SnapCleanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.screenshotRuleDao()
            val firstInsert = dao.insertRuleIfAbsent(
                ScreenshotRuleEntity(
                    mediaStoreId = 42L,
                    status = ScreenshotStatus.NEW,
                    deleteAtTimestamp = null,
                    fileSizeBytes = 123_456L
                )
            )
            val secondInsert = dao.insertRuleIfAbsent(
                ScreenshotRuleEntity(
                    mediaStoreId = 42L,
                    status = ScreenshotStatus.NEW,
                    deleteAtTimestamp = null,
                    fileSizeBytes = 123_456L
                )
            )
            assertEquals(42L, firstInsert)
            assertEquals(-1L, secondInsert)

            dao.upsertRule(
                ScreenshotRuleEntity(
                    mediaStoreId = 42L,
                    status = ScreenshotStatus.KEPT,
                    deleteAtTimestamp = null,
                    fileSizeBytes = 123_456L
                )
            )
            val loaded = dao.getRuleById(42L)
            assertNotNull(loaded)
            assertEquals(ScreenshotStatus.KEPT, loaded?.status)
        } finally {
            db.close()
        }
    }

    @Test
    fun preferencesPersistAccentColorPopupDelayAndLanguage() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)
        assertEquals(AppLanguage.SYSTEM, repo.preferences.first().appLanguage)

        repo.setAccentColor(AccentColor.CORAL)
        repo.setPopupDelaySeconds(2)
        repo.setAppLanguage(AppLanguage.RU)

        val prefsRu = repo.preferences.first()
        assertEquals(AccentColor.CORAL, prefsRu.accentColor)
        assertEquals(2, prefsRu.popupDelaySeconds)
        assertEquals(AppLanguage.RU, prefsRu.appLanguage)

        repo.setAppLanguage(AppLanguage.EN)
        repo.setPopupDelaySeconds(99) // invalid value normalizes to 1
        val prefsEn = repo.preferences.first()
        assertEquals(AppLanguage.EN, prefsEn.appLanguage)
        assertEquals(1, prefsEn.popupDelaySeconds)
    }

    @Test
    fun aboutCardStringsLocalizedInEnglishAndRussian() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = LocaleHelper.localizedContext(baseContext, AppLanguage.EN)
        val ruContext = LocaleHelper.localizedContext(baseContext, AppLanguage.RU)

        assertEquals("About", enContext.getString(R.string.settings_about_title))
        assertEquals("Version 1.0.0", enContext.getString(R.string.about_version, "1.0.0"))
        assertEquals("Privacy Policy", enContext.getString(R.string.about_privacy_policy))
        assertEquals("vitalab-dev · MIT License", enContext.getString(R.string.about_license))

        assertEquals("О приложении", ruContext.getString(R.string.settings_about_title))
        assertEquals("Версия 1.0.0", ruContext.getString(R.string.about_version, "1.0.0"))
        assertEquals("Политика конфиденциальности", ruContext.getString(R.string.about_privacy_policy))
        assertEquals("vitalab-dev · MIT License", ruContext.getString(R.string.about_license))
    }
}
