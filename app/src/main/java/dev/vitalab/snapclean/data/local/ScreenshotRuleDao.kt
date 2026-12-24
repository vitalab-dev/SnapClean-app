package dev.vitalab.snapclean.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScreenshotRuleDao {

    @Query("SELECT * FROM screenshot_rules")
    fun observeAllRules(): Flow<List<ScreenshotRuleEntity>>

    @Query("SELECT * FROM screenshot_rules")
    suspend fun getAllRules(): List<ScreenshotRuleEntity>

    @Query("SELECT * FROM screenshot_rules WHERE status = :status")
    suspend fun getRulesByStatus(status: ScreenshotStatus): List<ScreenshotRuleEntity>

    @Query("SELECT * FROM screenshot_rules WHERE mediaStoreId = :mediaStoreId LIMIT 1")
    suspend fun getRuleById(mediaStoreId: Long): ScreenshotRuleEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRuleIfAbsent(rule: ScreenshotRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: ScreenshotRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<ScreenshotRuleEntity>)

    @Query("DELETE FROM screenshot_rules WHERE mediaStoreId IN (:ids)")
    suspend fun deleteRulesByIds(ids: List<Long>)
}
