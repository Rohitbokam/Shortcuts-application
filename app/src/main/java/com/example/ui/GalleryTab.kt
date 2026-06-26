package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Action
import com.example.data.ActionType
import com.example.data.ShortcutEntity
import com.example.data.TriggerType

data class GalleryTemplate(
    val name: String,
    val description: String,
    val colorHex: String,
    val iconName: String,
    val triggerType: TriggerType,
    val triggerValue: String,
    val actions: List<Action>
)

@Composable
fun GalleryTab(
    viewModel: ShortcutViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shortcuts by viewModel.shortcuts.collectAsState()

    val templates = listOf(
        GalleryTemplate(
            name = "SOS Flashlight Beacon",
            description = "Triggers an automatic flashing emergency Morse-code pattern on your camera's hardware flash.",
            colorHex = "#FF2D55", // Neon Magenta/Red
            iconName = "FlashlightOn",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.TOGGLE_FLASHLIGHT, paramInt = 1),
                Action(ActionType.DELAY, paramInt = 1),
                Action(ActionType.TOGGLE_FLASHLIGHT, paramInt = 0),
                Action(ActionType.DELAY, paramInt = 1),
                Action(ActionType.TOGGLE_FLASHLIGHT, paramInt = 1),
                Action(ActionType.TEXT_TO_SPEECH, paramString = "Alert! SOS Flashlight Beacon triggered."),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "SOS Flashlight Beacon active!")
            )
        ),
        GalleryTemplate(
            name = "Meeting Silence",
            description = "Instantly silences the media volume, speaks a status update, and displays an active meeting notification.",
            colorHex = "#007AFF", // Cobalt Blue
            iconName = "Work",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SET_VOLUME, paramInt = 0),
                Action(ActionType.TEXT_TO_SPEECH, paramString = "Muting device. Meeting mode active."),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Meeting mode is active. Media is completely muted.")
            )
        ),
        GalleryTemplate(
            name = "Sleep Routine Timer",
            description = "Runs automatically at 11:00 PM (23:00) to silence music, speak a bedtime reminder, and mute logs.",
            colorHex = "#5856D6", // Purple-Indigo
            iconName = "Alarm",
            triggerType = TriggerType.TIME_OF_DAY,
            triggerValue = "23:00",
            actions = listOf(
                Action(ActionType.SET_VOLUME, paramInt = 0),
                Action(ActionType.TEXT_TO_SPEECH, paramString = "It is 11 PM. Sleep routine started. Goodnight."),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Bedtime routine active. Sleep tight!")
            )
        ),
        GalleryTemplate(
            name = "Charger Plugged Alert",
            description = "Speaks a custom notification aloud whenever you plug your phone in to charge.",
            colorHex = "#34C759", // Green
            iconName = "PowerSettings",
            triggerType = TriggerType.CHARGER_CONNECTED,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Power connected! Battery is charging."),
                Action(ActionType.TEXT_TO_SPEECH, paramString = "Power connected. Initiating charge.")
            )
        ),
        GalleryTemplate(
            name = "Charger Unplugged Alarm",
            description = "Gives a vocal warning and notification immediately upon unplugging your phone.",
            colorHex = "#FF9500", // Orange
            iconName = "BatteryAlert",
            triggerType = TriggerType.CHARGER_DISCONNECTED,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Power disconnected! Battery discharging."),
                Action(ActionType.TEXT_TO_SPEECH, paramString = "Warning. Charger disconnected.")
            )
        ),
        GalleryTemplate(
            name = "Lock Volume Reset",
            description = "Resets your music and media volume to 50% automatically whenever the screen is locked.",
            colorHex = "#AF52DE", // Lavender Purple
            iconName = "PowerSettings",
            triggerType = TriggerType.SCREEN_OFF,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SET_VOLUME, paramInt = 50),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Screen turned off. Volume reset to 50%.")
            )
        ),
        GalleryTemplate(
            name = "Quick Vibe Check",
            description = "A rapid-feedback dual vibration pulse to test your device's haptic motor.",
            colorHex = "#AF52DE", // Vibrant Lavender
            iconName = "Vibration",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.VIBRATE, paramInt = 200),
                Action(ActionType.DELAY, paramInt = 1),
                Action(ActionType.VIBRATE, paramInt = 400),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Haptic vibe check completed.")
            )
        ),
        GalleryTemplate(
            name = "Morning Motivation Copier",
            description = "Quickly copies an uplifting quote to your device clipboard and sounds a bedtime/morning alert.",
            colorHex = "#FF9500", // Gold/Orange
            iconName = "ContentCopy",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.COPY_TO_CLIPBOARD, paramString = "Make today amazing! You got this!"),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Copied morning quote to clipboard!"),
                Action(ActionType.TEXT_TO_SPEECH, paramString = "Copied quote.")
            )
        ),
        GalleryTemplate(
            name = "Help Desk Speed Dial",
            description = "Instantly dials the custom customer support help desk and copies the support PIN to your clipboard.",
            colorHex = "#FF2D55", // Neon Pink/Red
            iconName = "Call",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.COPY_TO_CLIPBOARD, paramString = "PIN-99827"),
                Action(ActionType.MAKE_PHONE_CALL, paramString = "1234567"),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Dialing support and copied support PIN to clipboard!")
            )
        ),
        GalleryTemplate(
            name = "Morning Smart Summary",
            description = "Speaks a personalized Daily Summary (date, weekday, battery, active count) at 8:00 AM.",
            colorHex = "#FFCC00", // Gold/Yellow
            iconName = "WavingHand",
            triggerType = TriggerType.TIME_OF_DAY,
            triggerValue = "08:00",
            actions = listOf(
                Action(ActionType.SPEAK_SMART_GREETING)
            )
        ),
        GalleryTemplate(
            name = "Face-Down Auto-Mute",
            description = "Instantly silences your media volume when you place your device face-down.",
            colorHex = "#5856D6", // Royal Purple
            iconName = "VolumeOff",
            triggerType = TriggerType.PROXIMITY_FACE_DOWN,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SET_VOLUME, paramInt = 0),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Face-down detected: Media muted.")
            )
        ),
        GalleryTemplate(
            name = "Discreet Shake Memo",
            description = "Silently records a 10s background audio memo and takes a quick camera capture on a double shake gesture.",
            colorHex = "#FF2D55", // Hot Red
            iconName = "Mic",
            triggerType = TriggerType.DEVICE_SHAKEN,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.CAMERA_CAPTURE),
                Action(ActionType.DISCREET_AUDIO_MEMO)
            )
        ),
        GalleryTemplate(
            name = "Dark Room Companion",
            description = "Automatically toggles Dark Mode and enables the flashlight when ambient light drops below 10 lux.",
            colorHex = "#007AFF", // Cobalt Blue
            iconName = "DarkMode",
            triggerType = TriggerType.AMBIENT_LIGHT,
            triggerValue = "< 10",
            actions = listOf(
                Action(ActionType.TOGGLE_DARK_MODE, paramInt = 1),
                Action(ActionType.TOGGLE_FLASHLIGHT, paramInt = 1)
            )
        ),
        GalleryTemplate(
            name = "Quick Clipboard Speaker",
            description = "Automatically reads any text currently copied in your clipboard aloud whenever you double shake your device.",
            colorHex = "#9C27B0", // Purple
            iconName = "Chat",
            triggerType = TriggerType.DEVICE_SHAKEN,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SPEAK_CLIPBOARD)
            )
        ),
        GalleryTemplate(
            name = "Theater Quiet Mode",
            description = "Sets screen brightness to 10%, changes sound profile to Vibrate, and notifies you when manual trigger occurs.",
            colorHex = "#00897B", // Teal
            iconName = "Music",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SET_BRIGHTNESS, paramInt = 10),
                Action(ActionType.SET_RINGER_MODE, paramInt = 1),
                Action(ActionType.SHOW_NOTIFICATION, paramString = "Theater Mode Active. Volume and brightness reduced.")
            )
        ),
        GalleryTemplate(
            name = "Commute Companion",
            description = "Provides a morning daily greeting summary, adjusts sound profile to Sound, and opens Google Maps link.",
            colorHex = "#3F51B5", // Indigo
            iconName = "Launch",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.SPEAK_SMART_GREETING),
                Action(ActionType.SET_RINGER_MODE, paramInt = 2),
                Action(ActionType.OPEN_URL, paramString = "maps.google.com")
            )
        ),
        GalleryTemplate(
            name = "Evidence Locker Trigger",
            description = "Quietly records a 10s audio memo, takes a quick background photo capture, and vibrates to acknowledge.",
            colorHex = "#1565C0", // Dark Blue
            iconName = "Shield",
            triggerType = TriggerType.MANUAL,
            triggerValue = "",
            actions = listOf(
                Action(ActionType.CAMERA_CAPTURE),
                Action(ActionType.DISCREET_AUDIO_MEMO),
                Action(ActionType.VIBRATE, paramInt = 300)
            )
        )
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Large Apple-style Header
        Text(
            text = "Gallery",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Explore curated template shortcuts to supercharge your daily routine.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )

        Spacer(modifier = Modifier.height(20.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(templates) { template ->
                val parsedColor = remember(template.colorHex) {
                    try {
                        Color(android.graphics.Color.parseColor(template.colorHex))
                    } catch (e: Exception) {
                        Color(0xFF2196F3)
                    }
                }

                // Check if already imported (memoized to avoid O(N) lookup on every frame)
                val isAlreadyImported = remember(shortcuts, template.name) {
                    shortcuts.any { it.name == template.name }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = 1.dp, 
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Icon Circle
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(parsedColor.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = IconHelper.getIconByName(template.iconName),
                                contentDescription = template.iconName,
                                tint = parsedColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = template.description,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            // Badge indicators
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(parsedColor.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = getTriggerLabel(template.triggerType, template.triggerValue),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = parsedColor
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${template.actions.size} Actions",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Add Button
                        IconButton(
                            onClick = {
                                if (!isAlreadyImported) {
                                    viewModel.saveShortcut(
                                        ShortcutEntity(
                                            name = template.name,
                                            colorHex = template.colorHex,
                                            iconName = template.iconName,
                                            triggerType = template.triggerType,
                                            triggerValue = template.triggerValue,
                                            actions = template.actions,
                                            isActive = true
                                        )
                                    )
                                    Toast.makeText(
                                        context,
                                        "Added \"${template.name}\" to My Shortcuts",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "\"${template.name}\" is already in your library",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (isAlreadyImported) MaterialTheme.colorScheme.surfaceVariant else parsedColor,
                                contentColor = if (isAlreadyImported) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isAlreadyImported) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = if (isAlreadyImported) "Imported" else "Add Template",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

fun getTriggerLabel(type: TriggerType, value: String): String {
    return when (type) {
        TriggerType.MANUAL -> "Tap"
        TriggerType.BATTERY_LEVEL -> "Battery $value%"
        TriggerType.CHARGER_CONNECTED -> "Charger connected"
        TriggerType.CHARGER_DISCONNECTED -> "Charger disconnected"
        TriggerType.SCREEN_ON -> "Unlocked"
        TriggerType.SCREEN_OFF -> "Locked"
        TriggerType.TIME_OF_DAY -> "Daily at $value"
        TriggerType.WIFI_CONNECTED -> "Wi-Fi Connected"
        TriggerType.WIFI_DISCONNECTED -> "Wi-Fi Disconnected"
        TriggerType.BLUETOOTH_CONNECTED -> "Bluetooth Connected"
        TriggerType.BLUETOOTH_DISCONNECTED -> "Bluetooth Disconnected"
        TriggerType.HEADPHONES_CONNECTED -> "Headphones Plugged"
        TriggerType.HEADPHONES_DISCONNECTED -> "Headphones Unplugged"
        TriggerType.SYSTEM_BOOT -> "System Startup"
        TriggerType.DEVICE_SHAKEN -> "Device Shaken"
        TriggerType.AMBIENT_LIGHT -> "Light level $value lux"
        TriggerType.PROXIMITY_FACE_DOWN -> "Placed face-down"
        TriggerType.GEOFENCE_ENTER -> "Entering Geofence"
        TriggerType.GEOFENCE_EXIT -> "Leaving Geofence"
    }
}
