package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.data.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ShortcutBuilderScreen(
    shortcutId: Long,
    viewModel: ShortcutViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shortcuts by viewModel.shortcuts.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()

    // Shortcut State
    var name by remember { mutableStateOf("") }
    var selectedIconName by remember { mutableStateOf("Bolt") }
    var selectedColorHex by remember { mutableStateOf(IconHelper.getColorForIcon("Bolt")) }
    var triggerType by remember { mutableStateOf(TriggerType.MANUAL) }
    var triggerValue by remember { mutableStateOf("") }
    var actionsList = remember { mutableStateListOf<Action>() }

    // Dropdowns and dialogs state
    var showTriggerDropdown by remember { mutableStateOf(false) }
    var showAppPickerDialogIndex by remember { mutableStateOf<Int?>(null) }
    var showIconPickerDialog by remember { mutableStateOf(false) }
    var showAddStepScreen by remember { mutableStateOf(false) }
    var activeReorderIndex by remember { mutableStateOf<Int?>(null) }
    var isRenaming by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf("") }

    // Standard Preset Colors
    val colorsPreset = listOf(
        "#2196F3", // Blue
        "#F44336", // Red
        "#9C27B0", // Purple
        "#4CAF50", // Green
        "#FF9800", // Orange
        "#009688", // Teal
        "#607D8B"  // Grey-Blue
    )

    // Load existing shortcut if updating
    LaunchedEffect(shortcutId, shortcuts) {
        if (shortcutId != -1L) {
            val existing = shortcuts.find { it.id == shortcutId }
            if (existing != null) {
                name = existing.name
                selectedColorHex = existing.colorHex
                selectedIconName = existing.iconName
                triggerType = existing.triggerType
                triggerValue = existing.triggerValue
                actionsList.clear()
                actionsList.addAll(existing.actions)
            }
        }
    }

    val parsedColor = try {
        Color(android.graphics.Color.parseColor(selectedColorHex))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    if (showAddStepScreen) {
        AddStepScreen(
            parsedColor = parsedColor,
            onBack = { showAddStepScreen = false },
            onSelectActionType = { type ->
                actionsList.add(
                    Action(
                        type = type,
                        paramString = when (type) {
                            ActionType.OPEN_URL -> "google.com"
                            ActionType.SHOW_NOTIFICATION -> "Action executed successfully!"
                            ActionType.SHOW_TOAST -> "Executing step..."
                            ActionType.TEXT_TO_SPEECH -> "Action Triggered"
                            else -> ""
                        },
                        paramInt = when (type) {
                            ActionType.SET_VOLUME -> 50
                            ActionType.DELAY -> 2
                            ActionType.SET_BRIGHTNESS -> 80
                            ActionType.VIBRATE -> 200
                            else -> 0
                        }
                    )
                )
                showAddStepScreen = false
            }
        )
    } else {
        Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    if (isRenaming) {
                        OutlinedTextField(
                            value = renameValue,
                            onValueChange = { renameValue = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                onDone = {
                                    if (renameValue.trim().isNotEmpty()) {
                                        name = renameValue.trim()
                                    }
                                    isRenaming = false
                                }
                            ),
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { renameValue = "" },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (renameValue.trim().isNotEmpty()) {
                                                name = renameValue.trim()
                                            }
                                            isRenaming = false
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Confirm",
                                            tint = parsedColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        )
                    } else {
                        var showTitleDropdown by remember { mutableStateOf(false) }
                        val isCustomIcon = remember(selectedIconName) { !IconHelper.availableIcons.contains(selectedIconName) }
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { showTitleDropdown = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(parsedColor),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCustomIcon) {
                                    Text(
                                        text = selectedIconName,
                                        fontSize = 13.sp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = IconHelper.getIconByName(selectedIconName),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (name.trim().isEmpty()) "New Shortcut" else name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Menu",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )

                            DropdownMenu(
                                expanded = showTitleDropdown,
                                onDismissRequest = { showTitleDropdown = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showTitleDropdown = false
                                        renameValue = name
                                        isRenaming = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Choose Icon") },
                                    leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showTitleDropdown = false
                                        showIconPickerDialog = true
                                    }
                                )
                                if (shortcutId != -1L) {
                                    DropdownMenuItem(
                                        text = { Text("Pin to Home Screen") },
                                        leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showTitleDropdown = false
                                            val currentShortcut = ShortcutEntity(
                                                id = shortcutId,
                                                name = name.trim(),
                                                colorHex = selectedColorHex,
                                                iconName = selectedIconName,
                                                triggerType = triggerType,
                                                triggerValue = triggerValue,
                                                actions = actionsList.toList(),
                                                isActive = true
                                            )
                                            pinShortcutWidget(context, currentShortcut)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete Shortcut", color = Color.Red) },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showTitleDropdown = false
                                            viewModel.deleteShortcut(shortcutId)
                                            Toast.makeText(context, "Shortcut deleted", Toast.LENGTH_SHORT).show()
                                            onNavigateBack()
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onNavigateBack() }
                            .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "Shortcuts",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (name.trim().isEmpty()) {
                                Toast.makeText(context, "Please enter a shortcut name", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            if (actionsList.isEmpty()) {
                                Toast.makeText(context, "Please add at least one action", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            if (triggerType == TriggerType.BATTERY_LEVEL && triggerValue.toIntOrNull() == null) {
                                Toast.makeText(context, "Battery percentage must be a valid number", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            if (triggerType == TriggerType.TIME_OF_DAY && !triggerValue.matches(Regex("\\d{2}:\\d{2}"))) {
                                Toast.makeText(context, "Time must match HH:mm format (e.g. 08:30)", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            if (triggerType == TriggerType.AMBIENT_LIGHT && triggerValue.trim().isEmpty()) {
                                Toast.makeText(context, "Ambient light threshold cannot be empty (e.g. < 10 or > 100)", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }
                            if ((triggerType == TriggerType.GEOFENCE_ENTER || triggerType == TriggerType.GEOFENCE_EXIT) && triggerValue.split(",").size < 3) {
                                Toast.makeText(context, "Geofence coordinates must be entered as 'latitude,longitude,radius'", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }

                            val newOrUpdated = ShortcutEntity(
                                id = if (shortcutId == -1L) 0 else shortcutId,
                                name = name.trim(),
                                colorHex = selectedColorHex,
                                iconName = selectedIconName,
                                triggerType = triggerType,
                                triggerValue = triggerValue,
                                actions = actionsList.toList(),
                                isActive = true
                            )
                            viewModel.saveShortcut(newOrUpdated)
                            Toast.makeText(context, "Shortcut saved successfully!", Toast.LENGTH_SHORT).show()
                            onNavigateBack()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Done",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Start directly with the Trigger and Actions
            Spacer(modifier = Modifier.height(8.dp))

            // Section 2: Trigger Settings
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Event Trigger",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = parsedColor
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Trigger Dropdown
                    ExposedDropdownMenuBox(
                        expanded = showTriggerDropdown,
                        onExpandedChange = { showTriggerDropdown = it }
                    ) {
                        OutlinedTextField(
                            value = getTriggerName(triggerType),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("When this event occurs...") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showTriggerDropdown) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            shape = RoundedCornerShape(24.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = showTriggerDropdown,
                            onDismissRequest = { showTriggerDropdown = false }
                        ) {
                            TriggerType.values().forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(getTriggerName(type)) },
                                    onClick = {
                                        triggerType = type
                                        showTriggerDropdown = false
                                        // Reset value on type change
                                        triggerValue = when (type) {
                                            TriggerType.BATTERY_LEVEL -> "20"
                                            TriggerType.TIME_OF_DAY -> "08:00"
                                            TriggerType.AMBIENT_LIGHT -> "< 10"
                                            TriggerType.GEOFENCE_ENTER -> "37.422,-122.084,100"
                                            TriggerType.GEOFENCE_EXIT -> "37.422,-122.084,100"
                                            else -> ""
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Condition inputs based on type
                    if (triggerType == TriggerType.BATTERY_LEVEL) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = triggerValue,
                            onValueChange = { triggerValue = it },
                            label = { Text("Battery Percentage Threshold (0-100)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp)
                        )
                    } else if (triggerType == TriggerType.TIME_OF_DAY) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = triggerValue,
                            onValueChange = { triggerValue = it },
                            label = { Text("Scheduled Time (HH:mm)") },
                            placeholder = { Text("e.g. 14:30") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp)
                        )
                    } else if (triggerType == TriggerType.AMBIENT_LIGHT) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = triggerValue,
                            onValueChange = { triggerValue = it },
                            label = { Text("Ambient Light Threshold (Lux)") },
                            placeholder = { Text("e.g. < 10 (dark) or > 300 (bright)") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp)
                        )
                    } else if (triggerType == TriggerType.GEOFENCE_ENTER || triggerType == TriggerType.GEOFENCE_EXIT) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Geofence Coordinates (latitude,longitude,radius in meters)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        val coords = triggerValue.split(",")
                        var latStr by remember(triggerValue) { mutableStateOf(coords.getOrNull(0) ?: "37.4220") }
                        var lngStr by remember(triggerValue) { mutableStateOf(coords.getOrNull(1) ?: "-122.0841") }
                        var radStr by remember(triggerValue) { mutableStateOf(coords.getOrNull(2) ?: "100") }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = latStr,
                                onValueChange = {
                                    latStr = it
                                    triggerValue = "$latStr,$lngStr,$radStr"
                                },
                                label = { Text("Latitude") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            OutlinedTextField(
                                value = lngStr,
                                onValueChange = {
                                    lngStr = it
                                    triggerValue = "$latStr,$lngStr,$radStr"
                                },
                                label = { Text("Longitude") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            OutlinedTextField(
                                value = radStr,
                                onValueChange = {
                                    radStr = it
                                    triggerValue = "$latStr,$lngStr,$radStr"
                                },
                                label = { Text("Radius (m)") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    latStr = "37.4220"
                                    lngStr = "-122.0841"
                                    radStr = "100"
                                    triggerValue = "37.4220,-122.0841,100"
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Googleplex", fontSize = 11.sp)
                            }
                            Button(
                                onClick = {
                                    latStr = "37.7749"
                                    lngStr = "-122.4194"
                                    radStr = "150"
                                    triggerValue = "37.7749,-122.4194,150"
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("San Francisco", fontSize = 11.sp)
                            }
                            Button(
                                onClick = {
                                    latStr = "40.7128"
                                    lngStr = "-74.0060"
                                    radStr = "200"
                                    triggerValue = "40.7128,-74.0060,200"
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("New York City", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Section 3: Actions List
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Actions Sequence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = parsedColor
                        )
                        
                        // Add Action Button (Opens Full Screen Categories selector)
                        FilledTonalButton(
                            onClick = { showAddStepScreen = true },
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Step", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (actionsList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No actions defined. Tap \"Add Step\" to add some!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        actionsList.forEachIndexed { index, action ->
                            if (index > 0) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(14.dp)
                                            .background(parsedColor.copy(alpha = 0.4f))
                                    )
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = parsedColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(10.dp)
                                            .background(parsedColor.copy(alpha = 0.4f))
                                    )
                                }
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            // Reorder Handle on the Left (Clickable or Long Clickable to show swap menu)
                                            Box {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .combinedClickable(
                                                            onClick = { activeReorderIndex = index },
                                                            onLongClick = { activeReorderIndex = index }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Reorder,
                                                        contentDescription = "Reorder Step",
                                                        tint = parsedColor.copy(alpha = 0.6f),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                DropdownMenu(
                                                    expanded = activeReorderIndex == index,
                                                    onDismissRequest = { activeReorderIndex = null }
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("Move Up ⬆️") },
                                                        enabled = index > 0,
                                                        onClick = {
                                                            activeReorderIndex = null
                                                            val item = actionsList.removeAt(index)
                                                            actionsList.add(index - 1, item)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Move Down ⬇️") },
                                                        enabled = index < actionsList.size - 1,
                                                        onClick = {
                                                            activeReorderIndex = null
                                                            val item = actionsList.removeAt(index)
                                                            actionsList.add(index + 1, item)
                                                        }
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))

                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(parsedColor.copy(alpha = 0.15f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${index + 1}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = parsedColor
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = getActionIcon(action.type),
                                                contentDescription = null,
                                                tint = parsedColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = getActionName(action.type),
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }

                                        IconButton(
                                            onClick = { actionsList.removeAt(index) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Action Parameters Configuration
                                    ActionParamsConfig(action, index, actionsList, parsedColor, installedApps, onShowAppPicker = { showAppPickerDialogIndex = it }); if (false) when (action.type as Any) {
                                        ActionType.SHOW_NOTIFICATION -> {
                                            OutlinedTextField(
                                                value = action.paramString,
                                                onValueChange = { text ->
                                                    actionsList[index] = action.copy(paramString = text)
                                                },
                                                label = { Text("Notification Text") },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        }
                                        ActionType.TEXT_TO_SPEECH -> {
                                            OutlinedTextField(
                                                value = action.paramString,
                                                onValueChange = { text ->
                                                    actionsList[index] = action.copy(paramString = text)
                                                },
                                                label = { Text("Speech Text (Read aloud)") },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        }
                                        ActionType.SET_VOLUME -> {
                                            Column {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("Media Volume Level", style = MaterialTheme.typography.bodySmall)
                                                    Text("${action.paramInt}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                }
                                                Slider(
                                                    value = action.paramInt.toFloat(),
                                                    onValueChange = { v ->
                                                        actionsList[index] = action.copy(paramInt = v.toInt())
                                                    },
                                                    valueRange = 0f..100f,
                                                    colors = SliderDefaults.colors(
                                                        thumbColor = parsedColor,
                                                        activeTrackColor = parsedColor
                                                    )
                                                )
                                            }
                                        }
                                        ActionType.TOGGLE_FLASHLIGHT -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Flashlight State", style = MaterialTheme.typography.bodyMedium)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = if (action.paramInt == 1) "ON" else "OFF",
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (action.paramInt == 1) parsedColor else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Switch(
                                                        checked = action.paramInt == 1,
                                                        onCheckedChange = { isEnabled ->
                                                            actionsList[index] = action.copy(paramInt = if (isEnabled) 1 else 0)
                                                        },
                                                        colors = SwitchDefaults.colors(checkedThumbColor = parsedColor)
                                                    )
                                                }
                                            }
                                        }
                                        ActionType.LAUNCH_APP -> {
                                            val currentAppName = installedApps.find { it.packageName == action.paramString }?.name ?: action.paramString
                                            OutlinedTextField(
                                                value = if (currentAppName.isEmpty()) "Tap to select an app" else currentAppName,
                                                onValueChange = {},
                                                readOnly = true,
                                                label = { Text("App to Launch") },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowDropDown,
                                                        contentDescription = null,
                                                        modifier = Modifier.clickable { showAppPickerDialogIndex = index }
                                                    )
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { showAppPickerDialogIndex = index },
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        }
                                        ActionType.OPEN_URL -> {
                                            OutlinedTextField(
                                                value = action.paramString,
                                                onValueChange = { text ->
                                                    actionsList[index] = action.copy(paramString = text)
                                                },
                                                label = { Text("URL Link to Open") },
                                                placeholder = { Text("e.g. google.com") },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        }
                                        ActionType.DELAY -> {
                                            OutlinedTextField(
                                                value = if (action.paramInt <= 0) "" else action.paramInt.toString(),
                                                onValueChange = { text ->
                                                    val sec = text.toIntOrNull() ?: 0
                                                    actionsList[index] = action.copy(paramInt = sec)
                                                },
                                                label = { Text("Wait Delay (Seconds)") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Delete Shortcut Button at the bottom of the page (if editing)
            if (shortcutId != -1L) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        viewModel.deleteShortcut(shortcutId)
                        Toast.makeText(context, "Shortcut deleted successfully!", Toast.LENGTH_SHORT).show()
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Shortcut", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Icon Picker Dialog
    if (showIconPickerDialog) {
        Dialog(onDismissRequest = { showIconPickerDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                var selectedTabState by remember { mutableStateOf(0) } // 0: Symbols, 1: Emojis
                var localSelectedColorHex by remember { mutableStateOf(selectedColorHex) }
                var localSelectedIconName by remember { mutableStateOf(selectedIconName) }
                
                val localParsedColor = remember(localSelectedColorHex) {
                    try { Color(android.graphics.Color.parseColor(localSelectedColorHex)) }
                    catch (e: Exception) { Color(0xFF007AFF) }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp)
                ) {
                    // Header Title
                    Text(
                        text = "Customize Icon",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // 1. Interactive Preview Box (Matches iOS layout perfectly)
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(localParsedColor)
                            .align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center
                    ) {
                        val isCustomEmoji = remember(localSelectedIconName) {
                            localSelectedIconName.isNotEmpty() && !IconHelper.availableIcons.contains(localSelectedIconName)
                        }
                        if (isCustomEmoji) {
                            Text(
                                text = localSelectedIconName,
                                fontSize = 36.sp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = IconHelper.getIconByName(localSelectedIconName),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    // 2. Beautiful Circle Preset Colors Picker
                    val iosColorsList = listOf(
                        "#007AFF", // iOS Blue
                        "#34C759", // iOS Green
                        "#FF9500", // iOS Orange
                        "#FF3B30", // iOS Red
                        "#AF52DE", // iOS Purple
                        "#FF2D55", // iOS Pink
                        "#5AC8FA", // iOS Teal
                        "#FFCC00", // iOS Yellow
                        "#5856D6", // iOS Dark Blue
                        "#A25620", // iOS Brown
                        "#8E8E93", // iOS Grey
                        "#3A3A3C"  // iOS Dark Charcoal
                    )
                    
                    Text(
                        text = "Color Theme",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(6),
                        modifier = Modifier.fillMaxWidth().height(80.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(iosColorsList.size) { index ->
                            val colorHex = iosColorsList[index]
                            val isColorSelected = localSelectedColorHex.equals(colorHex, ignoreCase = true)
                            val displayColor = Color(android.graphics.Color.parseColor(colorHex))
                            
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(displayColor)
                                    .border(
                                        width = if (isColorSelected) 3.dp else 0.dp,
                                        color = if (isColorSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { localSelectedColorHex = colorHex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isColorSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = if (colorHex == "#FFCC00") Color.Black else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(14.dp))

                    // 3. Category Selector (Symbols vs. Emojis Segmented Control)
                    TabRow(
                        selectedTabIndex = selectedTabState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        indicator = { TabRowDefaults.SecondaryIndicator(color = localParsedColor) }
                    ) {
                        Tab(
                            selected = selectedTabState == 0,
                            onClick = { selectedTabState = 0 },
                            text = { Text("Symbols", fontSize = 14.sp, fontWeight = FontWeight.Medium) }
                        )
                        Tab(
                            selected = selectedTabState == 1,
                            onClick = { selectedTabState = 1 },
                            text = { Text("Emojis", fontSize = 14.sp, fontWeight = FontWeight.Medium) }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // 4. Content Area based on Tab Selector
                    Box(modifier = Modifier.weight(1f)) {
                        if (selectedTabState == 0) {
                            // Symbols selection grid
                            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(IconHelper.availableIcons.size) { idx ->
                                    val iconName = IconHelper.availableIcons[idx]
                                    val isIconSelected = localSelectedIconName == iconName
                                    
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isIconSelected) localParsedColor.copy(alpha = 0.15f)
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                            )
                                            .border(
                                                width = if (isIconSelected) 2.dp else 1.dp,
                                                color = if (isIconSelected) localParsedColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { localSelectedIconName = iconName }
                                            .padding(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = IconHelper.getIconByName(iconName),
                                            contentDescription = iconName,
                                            tint = if (isIconSelected) localParsedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = iconName,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        } else {
                            // Emoji picker layout
                            val popularEmojis = listOf(
                                "🚀", "💡", "🎮", "🎵", "✈️", "🏋️", "🍕", "🐶",
                                "🏠", "🔥", "💻", "💼", "🧘", "🚲", "🎨", "⏰",
                                "📷", "🔋", "🍿", "🎧", "🚗", "🌈", "❤️", "🔔"
                            )
                            
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = "Popular Emojis",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                
                                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(6),
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(popularEmojis.size) { idx ->
                                        val emoji = popularEmojis[idx]
                                        val isEmojiSelected = localSelectedIconName == emoji
                                        
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isEmojiSelected) localParsedColor.copy(alpha = 0.15f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                                )
                                                .border(
                                                    width = if (isEmojiSelected) 2.dp else 0.dp,
                                                    color = localParsedColor,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .clickable { localSelectedIconName = emoji },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = emoji, fontSize = 20.sp)
                                        }
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(10.dp))
                                
                                var customEmojiText by remember { mutableStateOf("") }
                                OutlinedTextField(
                                    value = customEmojiText,
                                    onValueChange = { text ->
                                        if (text.length <= 4) {
                                            customEmojiText = text
                                            if (text.trim().isNotEmpty()) {
                                                localSelectedIconName = text.trim()
                                            }
                                        }
                                    },
                                    label = { Text("Or Type Custom Emoji/Letters") },
                                    placeholder = { Text("🛠️, ✨, iOS, etc.") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = localParsedColor,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(56.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 5. Actions row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showIconPickerDialog = false }
                        ) {
                            Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                selectedIconName = localSelectedIconName
                                selectedColorHex = localSelectedColorHex
                                showIconPickerDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = localParsedColor),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Apply", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // App Picker Dialog
    showAppPickerDialogIndex?.let { actionIndex ->
        var searchQuery by remember { mutableStateOf("") }
        val filteredApps = installedApps.filter { 
            it.name.contains(searchQuery, ignoreCase = true) || 
            it.packageName.contains(searchQuery, ignoreCase = true)
        }

        Dialog(onDismissRequest = { showAppPickerDialogIndex = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.7f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Select Android App",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search installed apps...") },
                        leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        if (filteredApps.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No apps found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(filteredApps) { app ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val action = actionsList[actionIndex]
                                                actionsList[actionIndex] = action.copy(paramString = app.packageName)
                                                showAppPickerDialogIndex = null
                                            }
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(parsedColor.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Android,
                                                contentDescription = null,
                                                tint = parsedColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = app.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = app.packageName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { showAppPickerDialogIndex = null },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
    }
}

fun getTriggerName(type: TriggerType): String {
    return when (type) {
        TriggerType.MANUAL -> "Trigger Manually (Tap in App)"
        TriggerType.BATTERY_LEVEL -> "Battery level drops below threshold"
        TriggerType.CHARGER_CONNECTED -> "Charger is plugged in"
        TriggerType.CHARGER_DISCONNECTED -> "Charger is unplugged"
        TriggerType.SCREEN_ON -> "Screen is turned On / Unlocked"
        TriggerType.SCREEN_OFF -> "Screen is turned Off / Locked"
        TriggerType.TIME_OF_DAY -> "At a specific scheduled time of day"
        TriggerType.WIFI_CONNECTED -> "Wi-Fi Network Connected"
        TriggerType.WIFI_DISCONNECTED -> "Wi-Fi Network Disconnected"
        TriggerType.BLUETOOTH_CONNECTED -> "Bluetooth Device Connected"
        TriggerType.BLUETOOTH_DISCONNECTED -> "Bluetooth Device Disconnected"
        TriggerType.HEADPHONES_CONNECTED -> "Headphones Plugged In"
        TriggerType.HEADPHONES_DISCONNECTED -> "Headphones Unplugged"
        TriggerType.SYSTEM_BOOT -> "Device Boot completed"
        TriggerType.DEVICE_SHAKEN -> "Device Shaken (Gesture)"
        TriggerType.AMBIENT_LIGHT -> "Ambient Light drops/increases (Lux)"
        TriggerType.PROXIMITY_FACE_DOWN -> "Device Placed Face-Down"
        TriggerType.GEOFENCE_ENTER -> "Entering a GPS Geofence Area"
        TriggerType.GEOFENCE_EXIT -> "Leaving a GPS Geofence Area"
    }
}

fun getActionName(type: ActionType): String {
    return when (type) {
        ActionType.SHOW_NOTIFICATION -> "Show Notification Alert"
        ActionType.TEXT_TO_SPEECH -> "Speak Text Aloud (TTS)"
        ActionType.SET_VOLUME -> "Adjust Media Volume"
        ActionType.TOGGLE_FLASHLIGHT -> "Toggle Camera Flashlight"
        ActionType.LAUNCH_APP -> "Launch Installed Application"
        ActionType.OPEN_URL -> "Open Link / Website URL"
        ActionType.DELAY -> "Wait Delay / Timer"
        ActionType.VIBRATE -> "Vibrate Device"
        ActionType.COPY_TO_CLIPBOARD -> "Copy to Clipboard"
        ActionType.MAKE_PHONE_CALL -> "Make Phone Call"
        ActionType.SEND_SMS_MESSAGE -> "Send SMS Message"
        ActionType.OPEN_WIFI_SETTINGS -> "Open Wi-Fi Settings"
        ActionType.OPEN_BLUETOOTH_SETTINGS -> "Open Bluetooth Settings"
        ActionType.LAUNCH_CAMERA -> "Open Camera"
        ActionType.TOGGLE_DARK_MODE -> "Toggle Dark Mode"
        ActionType.SET_RINGER_MODE -> "Set Sound/Ringer Mode"
        ActionType.PLAY_RINGTONE -> "Play Ringtone / Sound"
        ActionType.TOGGLE_AIRPLANE_MODE -> "Toggle Airplane Mode"
        ActionType.SHARE_TEXT -> "Share Text / Message"
        ActionType.SHOW_TOAST -> "Show Toast Notification"
        ActionType.SET_BRIGHTNESS -> "Set Screen Brightness"
        ActionType.SPEAK_TIME -> "Speak Current Time"
        ActionType.GET_GPS_LOCATION -> "Get GPS Coordinates"
        ActionType.SET_WIFI -> "Set Wi-Fi State (On/Off)"
        ActionType.SET_BLUETOOTH -> "Set Bluetooth State (On/Off)"
        ActionType.DISCREET_AUDIO_MEMO -> "Discreet 10s Audio Memo"
        ActionType.CAMERA_CAPTURE -> "Take Quick Camera Capture"
        ActionType.SPEAK_CLIPBOARD -> "Speak Clipboard Contents"
        ActionType.SPEAK_SMART_GREETING -> "Speak Text-to-Speech Smart Greeting"
        ActionType.WAIT_FOR_SHAKE -> "Wait For Phone Shaken"
        ActionType.WAIT_UNTIL_IDLE -> "Wait For Phone Idle State"
        ActionType.CHECK_LIGHT_LEVEL -> "Check Light Sensor (Lux)"
        ActionType.CHECK_PROXIMITY -> "Check Proximity Sensor"
    }
}



@Composable
fun ActionParamsConfig(
    action: Action,
    index: Int,
    actionsList: androidx.compose.runtime.snapshots.SnapshotStateList<Action>,
    parsedColor: Color,
    installedApps: List<InstalledAppInfo>,
    onShowAppPicker: (Int) -> Unit
) {
    when (action.type) {
        ActionType.SHOW_NOTIFICATION -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("Notification Text") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.TEXT_TO_SPEECH -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("Speech Text (Read aloud)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.SET_VOLUME -> {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Media Volume Level", style = MaterialTheme.typography.bodySmall)
                    Text("${action.paramInt}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = action.paramInt.toFloat(),
                    onValueChange = { v ->
                        actionsList[index] = action.copy(paramInt = v.toInt())
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = parsedColor,
                        activeTrackColor = parsedColor
                    )
                )
            }
        }
        ActionType.TOGGLE_FLASHLIGHT -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Flashlight State", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (action.paramInt == 1) "ON" else "OFF",
                        fontWeight = FontWeight.Bold,
                        color = if (action.paramInt == 1) parsedColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = action.paramInt == 1,
                        onCheckedChange = { isEnabled ->
                            actionsList[index] = action.copy(paramInt = if (isEnabled) 1 else 0)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = parsedColor)
                    )
                }
            }
        }
        ActionType.LAUNCH_APP -> {
            val currentAppName = installedApps.find { it.packageName == action.paramString }?.name ?: action.paramString
            OutlinedTextField(
                value = if (currentAppName.isEmpty()) "Tap to select an app" else currentAppName,
                onValueChange = {},
                readOnly = true,
                label = { Text("App to Launch") },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.clickable { onShowAppPicker(index) }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onShowAppPicker(index) },
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.OPEN_URL -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("URL Link to Open") },
                placeholder = { Text("e.g. google.com") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.DELAY -> {
            OutlinedTextField(
                value = if (action.paramInt <= 0) "" else action.paramInt.toString(),
                onValueChange = { text ->
                    val sec = text.toIntOrNull() ?: 0
                    actionsList[index] = action.copy(paramInt = sec)
                },
                label = { Text("Wait Delay (Seconds)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.VIBRATE -> {
            OutlinedTextField(
                value = if (action.paramInt <= 0) "500" else action.paramInt.toString(),
                onValueChange = { text ->
                    val ms = text.toIntOrNull() ?: 0
                    actionsList[index] = action.copy(paramInt = ms)
                },
                label = { Text("Vibrate Duration (Milliseconds)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.COPY_TO_CLIPBOARD -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("Text to Copy to Clipboard") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.MAKE_PHONE_CALL -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("Phone Number to Call") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.SEND_SMS_MESSAGE -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("Recipient & Message (format: phone|message)") },
                placeholder = { Text("e.g. +123456789|Hello there!") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.OPEN_WIFI_SETTINGS -> {
            Text(
                text = "No parameters required. Will automatically launch Android Wi-Fi settings panel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.OPEN_BLUETOOTH_SETTINGS -> {
            Text(
                text = "No parameters required. Will automatically launch Android Bluetooth settings panel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.LAUNCH_CAMERA -> {
            Text(
                text = "No parameters required. Will automatically launch system default Camera app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.TOGGLE_DARK_MODE -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (action.paramInt == 1) "Enable Dark Mode" else "Disable Dark Mode",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = action.paramInt == 1,
                    onCheckedChange = { isChecked ->
                        actionsList[index] = action.copy(paramInt = if (isChecked) 1 else 0)
                    }
                )
            }
        }
        ActionType.SET_RINGER_MODE -> {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    text = "Select Audio Profile:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf("Silent", "Vibrate", "Sound")
                    val icons = listOf("🔇", "📳", "🔊")
                    modes.forEachIndexed { modeIdx, label ->
                        val isSelected = action.paramInt == modeIdx
                        Card(
                            onClick = {
                                actionsList[index] = action.copy(paramInt = modeIdx)
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) parsedColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            ),
                            border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(text = icons[modeIdx], modifier = Modifier.padding(end = 4.dp))
                                    Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
        ActionType.PLAY_RINGTONE -> {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    text = "Select Sound Type:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val sounds = listOf("Short Alert", "Looping Ringtone")
                    val icons = listOf("🔔", "🎵")
                    sounds.forEachIndexed { soundIdx, label ->
                        val isSelected = action.paramInt == soundIdx
                        Card(
                            onClick = {
                                actionsList[index] = action.copy(paramInt = soundIdx)
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) parsedColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            ),
                            border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(text = icons[soundIdx], modifier = Modifier.padding(end = 4.dp))
                                    Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
        ActionType.TOGGLE_AIRPLANE_MODE -> {
            Text(
                text = "No parameters required. Will launch Android settings panel so you can toggle Airplane Mode.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.SHARE_TEXT -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("Text / Message to Share") },
                placeholder = { Text("Enter message or link to share...") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.SHOW_TOAST -> {
            OutlinedTextField(
                value = action.paramString,
                onValueChange = { text ->
                    actionsList[index] = action.copy(paramString = text)
                },
                label = { Text("Toast Notification Text") },
                placeholder = { Text("e.g. Shortcut triggered successfully!") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            )
        }
        ActionType.SET_BRIGHTNESS -> {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Screen Brightness Level", style = MaterialTheme.typography.bodySmall)
                    Text("${action.paramInt}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = action.paramInt.toFloat().coerceIn(0f, 100f),
                    onValueChange = { v ->
                        actionsList[index] = action.copy(paramInt = v.toInt())
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = parsedColor,
                        activeTrackColor = parsedColor
                    )
                )
            }
        }
        ActionType.SPEAK_TIME -> {
            Text(
                text = "No parameters required. Will speak the current time of day aloud.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.GET_GPS_LOCATION -> {
            Text(
                text = "No parameters required. Will query active location providers and log current GPS coordinates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.SET_WIFI -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (action.paramInt == 1) "Turn Wi-Fi ON" else "Turn Wi-Fi OFF",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = action.paramInt == 1,
                    onCheckedChange = { isChecked ->
                        actionsList[index] = action.copy(paramInt = if (isChecked) 1 else 0)
                    }
                )
            }
        }
        ActionType.SET_BLUETOOTH -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (action.paramInt == 1) "Turn Bluetooth ON" else "Turn Bluetooth OFF",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = action.paramInt == 1,
                    onCheckedChange = { isChecked ->
                        actionsList[index] = action.copy(paramInt = if (isChecked) 1 else 0)
                    }
                )
            }
        }
        ActionType.DISCREET_AUDIO_MEMO -> {
            Text(
                text = "Records 10 seconds of background audio when executed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.CAMERA_CAPTURE -> {
            Text(
                text = "Takes a quick background photo capture and saves it to local gallery.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.SPEAK_CLIPBOARD -> {
            Text(
                text = "Reads the device clipboard's current text content aloud via TTS.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.SPEAK_SMART_GREETING -> {
            Text(
                text = "Speaks a personalized Text-To-Speech morning/daily greeting summary.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.WAIT_FOR_SHAKE -> {
            Text(
                text = "Pauses sequence and waits until device is physically shaken.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.WAIT_UNTIL_IDLE -> {
            Text(
                text = "Pauses sequence and waits until device becomes idle and stationary.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.CHECK_LIGHT_LEVEL -> {
            Text(
                text = "Queries ambient light sensor and speaks current brightness level in lux.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ActionType.CHECK_PROXIMITY -> {
            Text(
                text = "Queries proximity sensor and speaks state (NEAR vs FAR).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStepScreen(
    parsedColor: Color,
    onBack: () -> Unit,
    onSelectActionType: (ActionType) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    
    val categories = listOf(
        ActionCategory(
            name = "System & Audio",
            icon = "🔈",
            description = "Adjust media volume, sound profiles, brightness, and haptics",
            types = listOf(
                ActionType.SET_VOLUME,
                ActionType.SET_RINGER_MODE,
                ActionType.SET_BRIGHTNESS,
                ActionType.TOGGLE_DARK_MODE,
                ActionType.VIBRATE
            )
        ),
        ActionCategory(
            name = "Apps & Launching",
            icon = "📱",
            description = "Launch system camera, other installed apps, or open web URLs",
            types = listOf(
                ActionType.LAUNCH_APP,
                ActionType.LAUNCH_CAMERA,
                ActionType.CAMERA_CAPTURE,
                ActionType.OPEN_URL
            )
        ),
        ActionCategory(
            name = "Speech & Alerts",
            icon = "💬",
            description = "Read texts aloud, speak system time, notify, or speak clipboard",
            types = listOf(
                ActionType.SHOW_NOTIFICATION,
                ActionType.SHOW_TOAST,
                ActionType.TEXT_TO_SPEECH,
                ActionType.SPEAK_TIME,
                ActionType.SPEAK_CLIPBOARD,
                ActionType.SPEAK_SMART_GREETING
            )
        ),
        ActionCategory(
            name = "Utilities & Tools",
            icon = "🔧",
            description = "Flashlight toggle, copy text, share data, wait delay, record memo",
            types = listOf(
                ActionType.TOGGLE_FLASHLIGHT,
                ActionType.COPY_TO_CLIPBOARD,
                ActionType.SHARE_TEXT,
                ActionType.DELAY,
                ActionType.DISCREET_AUDIO_MEMO
            )
        ),
        ActionCategory(
            name = "Connectivity & Sensors",
            icon = "📡",
            description = "Open settings or toggle Wi-Fi, Bluetooth, Airplane Mode, or GPS",
            types = listOf(
                ActionType.OPEN_WIFI_SETTINGS,
                ActionType.OPEN_BLUETOOTH_SETTINGS,
                ActionType.SET_WIFI,
                ActionType.SET_BLUETOOTH,
                ActionType.TOGGLE_AIRPLANE_MODE,
                ActionType.GET_GPS_LOCATION
            )
        ),
        ActionCategory(
            name = "Device Sensors",
            icon = "🎛️",
            description = "Check ambient sensors or wait for physical gestures",
            types = listOf(
                ActionType.WAIT_FOR_SHAKE,
                ActionType.WAIT_UNTIL_IDLE,
                ActionType.CHECK_LIGHT_LEVEL,
                ActionType.CHECK_PROXIMITY
            )
        ),
        ActionCategory(
            name = "Communication",
            icon = "📞",
            description = "Initiate telephone calls or compose/send SMS messages",
            types = listOf(
                ActionType.MAKE_PHONE_CALL,
                ActionType.SEND_SMS_MESSAGE
            )
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Select Action Type", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search action steps...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )
            
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                categories.forEach { category ->
                    val filteredTypes = category.types.filter { type ->
                        val name = getActionName(type)
                        val desc = getActionDescription(type)
                        name.contains(searchQuery, ignoreCase = true) || desc.contains(searchQuery, ignoreCase = true)
                    }
                    
                    if (filteredTypes.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(category.icon, fontSize = 20.sp)
                                        Column {
                                            Text(
                                                text = category.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = parsedColor
                                            )
                                            Text(
                                                text = category.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                    
                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                    Spacer(modifier = Modifier.height(8.dp))

                                    filteredTypes.forEach { type ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onSelectActionType(type) }
                                                .padding(horizontal = 8.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(parsedColor.copy(alpha = 0.1f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = getActionIcon(type),
                                                    contentDescription = null,
                                                    tint = parsedColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            
                                            Spacer(modifier = Modifier.width(12.dp))
                                            
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = getActionName(type),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = getActionDescription(type),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                            
                                            Icon(
                                                imageVector = Icons.Default.ArrowForward,
                                                contentDescription = "Select",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class ActionCategory(
    val name: String,
    val icon: String,
    val description: String,
    val types: List<ActionType>
)

fun getActionDescription(type: ActionType): String {
    return when (type) {
        ActionType.SHOW_NOTIFICATION -> "Display a system notification with custom text."
        ActionType.TEXT_TO_SPEECH -> "Speak a text aloud using Text-to-Speech (TTS)."
        ActionType.SET_VOLUME -> "Adjust device media volume to a specific percentage."
        ActionType.TOGGLE_FLASHLIGHT -> "Turn the device camera flashlight on or off."
        ActionType.LAUNCH_APP -> "Launch any installed application on your device."
        ActionType.OPEN_URL -> "Open a website URL in the system default browser."
        ActionType.DELAY -> "Pause the shortcut sequence for a given number of seconds."
        ActionType.VIBRATE -> "Trigger a haptic vibration pulse of custom duration."
        ActionType.COPY_TO_CLIPBOARD -> "Copy a custom text string to the device clipboard."
        ActionType.MAKE_PHONE_CALL -> "Initiate a direct telephone call to a specific phone number."
        ActionType.SEND_SMS_MESSAGE -> "Prepare or send an SMS message to a chosen contact."
        ActionType.OPEN_WIFI_SETTINGS -> "Open the system Wi-Fi connection settings page."
        ActionType.OPEN_BLUETOOTH_SETTINGS -> "Open the system Bluetooth connection settings page."
        ActionType.LAUNCH_CAMERA -> "Open the default camera application."
        ActionType.TOGGLE_DARK_MODE -> "Switch system theme between light and dark modes."
        ActionType.SET_RINGER_MODE -> "Change ringer profile: Muted, Vibrate, or Sound."
        ActionType.PLAY_RINGTONE -> "Play a default ringtone or alarm sound."
        ActionType.TOGGLE_AIRPLANE_MODE -> "Request system Airplane Mode settings panel."
        ActionType.SHARE_TEXT -> "Share text data to other apps via standard Share Sheet."
        ActionType.SHOW_TOAST -> "Show a temporary toast message popup at the bottom."
        ActionType.SET_BRIGHTNESS -> "Set system screen brightness level (0% - 100%)."
        ActionType.SPEAK_TIME -> "Vocally speak the current system time out loud."
        ActionType.GET_GPS_LOCATION -> "Query GPS sensors and speak/log current location."
        ActionType.SET_WIFI -> "Request settings to toggle Wi-Fi status."
        ActionType.SET_BLUETOOTH -> "Request settings to toggle Bluetooth status."
        ActionType.DISCREET_AUDIO_MEMO -> "Silently record a 10-second background audio memo."
        ActionType.CAMERA_CAPTURE -> "Silently take a quick picture using the camera."
        ActionType.SPEAK_CLIPBOARD -> "Vocally speak whatever is currently on your clipboard."
        ActionType.SPEAK_SMART_GREETING -> "Speak a personalized smart morning/day greeting summary."
        ActionType.WAIT_FOR_SHAKE -> "Pause and wait until device is physically shaken."
        ActionType.WAIT_UNTIL_IDLE -> "Pause and wait until device is idle and stationary."
        ActionType.CHECK_LIGHT_LEVEL -> "Query ambient light sensor and speak brightness in lux."
        ActionType.CHECK_PROXIMITY -> "Query proximity sensor and speak near/far state."
    }
}
