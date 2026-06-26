package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.automation.AutomationService
import com.example.automation.LauncherShortcutHelper
import com.example.automation.ShortcutExecutor
import com.example.data.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledAppInfo(val name: String, val packageName: String)

data class UndoState(
    val message: String,
    val secondsLeft: Int,
    val timestamp: Long
)

class ShortcutViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val database = AppDatabase.getDatabase(context)
    private val repository = ShortcutRepository(database.shortcutDao())
    private val executor = ShortcutExecutor(context, repository)

    val shortcuts: StateFlow<List<ShortcutEntity>> = repository.allShortcuts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val logs: StateFlow<List<LogEntity>> = repository.allLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(AutomationService.isServiceRunning)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _executingShortcuts = MutableStateFlow<Set<Long>>(emptySet())
    val executingShortcuts: StateFlow<Set<Long>> = _executingShortcuts.asStateFlow()

    private val _permissionsGranted = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val permissionsGranted: StateFlow<Map<String, Boolean>> = _permissionsGranted.asStateFlow()

    private val _isBatteryOptimizationIgnored = MutableStateFlow(false)
    val isBatteryOptimizationIgnored: StateFlow<Boolean> = _isBatteryOptimizationIgnored.asStateFlow()

    private val _isOverlayPermissionGranted = MutableStateFlow(false)
    val isOverlayPermissionGranted: StateFlow<Boolean> = _isOverlayPermissionGranted.asStateFlow()

    private val _isUsageStatsPermissionGranted = MutableStateFlow(false)
    val isUsageStatsPermissionGranted: StateFlow<Boolean> = _isUsageStatsPermissionGranted.asStateFlow()

    private val _userEnabledPermissions = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val userEnabledPermissions: StateFlow<Map<String, Boolean>> = _userEnabledPermissions.asStateFlow()

    init {
        loadInstalledApps()
        checkServiceStatus()
        
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val hasInitializedDefaults = prefs.getBoolean("has_initialized_defaults_v2", false)
        if (!hasInitializedDefaults) {
            viewModelScope.launch {
                createDefaultShortcuts()
                prefs.edit().putBoolean("has_initialized_defaults_v2", true).apply()
            }
        }

        // Auto-start service on app launch if enabled (default to true)
        val isServiceEnabled = prefs.getBoolean("service_enabled", true)
        if (isServiceEnabled && !AutomationService.isServiceRunning) {
            AutomationService.startService(context)
            _isServiceRunning.value = true
        }

        // Keep dynamic launcher shortcuts synchronized
        viewModelScope.launch {
            shortcuts.collect { list ->
                LauncherShortcutHelper.updateLauncherShortcuts(context, list)
            }
        }
    }

    fun checkServiceStatus() {
        _isServiceRunning.value = AutomationService.isServiceRunning
        
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(
                android.Manifest.permission.POST_NOTIFICATIONS,
                android.Manifest.permission.SEND_SMS,
                android.Manifest.permission.CALL_PHONE,
                android.Manifest.permission.CAMERA
            )
        } else {
            listOf(
                android.Manifest.permission.SEND_SMS,
                android.Manifest.permission.CALL_PHONE,
                android.Manifest.permission.CAMERA
            )
        }
        val results = permissions.associateWith { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
        _permissionsGranted.value = results

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        _isBatteryOptimizationIgnored.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }

        _isOverlayPermissionGranted.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }

        _isUsageStatsPermissionGranted.value = checkUsageStatsPermission(context)

        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val allKeys = listOf(
            "POST_NOTIFICATIONS",
            "SEND_SMS",
            "CALL_PHONE",
            "CAMERA",
            "OVERLAY",
            "USAGE_STATS",
            "BATTERY_OPTIMIZATION"
        )
        val userEnabled = allKeys.associateWith { key ->
            prefs.getBoolean("pref_enabled_$key", true)
        }
        _userEnabledPermissions.value = userEnabled
    }

    fun setUserPermissionEnabled(key: String, enabled: Boolean) {
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("pref_enabled_$key", enabled).apply()
        checkServiceStatus()
    }

    fun requestIgnoreBatteryOptimizations(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${ctx.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                ctx.startActivity(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun requestOverlayPermission(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${ctx.packageName}")
                ).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                ctx.startActivity(intent)
            } catch (e: Exception) {
                try {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    ctx.startActivity(intent)
                } catch (ex: Exception) {
                    ex.printStackTrace()
                }
            }
        }
    }

    fun requestUsageStatsPermission(ctx: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_USAGE_ACCESS_SETTINGS,
                Uri.parse("package:${ctx.packageName}")
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            ctx.startActivity(intent)
        } catch (e: Exception) {
            try {
                val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                ctx.startActivity(intent)
            } catch (ex: Exception) {
                ex.printStackTrace()
            }
        }
    }

    private fun checkUsageStatsPermission(ctx: Context): Boolean {
        return try {
            val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    ctx.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    ctx.packageName
                )
            }
            mode == android.app.AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            false
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = context.packageManager
            val combinedList = mutableListOf<InstalledAppInfo>()
            
            // Query launcher activities (guarantees launchable apps only)
            try {
                val intent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val resolveInfos = pm.queryIntentActivities(intent, 0)
                resolveInfos.forEach { info ->
                    val name = info.loadLabel(pm).toString()
                    val packageName = info.activityInfo.packageName
                    if (name.isNotEmpty() && packageName.isNotEmpty()) {
                        combinedList.add(InstalledAppInfo(name = name, packageName = packageName))
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            val finalUniqueList = combinedList.distinctBy { it.packageName }.sortedBy { it.name }
            _installedApps.value = finalUniqueList
        }
    }

    private fun createDefaultShortcuts() {
        viewModelScope.launch {
            val defaults = listOf(
                ShortcutEntity(
                    name = "Work Focus Mode",
                    colorHex = "#2196F3", // Blue
                    iconName = "Work",
                    triggerType = TriggerType.MANUAL,
                    actions = listOf(
                        Action(ActionType.SET_VOLUME, paramInt = 15),
                        Action(ActionType.TEXT_TO_SPEECH, paramString = "Work mode enabled. Muted media volume."),
                        Action(ActionType.SHOW_NOTIFICATION, paramString = "Work focus mode active. Media volume set to 15%.")
                    )
                ),
                ShortcutEntity(
                    name = "Battery Alert Mode",
                    colorHex = "#F44336", // Red
                    iconName = "BatteryAlert",
                    triggerType = TriggerType.BATTERY_LEVEL,
                    triggerValue = "20",
                    actions = listOf(
                        Action(ActionType.TOGGLE_FLASHLIGHT, paramInt = 0), // Turn off flashlight
                        Action(ActionType.SHOW_NOTIFICATION, paramString = "Low battery warning! Battery is under 20%."),
                        Action(ActionType.TEXT_TO_SPEECH, paramString = "Warning. Battery is low. Please connect charger.")
                    )
                ),
                ShortcutEntity(
                    name = "Mute on Screen Off",
                    colorHex = "#9C27B0", // Purple
                    iconName = "PowerSettings",
                    triggerType = TriggerType.SCREEN_OFF,
                    actions = listOf(
                        Action(ActionType.SET_VOLUME, paramInt = 0),
                        Action(ActionType.SHOW_NOTIFICATION, paramString = "Device lock. Media muted.")
                    )
                ),
                ShortcutEntity(
                    name = "Morning Wakeup Routine",
                    colorHex = "#FF9800", // Orange
                    iconName = "Alarm",
                    triggerType = TriggerType.TIME_OF_DAY,
                    triggerValue = "08:00",
                    actions = listOf(
                        Action(ActionType.SET_VOLUME, paramInt = 70),
                        Action(ActionType.TEXT_TO_SPEECH, paramString = "Good morning! Time to start your day."),
                        Action(ActionType.SHOW_NOTIFICATION, paramString = "Morning wakeup routine started!")
                    )
                )
            )
            for (shortcut in defaults) {
                repository.insertShortcut(shortcut)
            }
        }
    }

    fun toggleService(enable: Boolean) {
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("service_enabled", enable).apply()
        
        if (enable) {
            AutomationService.startService(context)
        } else {
            AutomationService.stopService(context)
        }
        _isServiceRunning.value = enable
    }

    fun saveShortcut(shortcut: ShortcutEntity) {
        viewModelScope.launch {
            repository.insertShortcut(shortcut)
        }
    }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val shortcutListType = Types.newParameterizedType(List::class.java, ShortcutEntity::class.java)
    private val shortcutListAdapter = moshi.adapter<List<ShortcutEntity>>(shortcutListType)

    private var lastDeletedShortcuts: List<ShortcutEntity> = emptyList()

    private val _undoState = MutableStateFlow<UndoState?>(null)
    val undoState: StateFlow<UndoState?> = _undoState.asStateFlow()

    private var undoJob: Job? = null

    fun triggerUndoTimer(message: String) {
        undoJob?.cancel()
        undoJob = viewModelScope.launch {
            for (i in 5 downTo 1) {
                _undoState.value = UndoState(message, i, System.currentTimeMillis())
                delay(1000)
            }
            _undoState.value = null
        }
    }

    fun dismissUndo() {
        undoJob?.cancel()
        _undoState.value = null
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch {
            repository.getShortcutById(id)?.let { deleted ->
                lastDeletedShortcuts = listOf(deleted)
                repository.deleteShortcut(id)
                triggerUndoTimer("\"${deleted.name}\" deleted")
            }
        }
    }

    fun deleteShortcuts(ids: List<Long>) {
        viewModelScope.launch {
            val listToBackup = mutableListOf<ShortcutEntity>()
            for (id in ids) {
                repository.getShortcutById(id)?.let { listToBackup.add(it) }
                repository.deleteShortcut(id)
            }
            lastDeletedShortcuts = listToBackup
            if (listToBackup.isNotEmpty()) {
                triggerUndoTimer("${listToBackup.size} shortcuts deleted")
            }
        }
    }

    fun undoLastDelete() {
        viewModelScope.launch {
            for (shortcut in lastDeletedShortcuts) {
                repository.insertShortcut(shortcut)
            }
            lastDeletedShortcuts = emptyList()
            dismissUndo()
        }
    }

    fun exportShortcuts(onExportComplete: (String) -> Unit) {
        viewModelScope.launch {
            val list = shortcuts.value
            try {
                val json = shortcutListAdapter.toJson(list)
                onExportComplete(json)
            } catch (e: Exception) {
                e.printStackTrace()
                onExportComplete("")
            }
        }
    }

    fun importShortcuts(json: String, onImportComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val importedList = shortcutListAdapter.fromJson(json)
                if (!importedList.isNullOrEmpty()) {
                    for (shortcut in importedList) {
                        repository.insertShortcut(shortcut)
                    }
                    onImportComplete(true, "Successfully restored ${importedList.size} shortcuts!")
                } else {
                    onImportComplete(false, "Invalid backup data: empty list")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                onImportComplete(false, "Import failed: ${e.localizedMessage}")
            }
        }
    }

    fun runShortcut(shortcut: ShortcutEntity) {
        viewModelScope.launch {
            _executingShortcuts.value = _executingShortcuts.value + shortcut.id
            executor.executeShortcut(shortcut)
            kotlinx.coroutines.delay(1200)
            _executingShortcuts.value = _executingShortcuts.value - shortcut.id
        }
    }

    fun runShortcutById(id: Long, onStart: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.getShortcutById(id)?.let { shortcut ->
                onStart(shortcut.name)
                runShortcut(shortcut)
            }
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }
}
