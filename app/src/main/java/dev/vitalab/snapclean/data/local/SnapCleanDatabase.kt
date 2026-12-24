package dev.vitalab.snapclean.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [ScreenshotRuleEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(ScreenshotConverters::class)
abstract class SnapCleanDatabase : RoomDatabase() {
    abstract fun screenshotRuleDao(): ScreenshotRuleDao

    companion object {
        fun create(context: Context): SnapCleanDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SnapCleanDatabase::class.java,
                "snapclean.db"
            ).build()
    }
}
