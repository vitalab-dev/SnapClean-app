package dev.vitalab.snapclean.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

@Entity(tableName = "screenshot_rules")
data class ScreenshotRuleEntity(
    @PrimaryKey val mediaStoreId: Long,
    val status: ScreenshotStatus,
    val deleteAtTimestamp: Long?,
    val fileSizeBytes: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

class ScreenshotConverters {
    @TypeConverter
    fun fromStatus(status: ScreenshotStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): ScreenshotStatus =
        ScreenshotStatus.entries.firstOrNull { it.name == value } ?: ScreenshotStatus.NEW
}
