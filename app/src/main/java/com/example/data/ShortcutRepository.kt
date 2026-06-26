package com.example.data

import kotlinx.coroutines.flow.Flow

class ShortcutRepository(private val shortcutDao: ShortcutDao) {
    val allShortcuts: Flow<List<ShortcutEntity>> = shortcutDao.getAllShortcuts()
    val allLogs: Flow<List<LogEntity>> = shortcutDao.getAllLogs()

    suspend fun getShortcutById(id: Long): ShortcutEntity? {
        return shortcutDao.getShortcutById(id)
    }

    suspend fun insertShortcut(shortcut: ShortcutEntity): Long {
        return shortcutDao.insertShortcut(shortcut)
    }

    suspend fun deleteShortcut(id: Long) {
        shortcutDao.deleteShortcut(id)
    }

    suspend fun getActiveShortcutsByTrigger(triggerType: TriggerType): List<ShortcutEntity> {
        return shortcutDao.getActiveShortcutsByTrigger(triggerType)
    }

    suspend fun getShortcutsByTrigger(triggerType: TriggerType): List<ShortcutEntity> {
        return shortcutDao.getShortcutsByTrigger(triggerType)
    }

    suspend fun insertLog(log: LogEntity) {
        shortcutDao.insertLog(log)
    }

    suspend fun clearLogs() {
        shortcutDao.clearLogs()
    }
}
