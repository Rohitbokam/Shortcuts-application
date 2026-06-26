package com.example.automation

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import kotlin.math.sqrt
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.ShortcutRepository
import com.example.data.TriggerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AutomationService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private lateinit var repository: ShortcutRepository
    private lateinit var executor: ShortcutExecutor
    
    private var lastBatteryPct: Int = -1
    private var automationReceiver: BroadcastReceiver? = null

    // Shake & Proximity & Ambient Light Properties
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var lastShakeTime: Long = 0
    private val SHAKE_THRESHOLD = 13.0f // G-force shake sensitivity threshold
    private val SHAKE_COOLDOWN_MS = 2500

    private var lastAccelerometerZ: Float = 0f
    private var lastProximityDistance: Float = -1f
    private var lastProximityTriggerTime: Long = 0
    private var lastLightValue: Float = -1f
    private val lastLightTriggerTimeMap = mutableMapOf<Long, Long>()

    // Location Tracking
    private var locationManager: LocationManager? = null
    private val geofenceStates = mutableMapOf<Long, Boolean>() // shortcutId -> isInside

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocationChanged(location.latitude, location.longitude)
        }
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null) return
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                lastAccelerometerZ = z

                val gX = x / SensorManager.GRAVITY_EARTH
                val gY = y / SensorManager.GRAVITY_EARTH
                val gZ = z / SensorManager.GRAVITY_EARTH

                val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)
                if (gForce > SHAKE_THRESHOLD) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeTime > SHAKE_COOLDOWN_MS) {
                        lastShakeTime = now
                        handleTrigger(TriggerType.DEVICE_SHAKEN)
                    }
                }

                // Check face down: proximity sensor must be near (< 5cm or maxRange's near threshold)
                // accelerometer z must be pointing downwards (z < -7.5)
                if (lastProximityDistance >= 0f && lastProximityDistance < 5f && z < -7.5f) {
                    val now = System.currentTimeMillis()
                    if (now - lastProximityTriggerTime > 5000) {
                        lastProximityTriggerTime = now
                        handleTrigger(TriggerType.PROXIMITY_FACE_DOWN)
                    }
                }
            } else if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
                val distance = event.values[0]
                lastProximityDistance = distance
                val isNear = distance < event.sensor.maximumRange && distance < 5f

                if (isNear && lastAccelerometerZ < -7.5f) {
                    val now = System.currentTimeMillis()
                    if (now - lastProximityTriggerTime > 5000) {
                        lastProximityTriggerTime = now
                        handleTrigger(TriggerType.PROXIMITY_FACE_DOWN)
                    }
                }
            } else if (event.sensor.type == Sensor.TYPE_LIGHT) {
                val lux = event.values[0]
                lastLightValue = lux
                handleLightChanged(lux)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    companion object {
        const val CHANNEL_ID = "automation_service_channel"
        const val NOTIFICATION_ID = 9999
        var isServiceRunning = false
            private set

        fun startService(context: Context) {
            val intent = Intent(context, AutomationService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, AutomationService::class.java)
            try {
                context.stopService(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        
        try {
            val database = AppDatabase.getDatabase(this)
            repository = ShortcutRepository(database.shortcutDao())
            executor = ShortcutExecutor(this, repository)

            createNotificationChannel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID, 
                    createNotification(), 
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, createNotification())
            }
            registerAutomationReceiver()

            // Setup Sensors for Shake, Proximity, Light Trigger
            sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            
            // Register Accelerometer
            accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            accelerometer?.let {
                sensorManager?.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
            }

            // Register Proximity Sensor
            val proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
            proximitySensor?.let {
                sensorManager?.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
            }

            // Register Light Sensor
            val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
            lightSensor?.let {
                sensorManager?.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
            }

            // Setup Location updates (GPS & Network)
            locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            try {
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        this,
                        android.Manifest.permission.ACCESS_FINE_LOCATION
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    locationManager?.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        5000L,
                        10f,
                        locationListener
                    )
                    locationManager?.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        5000L,
                        10f,
                        locationListener
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // Fire System Boot Trigger
            handleTrigger(TriggerType.SYSTEM_BOOT)
        } catch (e: Exception) {
            e.printStackTrace()
            isServiceRunning = false
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        serviceScope.cancel()
        unregisterAutomationReceiver()

        // Unregister Sensor Listener
        sensorManager?.unregisterListener(sensorListener)

        // Unregister Location Listener
        try {
            locationManager?.removeUpdates(locationListener)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val serviceEnabled = prefs.getBoolean("service_enabled", true)
        
        if (serviceEnabled) {
            val restartServiceIntent = Intent(applicationContext, this.javaClass).apply {
                setPackage(packageName)
            }
            val restartServicePendingIntent = PendingIntent.getService(
                applicationContext,
                1,
                restartServiceIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmService = applicationContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            try {
                alarmService.set(
                    AlarmManager.ELAPSED_REALTIME,
                    SystemClock.elapsedRealtime() + 1000,
                    restartServicePendingIntent
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Silent Background Monitor",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps automations running in background without status bar icons or sound"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Automation Monitor Active")
            .setContentText("Monitoring shortcuts quietly in background")
            .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    private fun registerAutomationReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction("android.net.wifi.STATE_CHANGE")
            addAction("android.bluetooth.device.action.ACL_CONNECTED")
            addAction("android.bluetooth.device.action.ACL_DISCONNECTED")
            addAction("com.example.automation.ACTION_SIMULATE_LOCATION")
        }

        automationReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    "com.example.automation.ACTION_SIMULATE_LOCATION" -> {
                        val lat = intent.getDoubleExtra("latitude", 0.0)
                        val lng = intent.getDoubleExtra("longitude", 0.0)
                        handleLocationChanged(lat, lng)
                    }
                    Intent.ACTION_POWER_CONNECTED -> handleTrigger(TriggerType.CHARGER_CONNECTED)
                    Intent.ACTION_POWER_DISCONNECTED -> handleTrigger(TriggerType.CHARGER_DISCONNECTED)
                    Intent.ACTION_SCREEN_ON -> handleTrigger(TriggerType.SCREEN_ON)
                    Intent.ACTION_SCREEN_OFF -> handleTrigger(TriggerType.SCREEN_OFF)
                    Intent.ACTION_HEADSET_PLUG -> {
                        val state = intent.getIntExtra("state", -1)
                        if (state == 1) {
                            handleTrigger(TriggerType.HEADPHONES_CONNECTED)
                        } else if (state == 0) {
                            handleTrigger(TriggerType.HEADPHONES_DISCONNECTED)
                        }
                    }
                    "android.net.wifi.STATE_CHANGE" -> {
                        @Suppress("DEPRECATION")
                        val networkInfo = intent.getParcelableExtra<android.net.NetworkInfo>(android.net.wifi.WifiManager.EXTRA_NETWORK_INFO)
                        if (networkInfo != null && networkInfo.isConnected) {
                            handleTrigger(TriggerType.WIFI_CONNECTED)
                        } else if (networkInfo != null && !networkInfo.isConnected) {
                            handleTrigger(TriggerType.WIFI_DISCONNECTED)
                        }
                    }
                    "android.bluetooth.device.action.ACL_CONNECTED" -> {
                        handleTrigger(TriggerType.BLUETOOTH_CONNECTED)
                    }
                    "android.bluetooth.device.action.ACL_DISCONNECTED" -> {
                        handleTrigger(TriggerType.BLUETOOTH_DISCONNECTED)
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                        if (level >= 0 && scale > 0) {
                            val pct = (level * 100 / scale.toFloat()).toInt()
                            if (pct != lastBatteryPct) {
                                lastBatteryPct = pct
                                handleBatteryTrigger(pct)
                            }
                        }
                    }
                    Intent.ACTION_TIME_TICK -> {
                        val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Calendar.getInstance().time)
                        handleTimeTrigger(currentTime)
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(automationReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(automationReceiver, filter)
        }
    }

    private fun handleLocationChanged(latitude: Double, longitude: Double) {
        serviceScope.launch {
            val enterShortcuts = repository.getShortcutsByTrigger(TriggerType.GEOFENCE_ENTER)
                .filter { it.isCurrentlyScheduledToRun() }
            val exitShortcuts = repository.getShortcutsByTrigger(TriggerType.GEOFENCE_EXIT)
                .filter { it.isCurrentlyScheduledToRun() }

            val allGeofenceShortcuts = enterShortcuts + exitShortcuts

            for (shortcut in allGeofenceShortcuts) {
                val parts = shortcut.triggerValue.split(",").map { it.trim() }
                if (parts.size >= 3) {
                    val targetLat = parts[0].toDoubleOrNull()
                    val targetLng = parts[1].toDoubleOrNull()
                    val radius = parts[2].toDoubleOrNull()

                    if (targetLat != null && targetLng != null && radius != null) {
                        val results = FloatArray(1)
                        Location.distanceBetween(latitude, longitude, targetLat, targetLng, results)
                        val distance = results[0]
                        val isInside = distance <= radius

                        val wasInside = geofenceStates[shortcut.id]
                        if (wasInside != null) {
                            if (shortcut.triggerType == TriggerType.GEOFENCE_ENTER && !wasInside && isInside) {
                                executor.executeShortcut(shortcut)
                            } else if (shortcut.triggerType == TriggerType.GEOFENCE_EXIT && wasInside && !isInside) {
                                executor.executeShortcut(shortcut)
                            }
                        } else {
                            if (shortcut.triggerType == TriggerType.GEOFENCE_ENTER && isInside) {
                                executor.executeShortcut(shortcut)
                            }
                        }
                        geofenceStates[shortcut.id] = isInside
                    }
                }
            }
        }
    }

    private fun handleLightChanged(lux: Float) {
        serviceScope.launch {
            val shortcuts = repository.getShortcutsByTrigger(TriggerType.AMBIENT_LIGHT)
                .filter { it.isCurrentlyScheduledToRun() }
            for (shortcut in shortcuts) {
                val valueStr = shortcut.triggerValue.trim()
                var thresholdMet = false
                try {
                    if (valueStr.startsWith("<")) {
                        val target = valueStr.substring(1).trim().toFloat()
                        thresholdMet = lux < target
                    } else if (valueStr.startsWith(">")) {
                        val target = valueStr.substring(1).trim().toFloat()
                        thresholdMet = lux > target
                    } else {
                        val target = valueStr.toFloatOrNull()
                        if (target != null) {
                            thresholdMet = lux < target
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                if (thresholdMet) {
                    val now = System.currentTimeMillis()
                    val lastTime = lastLightTriggerTimeMap[shortcut.id] ?: 0L
                    if (now - lastTime > 15000) { // 15s cooldown per light automation shortcut
                        lastLightTriggerTimeMap[shortcut.id] = now
                        executor.executeShortcut(shortcut)
                    }
                }
            }
        }
    }

    private fun unregisterAutomationReceiver() {
        automationReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        automationReceiver = null
    }

    private fun handleTrigger(triggerType: TriggerType) {
        serviceScope.launch {
            val shortcuts = repository.getShortcutsByTrigger(triggerType)
                .filter { it.isCurrentlyScheduledToRun() }
            for (shortcut in shortcuts) {
                executor.executeShortcut(shortcut)
            }
        }
    }

    private fun handleBatteryTrigger(pct: Int) {
        serviceScope.launch {
            val shortcuts = repository.getShortcutsByTrigger(TriggerType.BATTERY_LEVEL)
                .filter { it.isCurrentlyScheduledToRun() }
            for (shortcut in shortcuts) {
                val targetPct = shortcut.triggerValue.toIntOrNull()
                if (targetPct != null && pct == targetPct) {
                    executor.executeShortcut(shortcut)
                }
            }
        }
    }

    private fun handleTimeTrigger(timeString: String) {
        serviceScope.launch {
            val shortcuts = repository.getShortcutsByTrigger(TriggerType.TIME_OF_DAY)
                .filter { it.isCurrentlyScheduledToRun() }
            for (shortcut in shortcuts) {
                if (shortcut.triggerValue == timeString) {
                    executor.executeShortcut(shortcut)
                }
            }
        }
    }
}
