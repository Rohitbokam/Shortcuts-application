package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM shortcuts ORDER BY createdAt DESC")
    fun getAllShortcuts(): Flow<List<ShortcutEntity>>

    @Query("SELECT * FROM shortcuts WHERE id = :id LIMIT 1")
    suspend fun getShortcutById(id: Long): ShortcutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: ShortcutEntity): Long

    @Query("DELETE FROM shortcuts WHERE id = :id")
    suspend fun deleteShortcut(id: Long)

    @Query("SELECT * FROM shortcuts WHERE isActive = 1 AND triggerType = :triggerType")
    suspend fun getActiveShortcutsByTrigger(triggerType: TriggerType): List<ShortcutEntity>

    @Query("SELECT * FROM shortcuts WHERE triggerType = :triggerType")
    suspend fun getShortcutsByTrigger(triggerType: TriggerType): List<ShortcutEntity>

    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT 200")
    fun getAllLogs(): Flow<List<LogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: LogEntity)

    @Query("DELETE FROM automation_logs")
    suspend fun clearLogs()
}
