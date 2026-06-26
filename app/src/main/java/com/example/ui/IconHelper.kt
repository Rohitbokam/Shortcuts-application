package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

object IconHelper {
    fun getIconByName(name: String): ImageVector {
        return when (name) {
            "Bolt" -> Icons.Default.Bolt
            "Work" -> Icons.Default.Work
            "Music" -> Icons.Default.MusicNote
            "Chat" -> Icons.Default.Chat
            "Phone" -> Icons.Default.Phone
            "Notification" -> Icons.Default.Notifications
            "Volume" -> Icons.Default.VolumeUp
            "Home" -> Icons.Default.Home
            "Camera" -> Icons.Default.CameraAlt
            "Location" -> Icons.Default.LocationOn
            "Favorite" -> Icons.Default.Favorite
            "Star" -> Icons.Default.Star
            "Lightbulb" -> Icons.Default.Lightbulb
            "Build" -> Icons.Default.Build
            "Mail" -> Icons.Default.Email
            "Map" -> Icons.Default.Map
            "Shield" -> Icons.Default.Shield
            "Wifi" -> Icons.Default.Wifi
            "Bluetooth" -> Icons.Default.Bluetooth
            "Calendar" -> Icons.Default.CalendarToday
            "Alarm" -> Icons.Default.Alarm
            "Lock" -> Icons.Default.Lock
            else -> Icons.Default.Star
        }
    }

    val availableIcons = listOf(
        "Bolt",
        "Work",
        "Music",
        "Chat",
        "Phone",
        "Notification",
        "Volume",
        "Home",
        "Camera",
        "Location",
        "Favorite",
        "Star",
        "Lightbulb",
        "Build",
        "Mail",
        "Map",
        "Shield",
        "Wifi",
        "Bluetooth",
        "Calendar",
        "Alarm",
        "Lock"
    )

    fun getColorForIcon(name: String): String {
        return when (name) {
            "Bolt" -> "#FFB300"         // Amber/Gold
            "Work" -> "#3F51B5"         // Indigo
            "Music" -> "#E91E63"         // Pink
            "Chat" -> "#4CAF50"         // Green
            "Phone" -> "#009688"         // Teal
            "Notification" -> "#9C27B0" // Purple
            "Volume" -> "#2196F3"         // Blue
            "Home" -> "#795548"         // Brown
            "Camera" -> "#8E24AA"       // Deep Purple
            "Location" -> "#D81B60"     // Magenta
            else -> "#673AB7"           // Custom Emoji background -> Royal Purple
        }
    }
}
