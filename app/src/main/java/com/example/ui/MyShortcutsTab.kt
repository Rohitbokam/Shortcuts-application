package com.example.ui

import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.ActionType
import com.example.data.ShortcutEntity
import com.example.data.TriggerType
import android.os.Build
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.automation.ShortcutWidgetProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MyShortcutsTab(
    viewModel: ShortcutViewModel,
    onEditShortcut: (Long) -> Unit,
    onCreateShortcut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val shortcuts by viewModel.shortcuts.collectAsState()
    val isServiceRunning by viewModel.isServiceRunning.collectAsState()
    val executingShortcuts by viewModel.executingShortcuts.collectAsState()
    val permissionsGranted by viewModel.permissionsGranted.collectAsState()
    val isBatteryOptimizationIgnored by viewModel.isBatteryOptimizationIgnored.collectAsState()
    
    var searchQuery by remember { mutableStateOf("") }
    var showDeleteConfirmDialog by remember { mutableStateOf<ShortcutEntity?>(null) }
    var showMultiDeleteConfirm by remember { mutableStateOf(false) }
    var selectedShortcutIds by remember { mutableStateOf(setOf<Long>()) }
    var isInSelectionMode by remember { mutableStateOf(false) }
    var isAccessExpanded by remember { mutableStateOf(false) }
    var showScheduleDialogFor by remember { mutableStateOf<ShortcutEntity?>(null) }
    var activeMenuShortcutId by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.checkServiceStatus()
    }

    // Observe service state and permissions on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkServiceStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkServiceStatus()
    }

    val filteredShortcuts = remember(shortcuts, searchQuery) {
        if (searchQuery.isBlank()) {
            shortcuts
        } else {
            shortcuts.filter { shortcut ->
                val query = searchQuery.trim()
                val nameMatch = shortcut.name.contains(query, ignoreCase = true)
                val categoryMatch = shortcut.category.contains(query, ignoreCase = true)
                
                val triggerDesc = getTriggerShortDesc(shortcut.triggerType, shortcut.triggerValue)
                val triggerMatch = triggerDesc.contains(query, ignoreCase = true) ||
                        shortcut.triggerType.name.contains(query, ignoreCase = true) ||
                        shortcut.triggerValue.contains(query, ignoreCase = true)
                
                val actionsMatch = shortcut.actions.any { action ->
                    getActionName(action.type).contains(query, ignoreCase = true) ||
                            action.paramString.contains(query, ignoreCase = true)
                }
                
                nameMatch || categoryMatch || triggerMatch || actionsMatch
            }
        }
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
        
        // Small Top Row with Select and Plus (No Folders back arrow)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isInSelectionMode) "Done" else "Select",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Normal,
                fontSize = 17.sp,
                modifier = Modifier.clickable {
                    if (isInSelectionMode) {
                        isInSelectionMode = false
                        selectedShortcutIds = emptySet()
                    } else {
                        isInSelectionMode = true
                    }
                }
            )

            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Create Shortcut",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(24.dp)
                    .clickable { onCreateShortcut() }
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Large Apple-style Header: All Shortcuts
        Text(
            text = "All Shortcuts",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Clean borderless Search Bar (Apple style fully rounded)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { 
                Text(
                    text = "Search", 
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    fontSize = 17.sp
                ) 
            },
            leadingIcon = { 
                Icon(
                    imageVector = Icons.Default.Search, 
                    contentDescription = "Search", 
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                ) 
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close, 
                            contentDescription = "Clear", 
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
                errorBorderColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // List / Grid Section
        if (filteredShortcuts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Empty",
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (searchQuery.isNotEmpty()) "No Search Results" else "No Shortcuts Yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (searchQuery.isNotEmpty()) "Try searching for another keyword." else "Create your own automated flow by tapping '+' above, or import templates from the Gallery!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredShortcuts, key = { it.id }) { shortcut ->
                    val parsedColor = remember(shortcut.colorHex) {
                        try {
                            Color(android.graphics.Color.parseColor(shortcut.colorHex))
                        } catch (e: Exception) {
                            Color(0xFF2196F3)
                        }
                    }

                    val isExecuting = shortcut.id in executingShortcuts
                    val isSelected = shortcut.id in selectedShortcutIds

                    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val cardScale by animateFloatAsState(
                        targetValue = if (isPressed) 0.93f else 1.0f,
                        animationSpec = tween(durationMillis = 150),
                        label = "cardScale"
                    )
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

                     Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .graphicsLayer {
                                scaleX = cardScale
                                scaleY = cardScale
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = androidx.compose.foundation.LocalIndication.current,
                                onClick = {
                                    if (isInSelectionMode) {
                                        selectedShortcutIds = if (isSelected) {
                                            selectedShortcutIds - shortcut.id
                                        } else {
                                            selectedShortcutIds + shortcut.id
                                        }
                                    } else {
                                        viewModel.runShortcut(shortcut)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    if (isInSelectionMode) {
                                        selectedShortcutIds = if (isSelected) {
                                            selectedShortcutIds - shortcut.id
                                        } else {
                                            selectedShortcutIds + shortcut.id
                                        }
                                    } else {
                                        onEditShortcut(shortcut.id)
                                    }
                                }
                            ),
                        colors = CardDefaults.cardColors(containerColor = parsedColor),
                        shape = RoundedCornerShape(18.dp),
                        border = if (isInSelectionMode && isSelected) {
                            BorderStroke(3.dp, Color.White)
                        } else null,
                        elevation = CardDefaults.cardElevation(defaultElevation = if (isInSelectionMode && isSelected) 6.dp else 1.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Top Row: Icon/Loader + Option Button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isExecuting) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    } else {
                                        val iconName = shortcut.iconName
                                        val isCustom = remember(iconName) { !IconHelper.availableIcons.contains(iconName) }
                                        if (isCustom) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.2f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = iconName,
                                                    fontSize = 15.sp,
                                                    color = Color.White
                                                )
                                            }
                                        } else {
                                            val iconVector = remember(iconName) { IconHelper.getIconByName(iconName) }
                                            Icon(
                                                imageVector = iconVector,
                                                contentDescription = shortcut.iconName,
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
 
                                    // Selection mode check vs. edit button
                                    if (isInSelectionMode) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.2f))
                                                .border(1.dp, Color.White, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = parsedColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        // Translucent Circular options (...) button to show interactive dropdown menu
                                        var showCardMenu by remember { mutableStateOf(false) }
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.2f))
                                                .clickable {
                                                    showCardMenu = true
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreHoriz,
                                                contentDescription = "Options",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )

                                            DropdownMenu(
                                                expanded = showCardMenu,
                                                onDismissRequest = { showCardMenu = false },
                                                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Edit Shortcut", color = MaterialTheme.colorScheme.onSurface) },
                                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        showCardMenu = false
                                                        onEditShortcut(shortcut.id)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { 
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(if (shortcut.isActive) "Active (On)" else "Inactive (Off)", color = MaterialTheme.colorScheme.onSurface)
                                                        }
                                                    },
                                                    leadingIcon = { 
                                                        Icon(
                                                            imageVector = if (shortcut.isActive) Icons.Default.ToggleOn else Icons.Default.ToggleOff, 
                                                            contentDescription = null, 
                                                            tint = if (shortcut.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(24.dp)
                                                        ) 
                                                    },
                                                    onClick = {
                                                        showCardMenu = false
                                                        viewModel.saveShortcut(shortcut.copy(isActive = !shortcut.isActive))
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Pin to Home Screen", color = MaterialTheme.colorScheme.onSurface) },
                                                    leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        showCardMenu = false
                                                        pinShortcutWidget(context, shortcut)
                                                    }
                                                )
                                                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                                DropdownMenuItem(
                                                    text = { Text("Delete Shortcut", color = Color.Red) },
                                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        showCardMenu = false
                                                        viewModel.deleteShortcut(shortcut.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
 
                                // Bottom Column: Name & Details
                                Column {
                                    Text(
                                        text = shortcut.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 18.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (shortcut.actions.size == 1) "1 action" else "${shortcut.actions.size} actions",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = Color.White.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        } // Closes parent Column container so floating bar is in the Box context

        // Floating Selection Command Bar
        AnimatedVisibility(
            visible = isInSelectionMode,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
            enter = androidx.compose.animation.fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
            exit = androidx.compose.animation.fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${selectedShortcutIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Actions with selection",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                if (selectedShortcutIds.size == filteredShortcuts.size) {
                                    selectedShortcutIds = emptySet()
                                } else {
                                    selectedShortcutIds = filteredShortcuts.map { it.id }.toSet()
                                }
                            }
                        ) {
                            Text(
                                text = if (selectedShortcutIds.size == filteredShortcuts.size) "Deselect All" else "Select All",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        Button(
                            onClick = {
                                if (selectedShortcutIds.isNotEmpty()) {
                                    showMultiDeleteConfirm = true
                                } else {
                                    Toast.makeText(context, "Please select at least one shortcut", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(12.dp),
                            enabled = selectedShortcutIds.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Selected",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }

    // Individual Delete Confirmation Dialog
    showDeleteConfirmDialog?.let { shortcut ->
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = null },
            title = { Text("Delete Shortcut") },
            text = { Text("Are you sure you want to delete \"${shortcut.name}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = shortcut.name
                        viewModel.deleteShortcut(shortcut.id)
                        showDeleteConfirmDialog = null
                        coroutineScope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = "\"$name\" deleted",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Long
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.undoLastDelete()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Multi-Delete Confirmation Dialog
    if (showMultiDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showMultiDeleteConfirm = false },
            title = { Text("Delete Shortcuts") },
            text = { Text("Are you sure you want to delete ${selectedShortcutIds.size} selected shortcuts?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val size = selectedShortcutIds.size
                        viewModel.deleteShortcuts(selectedShortcutIds.toList())
                        isInSelectionMode = false
                        selectedShortcutIds = emptySet()
                        showMultiDeleteConfirm = false
                        coroutineScope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = "$size shortcuts deleted",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Long
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.undoLastDelete()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMultiDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Schedule Toggle & Configuration Dialog
    showScheduleDialogFor?.let { shortcut ->
        var selectedType by remember(shortcut.id) { mutableStateOf(shortcut.scheduleType) }
        var selectedUntilTime by remember(shortcut.id) { mutableStateOf(if (shortcut.scheduleUntilTime > 0L) shortcut.scheduleUntilTime else System.currentTimeMillis() + 3600000L) }
        var selectedDaysString by remember(shortcut.id) { mutableStateOf(shortcut.scheduleDays) }
        var tempIsActive by remember(shortcut.id) { mutableStateOf(shortcut.isActive) }

        val activeDaysList = remember(selectedDaysString) {
            selectedDaysString.split(",").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }.toMutableStateList()
        }

        AlertDialog(
            onDismissRequest = { showScheduleDialogFor = null },
            title = {
                Text(
                    text = "Configure Schedule\n\"${shortcut.name}\"",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Choose how and when this automation shortcut should execute in the background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Master Active Toggle inside the dialog
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active State",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (tempIsActive) "Shortcut is enabled to run" else "Shortcut is fully paused/disabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = tempIsActive,
                            onCheckedChange = { tempIsActive = it }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    Text(
                        text = "SCHEDULE MODE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Always / Standard Mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (selectedType == "ALWAYS") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(if (selectedType == "ALWAYS") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable { selectedType = "ALWAYS" }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = selectedType == "ALWAYS",
                                onClick = { selectedType = "ALWAYS" }
                            )
                            Column {
                                Text(
                                    text = "Always / Indefinite",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Runs anytime according to its basic trigger configuration.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Temporary ON Mode (Active until specified time)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (selectedType == "TEMPORARY_ON") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(if (selectedType == "TEMPORARY_ON") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable { selectedType = "TEMPORARY_ON" }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = selectedType == "TEMPORARY_ON",
                                onClick = { selectedType = "TEMPORARY_ON" }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Temporary ON",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Keep ON until date & time, then automatically turn OFF.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (selectedType == "TEMPORARY_ON") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    val dateFormatted = java.text.SimpleDateFormat("MMM d, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(selectedUntilTime))
                                    Button(
                                        onClick = {
                                            val cal = java.util.Calendar.getInstance()
                                            android.app.DatePickerDialog(
                                                context,
                                                { _, year, month, day ->
                                                    cal.set(java.util.Calendar.YEAR, year)
                                                    cal.set(java.util.Calendar.MONTH, month)
                                                    cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                                                    android.app.TimePickerDialog(
                                                        context,
                                                        { _, hour, min ->
                                                            cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                                                            cal.set(java.util.Calendar.MINUTE, min)
                                                            selectedUntilTime = cal.timeInMillis
                                                        },
                                                        cal.get(java.util.Calendar.HOUR_OF_DAY),
                                                        cal.get(java.util.Calendar.MINUTE),
                                                        false
                                                    ).show()
                                                },
                                                cal.get(java.util.Calendar.YEAR),
                                                cal.get(java.util.Calendar.MONTH),
                                                cal.get(java.util.Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Until: $dateFormatted", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Temporary OFF Mode (Inactive until specified time, then active again)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (selectedType == "TEMPORARY_OFF") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(if (selectedType == "TEMPORARY_OFF") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable { selectedType = "TEMPORARY_OFF" }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = selectedType == "TEMPORARY_OFF",
                                onClick = { selectedType = "TEMPORARY_OFF" }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Temporary OFF",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Keep OFF until date & time, then automatically turn back ON.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (selectedType == "TEMPORARY_OFF") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    val dateFormatted = java.text.SimpleDateFormat("MMM d, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(selectedUntilTime))
                                    Button(
                                        onClick = {
                                            val cal = java.util.Calendar.getInstance()
                                            android.app.DatePickerDialog(
                                                context,
                                                { _, year, month, day ->
                                                    cal.set(java.util.Calendar.YEAR, year)
                                                    cal.set(java.util.Calendar.MONTH, month)
                                                    cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                                                    android.app.TimePickerDialog(
                                                        context,
                                                        { _, hour, min ->
                                                            cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                                                            cal.set(java.util.Calendar.MINUTE, min)
                                                            selectedUntilTime = cal.timeInMillis
                                                        },
                                                        cal.get(java.util.Calendar.HOUR_OF_DAY),
                                                        cal.get(java.util.Calendar.MINUTE),
                                                        false
                                                    ).show()
                                                },
                                                cal.get(java.util.Calendar.YEAR),
                                                cal.get(java.util.Calendar.MONTH),
                                                cal.get(java.util.Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Off Until: $dateFormatted", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Days of Week Mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (selectedType == "DAYS") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(if (selectedType == "DAYS") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable { selectedType = "DAYS" }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = selectedType == "DAYS",
                                onClick = { selectedType = "DAYS" }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Days of Week",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Only run this shortcut on specific selected days of the week.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (selectedType == "DAYS") {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    // Row of Day Badges: Su, Mo, Tu, We, Th, Fr, Sa
                                    val daysMapping = listOf(
                                        1 to "Su", 2 to "Mo", 3 to "Tu", 4 to "We", 5 to "Th", 6 to "Fr", 7 to "Sa"
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        daysMapping.forEach { (index, name) ->
                                            val isDaySelected = activeDaysList.contains(index)
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isDaySelected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.surfaceVariant
                                                    )
                                                    .clickable {
                                                        if (isDaySelected) {
                                                            activeDaysList.remove(index)
                                                        } else {
                                                            activeDaysList.add(index)
                                                        }
                                                        selectedDaysString = activeDaysList.sorted().joinToString(",")
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = name,
                                                    color = if (isDaySelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedShortcut = shortcut.copy(
                            isActive = tempIsActive,
                            scheduleType = selectedType,
                            scheduleUntilTime = selectedUntilTime,
                            scheduleDays = selectedDaysString
                        )
                        viewModel.saveShortcut(updatedShortcut)
                        showScheduleDialogFor = null
                        Toast.makeText(context, "Schedule updated successfully!", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Apply Schedule", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialogFor = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

fun getTriggerShortDesc(type: TriggerType, value: String): String {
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

fun getActionIcon(type: ActionType): ImageVector {
    return when (type) {
        ActionType.SHOW_NOTIFICATION -> Icons.Default.Notifications
        ActionType.TEXT_TO_SPEECH -> Icons.Default.Hearing
        ActionType.SET_VOLUME -> Icons.Default.VolumeUp
        ActionType.TOGGLE_FLASHLIGHT -> Icons.Default.FlashlightOn
        ActionType.LAUNCH_APP -> Icons.Default.Launch
        ActionType.OPEN_URL -> Icons.Default.Link
        ActionType.DELAY -> Icons.Default.HourglassEmpty
        ActionType.VIBRATE -> Icons.Default.Vibration
        ActionType.COPY_TO_CLIPBOARD -> Icons.Default.ContentCopy
        ActionType.MAKE_PHONE_CALL -> Icons.Default.Call
        ActionType.SEND_SMS_MESSAGE -> Icons.Default.Sms
        ActionType.OPEN_WIFI_SETTINGS -> Icons.Default.Wifi
        ActionType.OPEN_BLUETOOTH_SETTINGS -> Icons.Default.Bluetooth
        ActionType.LAUNCH_CAMERA -> Icons.Default.CameraAlt
        ActionType.TOGGLE_DARK_MODE -> Icons.Default.DarkMode
        ActionType.SET_RINGER_MODE -> Icons.Default.VolumeOff
        ActionType.PLAY_RINGTONE -> Icons.Default.MusicNote
        ActionType.TOGGLE_AIRPLANE_MODE -> Icons.Default.Flight
        ActionType.SHARE_TEXT -> Icons.Default.Share
        ActionType.SHOW_TOAST -> Icons.Default.Textsms
        ActionType.SET_BRIGHTNESS -> Icons.Default.BrightnessMedium
        ActionType.SPEAK_TIME -> Icons.Default.AccessTime
        ActionType.GET_GPS_LOCATION -> Icons.Default.MyLocation
        ActionType.SET_WIFI -> Icons.Default.WifiTethering
        ActionType.SET_BLUETOOTH -> Icons.Default.BluetoothConnected
        ActionType.DISCREET_AUDIO_MEMO -> Icons.Default.Mic
        ActionType.CAMERA_CAPTURE -> Icons.Default.Camera
        ActionType.SPEAK_CLIPBOARD -> Icons.Default.Assignment
        ActionType.SPEAK_SMART_GREETING -> Icons.Default.Face
        ActionType.WAIT_FOR_SHAKE -> Icons.Default.ScreenRotation
        ActionType.WAIT_UNTIL_IDLE -> Icons.Default.StayCurrentPortrait
        ActionType.CHECK_LIGHT_LEVEL -> Icons.Default.WbSunny
        ActionType.CHECK_PROXIMITY -> Icons.Default.Visibility
    }
}

object Util {
    fun getScheduleInfo(shortcut: ShortcutEntity): String {
        return when (shortcut.scheduleType) {
            "TEMPORARY_ON" -> {
                val dateStr = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(shortcut.scheduleUntilTime))
                "On until $dateStr"
            }
            "TEMPORARY_OFF" -> {
                val dateStr = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(shortcut.scheduleUntilTime))
                "Off until $dateStr"
            }
            "DAYS" -> {
                val dayNames = mapOf("1" to "Su", "2" to "Mo", "3" to "Tu", "4" to "We", "5" to "Th", "6" to "Fr", "7" to "Sa")
                val activeDays = shortcut.scheduleDays.split(",").filter { it.isNotEmpty() }.mapNotNull { dayNames[it] }
                "Days: ${activeDays.joinToString(",")}"
            }
            else -> if (shortcut.isActive) "Always On" else "Always Off"
        }
    }
}

fun pinShortcutWidget(context: Context, shortcut: ShortcutEntity) {
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val myProvider = ComponentName(context, ShortcutWidgetProvider::class.java)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
        val widgetIdRequest = System.currentTimeMillis().toInt()
        
        val successCallback = PendingIntent.getBroadcast(
            context,
            widgetIdRequest,
            Intent(context, ShortcutWidgetProvider::class.java).apply {
                action = ShortcutWidgetProvider.ACTION_WIDGET_PINNED_CALLBACK
                putExtra("shortcut_id", shortcut.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        
        val extras = android.os.Bundle().apply {
            putLong("shortcut_id", shortcut.id)
        }
        
        appWidgetManager.requestPinAppWidget(myProvider, extras, successCallback)
        Toast.makeText(context, "Pin request sent! Drag to Home or tap Add.", Toast.LENGTH_LONG).show()
    } else {
        Toast.makeText(context, "Pinning widgets is not supported on this device's launcher.", Toast.LENGTH_LONG).show()
    }
}
