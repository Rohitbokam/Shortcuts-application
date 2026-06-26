package com.example.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ShortcutEntity
import com.example.data.TriggerType

@Composable
fun AutomationTab(
    viewModel: ShortcutViewModel,
    onEditShortcut: (Long) -> Unit,
    onCreateShortcut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shortcuts by viewModel.shortcuts.collectAsState()
    val isServiceRunning by viewModel.isServiceRunning.collectAsState()
    val context = LocalContext.current

    // Only display non-MANUAL triggers
    val automations = remember(shortcuts) {
        shortcuts.filter { it.triggerType != TriggerType.MANUAL }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // 1. Title Bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Automation",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                IconButton(
                    onClick = onCreateShortcut,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New Automation",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Service Monitor Pill (glowing status bar)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isServiceRunning) {
                        Color(0xFF34C759).copy(alpha = 0.08f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    }
                ),
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (isServiceRunning) {
                        Color(0xFF34C759).copy(alpha = 0.3f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isServiceRunning) Color(0xFF34C759) else Color(0xFF8E8E93))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isServiceRunning) "Automations Monitor Active" else "Automations Monitor Paused",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isServiceRunning) "Listening for system events..." else "Turn on to run background shortcuts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = isServiceRunning,
                        onCheckedChange = { isEnabled ->
                            viewModel.toggleService(isEnabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. Automation List or Empty State
            if (automations.isEmpty()) {
                // Beautiful iOS-style empty state
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SettingsSuggest,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Create Personal Automation",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Personal Automations run actions automatically on your device based on conditions such as charger connection, battery levels, or time of day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = onCreateShortcut,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Create Personal Automation", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(automations, key = { it.id }) { shortcut ->
                        AutomationItemCard(
                            shortcut = shortcut,
                            onToggleActive = { isChecked ->
                                viewModel.saveShortcut(shortcut.copy(isActive = isChecked))
                            },
                            onClick = { onEditShortcut(shortcut.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AutomationItemCard(
    shortcut: ShortcutEntity,
    onToggleActive: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val parsedColor = remember(shortcut.colorHex) {
        try { Color(android.graphics.Color.parseColor(shortcut.colorHex)) }
        catch (e: Exception) { Color(0xFF007AFF) }
    }

    val triggerIcon = remember(shortcut.triggerType) {
        getIconForTrigger(shortcut.triggerType)
    }

    val triggerText = remember(shortcut.triggerType, shortcut.triggerValue) {
        getTriggerDescription(shortcut.triggerType, shortcut.triggerValue)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Round Circle Icon for the condition
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(parsedColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = triggerIcon,
                        contentDescription = null,
                        tint = parsedColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = triggerText,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Runs: ${shortcut.name} (${if (shortcut.actions.size == 1) "1 action" else "${shortcut.actions.size} actions"})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = shortcut.isActive,
                onCheckedChange = onToggleActive,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = parsedColor,
                    checkedTrackColor = parsedColor.copy(alpha = 0.5f)
                )
            )
        }
    }
}

private fun getIconForTrigger(type: TriggerType): ImageVector {
    return when (type) {
        TriggerType.BATTERY_LEVEL -> Icons.Default.BatteryChargingFull
        TriggerType.CHARGER_CONNECTED, TriggerType.CHARGER_DISCONNECTED -> Icons.Default.Power
        TriggerType.SCREEN_ON, TriggerType.SCREEN_OFF -> Icons.Default.StayCurrentPortrait
        TriggerType.TIME_OF_DAY -> Icons.Default.Schedule
        TriggerType.WIFI_CONNECTED, TriggerType.WIFI_DISCONNECTED -> Icons.Default.Wifi
        TriggerType.BLUETOOTH_CONNECTED, TriggerType.BLUETOOTH_DISCONNECTED -> Icons.Default.Bluetooth
        TriggerType.HEADPHONES_CONNECTED, TriggerType.HEADPHONES_DISCONNECTED -> Icons.Default.Headset
        TriggerType.DEVICE_SHAKEN -> Icons.Default.Handshake
        TriggerType.AMBIENT_LIGHT -> Icons.Default.LightMode
        TriggerType.PROXIMITY_FACE_DOWN -> Icons.Default.Visibility
        TriggerType.GEOFENCE_ENTER, TriggerType.GEOFENCE_EXIT -> Icons.Default.LocationOn
        TriggerType.SYSTEM_BOOT -> Icons.Default.SettingsPower
        else -> Icons.Default.Widgets
    }
}

private fun getTriggerDescription(type: TriggerType, value: String): String {
    return when (type) {
        TriggerType.BATTERY_LEVEL -> "When Battery drops below $value%"
        TriggerType.CHARGER_CONNECTED -> "When Charger is connected"
        TriggerType.CHARGER_DISCONNECTED -> "When Charger is disconnected"
        TriggerType.SCREEN_ON -> "When Screen turns on"
        TriggerType.SCREEN_OFF -> "When Screen turns off"
        TriggerType.TIME_OF_DAY -> "At $value daily"
        TriggerType.WIFI_CONNECTED -> "When connected to Wi-Fi $value"
        TriggerType.WIFI_DISCONNECTED -> "When disconnected from Wi-Fi $value"
        TriggerType.BLUETOOTH_CONNECTED -> "When connected to Bluetooth $value"
        TriggerType.BLUETOOTH_DISCONNECTED -> "When disconnected from Bluetooth $value"
        TriggerType.HEADPHONES_CONNECTED -> "When Headphones are connected"
        TriggerType.HEADPHONES_DISCONNECTED -> "When Headphones are disconnected"
        TriggerType.DEVICE_SHAKEN -> "When Device is shaken"
        TriggerType.AMBIENT_LIGHT -> "When Ambient light drops below $value lx"
        TriggerType.PROXIMITY_FACE_DOWN -> "When Device is placed face down"
        TriggerType.GEOFENCE_ENTER -> "When I arrive at $value"
        TriggerType.GEOFENCE_EXIT -> "When I leave $value"
        TriggerType.SYSTEM_BOOT -> "When system boots up"
        else -> "On event trigger"
    }
}
