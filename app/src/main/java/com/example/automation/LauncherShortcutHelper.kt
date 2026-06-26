package com.example.automation

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.data.ShortcutEntity
import com.example.data.TriggerType

object LauncherShortcutHelper {
    fun updateLauncherShortcuts(context: Context, shortcuts: List<ShortcutEntity>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            // Take up to 10 active shortcuts to publish
            val activeShortcuts = shortcuts.filter { it.isActive }.take(10)
            val infoList = activeShortcuts.map { entity ->
                val intent = Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    putExtra("shortcut_id", entity.id)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                
                val description = getTriggerDescription(entity.triggerType, entity.triggerValue)
                
                ShortcutInfoCompat.Builder(context, "shortcut_${entity.id}")
                    .setShortLabel(entity.name)
                    .setLongLabel("${entity.name} ($description)")
                    .setIcon(IconCompat.createWithResource(context, com.example.R.mipmap.ic_launcher))
                    .setIntent(intent)
                    .build()
            }
            
            try {
                ShortcutManagerCompat.setDynamicShortcuts(context, infoList)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun getTriggerDescription(type: TriggerType, value: String): String {
        return when (type) {
            TriggerType.MANUAL -> "Tap"
            TriggerType.BATTERY_LEVEL -> "Battery $value%"
            TriggerType.CHARGER_CONNECTED -> "Charger In"
            TriggerType.CHARGER_DISCONNECTED -> "Charger Out"
            TriggerType.SCREEN_ON -> "Unlocked"
            TriggerType.SCREEN_OFF -> "Locked"
            TriggerType.TIME_OF_DAY -> "At $value"
            TriggerType.WIFI_CONNECTED -> "Wi-Fi Connected"
            TriggerType.WIFI_DISCONNECTED -> "Wi-Fi Disconnected"
            TriggerType.BLUETOOTH_CONNECTED -> "BT Connected"
            TriggerType.BLUETOOTH_DISCONNECTED -> "BT Disconnected"
            TriggerType.HEADPHONES_CONNECTED -> "Headphones In"
            TriggerType.HEADPHONES_DISCONNECTED -> "Headphones Out"
            TriggerType.SYSTEM_BOOT -> "Device Booted"
            TriggerType.DEVICE_SHAKEN -> "Device Shaken"
            TriggerType.AMBIENT_LIGHT -> "Light $value lx"
            TriggerType.PROXIMITY_FACE_DOWN -> "Face-down"
            TriggerType.GEOFENCE_ENTER -> "Enter Geofence"
            TriggerType.GEOFENCE_EXIT -> "Exit Geofence"
        }
    }
}
