package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TriggerType {
    MANUAL,
    BATTERY_LEVEL, // battery percentage drops below value
    CHARGER_CONNECTED,
    CHARGER_DISCONNECTED,
    SCREEN_ON,
    SCREEN_OFF,
    TIME_OF_DAY, // value as HH:mm
    WIFI_CONNECTED,
    WIFI_DISCONNECTED,
    BLUETOOTH_CONNECTED,
    BLUETOOTH_DISCONNECTED,
    HEADPHONES_CONNECTED,
    HEADPHONES_DISCONNECTED,
    SYSTEM_BOOT,
    DEVICE_SHAKEN,
    AMBIENT_LIGHT,
    PROXIMITY_FACE_DOWN,
    GEOFENCE_ENTER,
    GEOFENCE_EXIT
}

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#3F51B5", // default color
    val iconName: String = "Bolt",   // default icon label
    val isActive: Boolean = true,
    val triggerType: TriggerType = TriggerType.MANUAL,
    val triggerValue: String = "",
    val actions: List<Action> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val scheduleType: String = "ALWAYS", // "ALWAYS", "TEMPORARY_ON", "TEMPORARY_OFF", "DAYS"
    val scheduleUntilTime: Long = 0L,
    val scheduleDays: String = "", // comma-separated day indices, e.g. "1,2,3" for Sun,Mon,Tue
    val category: String = "General"
) {
    fun isCurrentlyScheduledToRun(nowMs: Long = System.currentTimeMillis()): Boolean {
        return when (scheduleType) {
            "ALWAYS" -> isActive
            "TEMPORARY_ON" -> {
                isActive && nowMs < scheduleUntilTime
            }
            "TEMPORARY_OFF" -> {
                // If it is inside the TEMPORARY_OFF window, it shouldn't run.
                // After the window expires, it can run if isActive is set, or if we treat it as auto-re-enabled.
                // Let's treat it as: while nowMs < scheduleUntilTime, it is OFF (returns false).
                // Once nowMs >= scheduleUntilTime, it is ON again (returns true).
                nowMs >= scheduleUntilTime
            }
            "DAYS" -> {
                if (!isActive) return false
                val calendar = java.util.Calendar.getInstance()
                calendar.timeInMillis = nowMs
                val currentDay = calendar.get(java.util.Calendar.DAY_OF_WEEK)
                val daysList = scheduleDays.split(",").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
                currentDay in daysList
            }
            else -> isActive
        }
    }
}
