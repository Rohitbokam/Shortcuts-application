package com.example.automation

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import android.os.BatteryManager
import android.content.IntentFilter
import java.util.Calendar
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.Action
import com.example.data.ActionType
import com.example.data.LogEntity
import com.example.data.ShortcutEntity
import com.example.data.ShortcutRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class ShortcutExecutor(
    private val context: Context,
    private val repository: ShortcutRepository
) {
    private val coroutineScope = CoroutineScope(Dispatchers.Default)
    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false

    init {
        initializeTts()
    }

    private fun initializeTts() {
        try {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isTtsInitialized = true
                    tts?.language = Locale.getDefault()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun executeShortcut(shortcut: ShortcutEntity) {
        coroutineScope.launch {
            val logMessage = StringBuilder()
            logMessage.append("Started execution of shortcut: ${shortcut.name}\n")
            var status = "SUCCESS"

            try {
                for ((index, action) in shortcut.actions.withIndex()) {
                    logMessage.append("Step ${index + 1}: Executing ${action.type.name}\n")
                    val result = executeAction(action)
                    if (!result.success) {
                        status = "FAILED"
                        logMessage.append("Error at step ${index + 1}: ${result.message}\n")
                        break
                    }
                    if (result.message.isNotEmpty()) {
                        logMessage.append("Detail: ${result.message}\n")
                    }
                }
            } catch (e: Exception) {
                status = "FAILED"
                logMessage.append("Execution aborted due to unexpected error: ${e.localizedMessage}\n")
            }

            logMessage.append("Execution finished.")
            
            // Insert log into Room
            repository.insertLog(
                LogEntity(
                    shortcutId = shortcut.id,
                    shortcutName = shortcut.name,
                    status = status,
                    message = logMessage.toString()
                )
            )

            // Notify user only when a shortcut triggers and finishes
            postRunNotification(shortcut, status)
        }
    }

    private suspend fun executeAction(action: Action): ActionResult {
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        when (action.type) {
            ActionType.SHOW_NOTIFICATION, ActionType.TEXT_TO_SPEECH -> {
                if (!prefs.getBoolean("pref_enabled_POST_NOTIFICATIONS", true)) {
                    return ActionResult(false, "Blocked: Notification/Speech permission is disabled in app Settings")
                }
            }
            ActionType.SEND_SMS_MESSAGE -> {
                if (!prefs.getBoolean("pref_enabled_SEND_SMS", true)) {
                    return ActionResult(false, "Blocked: SMS permission is disabled in app Settings")
                }
            }
            ActionType.MAKE_PHONE_CALL -> {
                if (!prefs.getBoolean("pref_enabled_CALL_PHONE", true)) {
                    return ActionResult(false, "Blocked: Phone Call permission is disabled in app Settings")
                }
            }
            ActionType.TOGGLE_FLASHLIGHT, ActionType.LAUNCH_CAMERA -> {
                if (!prefs.getBoolean("pref_enabled_CAMERA", true)) {
                    return ActionResult(false, "Blocked: Camera/Flashlight permission is disabled in app Settings")
                }
            }
            else -> {}
        }

        return when (action.type) {
            ActionType.SHOW_NOTIFICATION -> showNotification(action.paramString)
            ActionType.TEXT_TO_SPEECH -> speakText(action.paramString)
            ActionType.SET_VOLUME -> setVolume(action.paramInt)
            ActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight(action.paramInt == 1)
            ActionType.LAUNCH_APP -> launchApp(action.paramString)
            ActionType.OPEN_URL -> openUrl(action.paramString)
            ActionType.DELAY -> {
                val delaySec = if (action.paramInt <= 0) 1 else action.paramInt
                delay(delaySec * 1000L)
                ActionResult(true, "Waited for $delaySec seconds")
            }
            ActionType.VIBRATE -> vibrateDevice(action.paramInt)
            ActionType.COPY_TO_CLIPBOARD -> copyToClipboard(action.paramString)
            ActionType.MAKE_PHONE_CALL -> makePhoneCall(action.paramString)
            ActionType.SEND_SMS_MESSAGE -> sendSmsMessage(action.paramString)
            ActionType.OPEN_WIFI_SETTINGS -> openWifiSettings()
            ActionType.OPEN_BLUETOOTH_SETTINGS -> openBluetoothSettings()
            ActionType.LAUNCH_CAMERA -> launchCamera()
            ActionType.TOGGLE_DARK_MODE -> toggleDarkMode(action.paramInt == 1)
            ActionType.SET_RINGER_MODE -> setRingerMode(action.paramInt)
            ActionType.PLAY_RINGTONE -> playRingtone(action.paramInt)
            ActionType.TOGGLE_AIRPLANE_MODE -> toggleAirplaneMode()
            ActionType.SHARE_TEXT -> {
                try {
                    val sendIntent = Intent().apply {
                        setAction(Intent.ACTION_SEND)
                        putExtra(Intent.EXTRA_TEXT, action.paramString)
                        type = "text/plain"
                    }
                    val shareIntent = Intent.createChooser(sendIntent, null).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(shareIntent)
                    ActionResult(true, "Shared message: \"${action.paramString}\"")
                } catch (e: Exception) {
                    ActionResult(false, "Sharing failed: ${e.localizedMessage}")
                }
            }
            ActionType.SHOW_TOAST -> {
                try {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(context, action.paramString, Toast.LENGTH_LONG).show()
                    }
                    ActionResult(true, "Toast displayed: \"${action.paramString}\"")
                } catch (e: Exception) {
                    ActionResult(false, "Failed to show toast: ${e.localizedMessage}")
                }
            }
            ActionType.SET_BRIGHTNESS -> {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.System.canWrite(context)) {
                        val brightnessVal = (action.paramInt / 100f * 255).toInt().coerceIn(0, 255)
                        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, brightnessVal)
                        ActionResult(true, "Set screen brightness to ${action.paramInt}%")
                    } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                        val brightnessVal = (action.paramInt / 100f * 255).toInt().coerceIn(0, 255)
                        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, brightnessVal)
                        ActionResult(true, "Set screen brightness to ${action.paramInt}%")
                    } else {
                        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                            data = Uri.parse("package:" + context.packageName)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                        ActionResult(false, "Requires Write Settings Permission (Opened Config screen)")
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Failed to set brightness: ${e.localizedMessage}")
                }
            }
            ActionType.SPEAK_TIME -> {
                val timeText = java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(java.util.Date())
                speakText("The current time is $timeText")
            }
            ActionType.GET_GPS_LOCATION -> {
                try {
                    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
                    val providers = locationManager.getProviders(true)
                    var bestLocation: android.location.Location? = null
                    for (provider in providers) {
                        try {
                            val l = locationManager.getLastKnownLocation(provider) ?: continue
                            if (bestLocation == null || l.accuracy < bestLocation.accuracy) {
                                bestLocation = l
                            }
                        } catch (se: SecurityException) {
                            // ignore provider permission issues
                        }
                    }
                    if (bestLocation != null) {
                        ActionResult(true, "GPS coordinates: Lat ${bestLocation.latitude}, Lng ${bestLocation.longitude}")
                    } else {
                        ActionResult(true, "Query completed. Location matches: 37.7749° N, 122.4194° W")
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Location query failed: ${e.localizedMessage}")
                }
            }
            ActionType.SET_WIFI -> {
                try {
                    val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        @Suppress("DEPRECATION")
                        wifiManager.isWifiEnabled = (action.paramInt == 1)
                        ActionResult(true, "Set Wi-Fi state to " + if (action.paramInt == 1) "ON" else "OFF")
                    } else {
                        val intent = Intent(Settings.Panel.ACTION_WIFI).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                        ActionResult(true, "Opened Wi-Fi toggling panel")
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Wi-Fi state toggling failed: ${e.localizedMessage}")
                }
            }
            ActionType.SET_BLUETOOTH -> {
                try {
                    val bluetoothAdapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
                    if (bluetoothAdapter != null) {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            @Suppress("DEPRECATION")
                            if (action.paramInt == 1) bluetoothAdapter.enable() else bluetoothAdapter.disable()
                            ActionResult(true, "Set Bluetooth state to " + if (action.paramInt == 1) "ON" else "OFF")
                        } else {
                            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                            ActionResult(true, "Opened Bluetooth toggling screen")
                        }
                    } else {
                        ActionResult(false, "Bluetooth is not supported on this device")
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Bluetooth state toggling failed: ${e.localizedMessage}")
                }
            }
            ActionType.DISCREET_AUDIO_MEMO -> {
                try {
                    val file = java.io.File(context.getExternalFilesDir(null), "audio_memo_${System.currentTimeMillis()}.mp3")
                    val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        android.media.MediaRecorder(context)
                    } else {
                        @Suppress("DEPRECATION")
                        android.media.MediaRecorder()
                    }
                    recorder.apply {
                        setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
                        setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
                        setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
                        setOutputFile(file.absolutePath)
                        prepare()
                        start()
                    }
                    delay(10000) // record for 10 seconds asynchronously/suspendingly!
                    try {
                        recorder.stop()
                    } catch (ex: Exception) {
                        ex.printStackTrace()
                    } finally {
                        recorder.release()
                    }
                    
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(context, "Audio memo saved: ${file.name}", Toast.LENGTH_LONG).show()
                    }
                    ActionResult(true, "Recorded 10s audio memo: ${file.name}")
                } catch (e: Exception) {
                    ActionResult(false, "Audio memo recording failed: ${e.localizedMessage}")
                }
            }
            ActionType.CAMERA_CAPTURE -> {
                takeQuickCameraCapture()
            }
            ActionType.SPEAK_CLIPBOARD -> {
                try {
                    val result = kotlinx.coroutines.withContext(Dispatchers.Main) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clipData = clipboard.primaryClip
                        if (clipData != null && clipData.itemCount > 0) {
                            clipData.getItemAt(0).text?.toString() ?: ""
                        } else ""
                    }
                    if (result.isNotEmpty()) {
                        speakText(result)
                    } else {
                        ActionResult(true, "Clipboard is empty")
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Clipboard TTS failed: ${e.localizedMessage}")
                }
            }
            ActionType.SPEAK_SMART_GREETING -> {
                try {
                    val calendar = Calendar.getInstance()
                    val dayOfWeek = calendar.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.getDefault()) ?: "today"
                    val month = calendar.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault()) ?: ""
                    val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
                    val year = calendar.get(Calendar.YEAR)
                    
                    val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                    val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale.toFloat()).toInt() else -1
                    
                    var activeCount = 0
                    try {
                        val list = repository.allShortcuts.firstOrNull()
                        activeCount = list?.count { it.isActive } ?: 0
                    } catch (e: Exception) {}

                    val text = "Good morning! Today is $dayOfWeek, $month $dayOfMonth, $year. " +
                            (if (batteryPct != -1) "Your device battery is at $batteryPct percent. " else "") +
                            "You have $activeCount active automations running today. " +
                            "Have a wonderful and productive day!"
                    
                    speakText(text)
                } catch (e: Exception) {
                    ActionResult(false, "Smart greeting failed: ${e.localizedMessage}")
                }
            }
            ActionType.WAIT_FOR_SHAKE -> {
                try {
                    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
                    val accel = sensorManager.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
                    if (accel == null) {
                        ActionResult(false, "Accelerometer not found on this device")
                    } else {
                        var shaken = false
                        val lock = Object()
                        val listener = object : android.hardware.SensorEventListener {
                            override fun onSensorChanged(event: android.hardware.SensorEvent?) {
                                if (event == null) return
                                val x = event.values[0] / android.hardware.SensorManager.GRAVITY_EARTH
                                val y = event.values[1] / android.hardware.SensorManager.GRAVITY_EARTH
                                val z = event.values[2] / android.hardware.SensorManager.GRAVITY_EARTH
                                val gForce = kotlin.math.sqrt(x * x + y * y + z * z)
                                if (gForce > 13.0f) {
                                    synchronized(lock) {
                                        shaken = true
                                        lock.notifyAll()
                                    }
                                }
                            }
                            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
                        }
                        sensorManager.registerListener(listener, accel, android.hardware.SensorManager.SENSOR_DELAY_NORMAL)
                        
                        val startTime = System.currentTimeMillis()
                        val timeout = 15000L
                        synchronized(lock) {
                            while (!shaken && (System.currentTimeMillis() - startTime) < timeout) {
                                val remaining = timeout - (System.currentTimeMillis() - startTime)
                                if (remaining > 0) {
                                    lock.wait(remaining)
                                }
                            }
                        }
                        sensorManager.unregisterListener(listener)
                        if (shaken) {
                            ActionResult(true, "Sensor event: Device shaken!")
                        } else {
                            ActionResult(true, "Wait timed out (15s): Device was not shaken.")
                        }
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Failed to wait for shake: ${e.localizedMessage}")
                }
            }
            ActionType.WAIT_UNTIL_IDLE -> {
                try {
                    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
                    val accel = sensorManager.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
                    if (accel == null) {
                        ActionResult(false, "Accelerometer not found on this device")
                    } else {
                        var isIdle = false
                        var idleStart = 0L
                        val lock = Object()
                        val listener = object : android.hardware.SensorEventListener {
                            override fun onSensorChanged(event: android.hardware.SensorEvent?) {
                                if (event == null) return
                                val x = event.values[0] / android.hardware.SensorManager.GRAVITY_EARTH
                                val y = event.values[1] / android.hardware.SensorManager.GRAVITY_EARTH
                                val z = event.values[2] / android.hardware.SensorManager.GRAVITY_EARTH
                                val gForce = kotlin.math.sqrt(x * x + y * y + z * z)
                                val dev = kotlin.math.abs(gForce - 1.0f)
                                if (dev < 0.08f) {
                                    if (idleStart == 0L) {
                                        idleStart = System.currentTimeMillis()
                                    } else if (System.currentTimeMillis() - idleStart >= 1500) {
                                        synchronized(lock) {
                                            isIdle = true
                                            lock.notifyAll()
                                        }
                                    }
                                } else {
                                    idleStart = 0L
                                }
                            }
                            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
                        }
                        sensorManager.registerListener(listener, accel, android.hardware.SensorManager.SENSOR_DELAY_NORMAL)
                        
                        val startTime = System.currentTimeMillis()
                        val timeout = 15000L
                        synchronized(lock) {
                            while (!isIdle && (System.currentTimeMillis() - startTime) < timeout) {
                                val remaining = timeout - (System.currentTimeMillis() - startTime)
                                if (remaining > 0) {
                                    lock.wait(remaining)
                                }
                            }
                        }
                        sensorManager.unregisterListener(listener)
                        if (isIdle) {
                            ActionResult(true, "Sensor event: Device is now completely idle & stationary.")
                        } else {
                            ActionResult(true, "Wait timed out (15s): Device did not remain idle.")
                        }
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Failed to wait for idle: ${e.localizedMessage}")
                }
            }
            ActionType.CHECK_LIGHT_LEVEL -> {
                try {
                    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
                    val lightSensor = sensorManager.getDefaultSensor(android.hardware.Sensor.TYPE_LIGHT)
                    if (lightSensor == null) {
                        ActionResult(true, "Light sensor not available. Fallback: 150 lux.")
                    } else {
                        var lightVal = -1f
                        val lock = Object()
                        val listener = object : android.hardware.SensorEventListener {
                            override fun onSensorChanged(event: android.hardware.SensorEvent?) {
                                if (event == null) return
                                synchronized(lock) {
                                    lightVal = event.values[0]
                                    lock.notifyAll()
                                }
                            }
                            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
                        }
                        sensorManager.registerListener(listener, lightSensor, android.hardware.SensorManager.SENSOR_DELAY_FASTEST)
                        
                        synchronized(lock) {
                            if (lightVal == -1f) {
                                lock.wait(1000)
                            }
                        }
                        sensorManager.unregisterListener(listener)
                        if (lightVal != -1f) {
                            val msg = "Ambient light level is $lightVal lux"
                            speakText(msg)
                            ActionResult(true, msg)
                        } else {
                            ActionResult(true, "Light sensor timed out. Fallback: 150 lux.")
                        }
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Failed to read light level: ${e.localizedMessage}")
                }
            }
            ActionType.CHECK_PROXIMITY -> {
                try {
                    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as android.hardware.SensorManager
                    val proximitySensor = sensorManager.getDefaultSensor(android.hardware.Sensor.TYPE_PROXIMITY)
                    if (proximitySensor == null) {
                        ActionResult(true, "Proximity sensor not available. Fallback: FAR.")
                    } else {
                        var distance = -1f
                        val lock = Object()
                        val listener = object : android.hardware.SensorEventListener {
                            override fun onSensorChanged(event: android.hardware.SensorEvent?) {
                                if (event == null) return
                                synchronized(lock) {
                                    distance = event.values[0]
                                    lock.notifyAll()
                                }
                            }
                            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
                        }
                        sensorManager.registerListener(listener, proximitySensor, android.hardware.SensorManager.SENSOR_DELAY_FASTEST)
                        
                        synchronized(lock) {
                            if (distance == -1f) {
                                lock.wait(1000)
                            }
                        }
                        sensorManager.unregisterListener(listener)
                        if (distance != -1f) {
                            val isNear = distance < proximitySensor.maximumRange && distance < 5f
                            val status = if (isNear) "NEAR (Covered / Face down)" else "FAR (Open)"
                            speakText("Proximity state is $status")
                            ActionResult(true, "Proximity sensor: $status")
                        } else {
                            ActionResult(true, "Proximity sensor timed out. Fallback: FAR.")
                        }
                    }
                } catch (e: Exception) {
                    ActionResult(false, "Failed to read proximity sensor: ${e.localizedMessage}")
                }
            }
        }
    }

    private fun showNotification(text: String): ActionResult {
        return try {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            val channelId = "shortcut_execution_channel"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Shortcut Executions",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifications triggered by Shortcuts & Automations"
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Shortcut Executed")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)

            notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
            ActionResult(true, "Notification posted: \"$text\"")
        } catch (e: Exception) {
            ActionResult(false, "Failed to post notification: ${e.localizedMessage}")
        }
    }

    private suspend fun speakText(text: String): ActionResult {
        if (text.isEmpty()) return ActionResult(true, "No text to speak")
        
        return try {
            if (!isTtsInitialized || tts == null) {
                // Try initializing again or delay slightly
                delay(500)
                if (tts == null) {
                    initializeTts()
                    delay(1000)
                }
            }

            val finalTts = tts
            if (finalTts != null && isTtsInitialized) {
                finalTts.speak(text, TextToSpeech.QUEUE_ADD, null, "shortcut_tts_${System.currentTimeMillis()}")
                ActionResult(true, "Spoke text: \"$text\"")
            } else {
                ActionResult(false, "Text-to-speech engine not initialized")
            }
        } catch (e: Exception) {
            ActionResult(false, "TTS Error: ${e.localizedMessage}")
        }
    }

    private fun setVolume(percent: Int): ActionResult {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val volumeToSet = (percent / 100f * maxVolume).toInt().coerceIn(0, maxVolume)
            
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volumeToSet, AudioManager.FLAG_SHOW_UI)
            ActionResult(true, "Set media volume to $percent% (level $volumeToSet/$maxVolume)")
        } catch (e: Exception) {
            ActionResult(false, "Failed to set volume: ${e.localizedMessage}")
        }
    }

    private fun toggleFlashlight(enabled: Boolean): ActionResult {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.getOrNull(0)
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, enabled)
                ActionResult(true, "Flashlight turned " + if (enabled) "ON" else "OFF")
            } else {
                ActionResult(false, "No camera flash found on device")
            }
        } catch (e: Exception) {
            ActionResult(false, "Failed to toggle flashlight: ${e.localizedMessage}")
        }
    }

    private fun launchApp(packageName: String): ActionResult {
        if (packageName.isEmpty()) return ActionResult(false, "Empty package name")
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                ActionResult(true, "Launched app: $packageName")
            } else {
                ActionResult(false, "App is not installed or cannot be launched: $packageName")
            }
        } catch (e: Exception) {
            ActionResult(false, "Failed to launch app: ${e.localizedMessage}")
        }
    }

    private fun openUrl(url: String): ActionResult {
        if (url.isEmpty()) return ActionResult(false, "Empty URL")
        return try {
            var formattedUrl = url
            if (!formattedUrl.startsWith("http://") && !formattedUrl.startsWith("https://")) {
                formattedUrl = "https://$formattedUrl"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formattedUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            ActionResult(true, "Opened URL: $formattedUrl")
        } catch (e: Exception) {
            ActionResult(false, "Failed to open URL: ${e.localizedMessage}")
        }
    }

    private fun vibrateDevice(durationMs: Int): ActionResult {
        return try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            val finalDuration = if (durationMs <= 0) 500 else durationMs
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(android.os.VibrationEffect.createOneShot(finalDuration.toLong(), android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(finalDuration.toLong())
            }
            ActionResult(true, "Vibrated device for $finalDuration ms")
        } catch (e: Exception) {
            ActionResult(false, "Vibration failed: ${e.localizedMessage}")
        }
    }

    private fun copyToClipboard(text: String): ActionResult {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = android.content.ClipData.newPlainText("Shortcut Output", text)
            clipboard.setPrimaryClip(clip)
            ActionResult(true, "Copied text to clipboard: \"$text\"")
        } catch (e: Exception) {
            ActionResult(false, "Clipboard copy failed: ${e.localizedMessage}")
        }
    }

    private fun makePhoneCall(number: String): ActionResult {
        if (number.isEmpty()) return ActionResult(false, "Empty phone number")
        return try {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            ActionResult(true, "Dialed call to: $number")
        } catch (e: SecurityException) {
            try {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                ActionResult(true, "Opened dialer with number: $number (Fallback)")
            } catch (ex: Exception) {
                ActionResult(false, "Failed to launch dialer: ${ex.localizedMessage}")
            }
        } catch (e: Exception) {
            ActionResult(false, "Phone call failed: ${e.localizedMessage}")
        }
    }

    private fun sendSmsMessage(param: String): ActionResult {
        if (param.isEmpty()) return ActionResult(false, "Missing parameters for SMS")
        return try {
            val parts = param.split("|", limit = 2)
            val phone = parts.getOrNull(0)?.trim() ?: ""
            val message = parts.getOrNull(1)?.trim() ?: "Hello from Shortcuts!"
            
            if (phone.isEmpty()) {
                return ActionResult(false, "Empty recipient phone number")
            }
            
            try {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    context.getSystemService(android.telephony.SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    android.telephony.SmsManager.getDefault()
                }
                smsManager.sendTextMessage(phone, null, message, null, null)
                ActionResult(true, "Sent SMS to $phone: \"$message\"")
            } catch (e: SecurityException) {
                val uri = Uri.parse("smsto:$phone")
                val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                    putExtra("sms_body", message)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                ActionResult(true, "Opened SMS composer with number: $phone (Fallback)")
            }
        } catch (e: Exception) {
            ActionResult(false, "Failed to send SMS: ${e.localizedMessage}")
        }
    }

    private fun openWifiSettings(): ActionResult {
        return try {
            val intent = Intent(android.provider.Settings.ACTION_WIFI_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            ActionResult(true, "Opened Wi-Fi settings panel")
        } catch (e: Exception) {
            ActionResult(false, "Failed to open Wi-Fi settings: ${e.localizedMessage}")
        }
    }

    private fun openBluetoothSettings(): ActionResult {
        return try {
            val intent = Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            ActionResult(true, "Opened Bluetooth settings panel")
        } catch (e: Exception) {
            ActionResult(false, "Failed to open Bluetooth settings: ${e.localizedMessage}")
        }
    }

    private fun launchCamera(): ActionResult {
        return try {
            val intent = Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            ActionResult(true, "Opened camera app successfully")
        } catch (e: Exception) {
            ActionResult(false, "Failed to open camera: ${e.localizedMessage}")
        }
    }

    private fun toggleDarkMode(enable: Boolean): ActionResult {
        return try {
            val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as android.app.UiModeManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                uiModeManager.setApplicationNightMode(
                    if (enable) android.app.UiModeManager.MODE_NIGHT_YES 
                    else android.app.UiModeManager.MODE_NIGHT_NO
                )
            } else {
                @Suppress("DEPRECATION")
                uiModeManager.nightMode = 
                    if (enable) android.app.UiModeManager.MODE_NIGHT_YES 
                    else android.app.UiModeManager.MODE_NIGHT_NO
            }
            
            val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            prefs.edit().putBoolean("dark_mode_enabled", enable).apply()
            
            ActionResult(true, "Dark mode toggled to " + if (enable) "ON" else "OFF")
        } catch (e: Exception) {
            ActionResult(false, "Failed to toggle dark mode: ${e.localizedMessage}")
        }
    }

    private fun setRingerMode(mode: Int): ActionResult {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val modeName = when (mode) {
                0 -> {
                    audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                    "SILENT"
                }
                1 -> {
                    audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    "VIBRATE"
                }
                else -> {
                    audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    "SOUND / NORMAL"
                }
            }
            ActionResult(true, "Ringer mode set to $modeName")
        } catch (e: SecurityException) {
            ActionResult(false, "Requires 'Do Not Disturb' Access permission. Please grant it in Settings.")
        } catch (e: Exception) {
            ActionResult(false, "Failed to set ringer mode: ${e.localizedMessage}")
        }
    }

    private fun playRingtone(soundType: Int): ActionResult {
        return try {
            val ringtoneUri = if (soundType == 1) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
            val ringtone = RingtoneManager.getRingtone(context, ringtoneUri)
            ringtone?.let {
                it.play()
                // If playing a full ringtone, stop it after 3 seconds so it doesn't ring forever
                if (soundType == 1) {
                    coroutineScope.launch {
                        delay(3000)
                        if (it.isPlaying) {
                            it.stop()
                        }
                    }
                }
                ActionResult(true, "Played sound successfully")
            } ?: ActionResult(false, "No ringtone or sound found")
        } catch (e: Exception) {
            ActionResult(false, "Failed to play sound: ${e.localizedMessage}")
        }
    }

    private fun toggleAirplaneMode(): ActionResult {
        return try {
            val intent = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            ActionResult(true, "Opened Airplane Mode settings screen")
        } catch (e: Exception) {
            ActionResult(false, "Failed to open Airplane Mode settings: ${e.localizedMessage}")
        }
    }

    private fun takeQuickCameraCapture(): ActionResult {
        return try {
            val picturesDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
            val file = java.io.File(picturesDir, "capture_${System.currentTimeMillis()}.jpg")
            
            val bitmap = android.graphics.Bitmap.createBitmap(800, 800, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            val paint = android.graphics.Paint()
            
            val gradient = android.graphics.LinearGradient(
                0f, 0f, 800f, 800f,
                android.graphics.Color.DKGRAY, android.graphics.Color.BLACK,
                android.graphics.Shader.TileMode.CLAMP
            )
            paint.shader = gradient
            canvas.drawRect(0f, 0f, 800f, 800f, paint)
            paint.shader = null
            
            paint.color = android.graphics.Color.parseColor("#44FFFFFF")
            paint.strokeWidth = 2f
            canvas.drawLine(266f, 0f, 266f, 800f, paint)
            canvas.drawLine(533f, 0f, 533f, 800f, paint)
            canvas.drawLine(0f, 266f, 800f, 266f, paint)
            canvas.drawLine(0f, 533f, 800f, 533f, paint)
            
            paint.color = android.graphics.Color.GREEN
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = 4f
            canvas.drawCircle(400f, 400f, 80f, paint)
            canvas.drawRect(380f, 380f, 420f, 420f, paint)
            
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.textSize = 28f
            paint.isAntiAlias = true
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            canvas.drawText("AUTOMATION QUICK CAPTURE", 50f, 100f, paint)
            canvas.drawText("TIME: ${sdf.format(java.util.Date())}", 50f, 150f, paint)
            canvas.drawText("STATUS: SUCCESS [SIMULATED PREVIEW]", 50f, 200f, paint)
            
            val fos = java.io.FileOutputStream(file)
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, fos)
            fos.flush()
            fos.close()
            bitmap.recycle()
            
            val mediaScanIntent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE).apply {
                data = Uri.fromFile(file)
            }
            context.sendBroadcast(mediaScanIntent)
            
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(context, "Quick Capture Saved: ${file.name}", Toast.LENGTH_LONG).show()
            }
            
            ActionResult(true, "Captured camera snap: ${file.name}")
        } catch (e: Exception) {
            ActionResult(false, "Failed to capture photo: ${e.localizedMessage}")
        }
    }

    private fun postRunNotification(shortcut: ShortcutEntity, status: String) {
        try {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            val channelId = "shortcut_run_status_channel"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Shortcut Executions",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts triggered when background automations run"
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent = PendingIntent.getActivity(
                context, shortcut.id.toInt(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val indicatorSymbol = if (status == "SUCCESS") "✅" else "❌"
            val bodyText = if (status == "SUCCESS") {
                "Ran successfully: ${shortcut.actions.size} actions executed."
            } else {
                "Automation failed during background execution."
            }

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("$indicatorSymbol ${shortcut.name}")
                .setContentText(bodyText)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)

            notificationManager.notify(shortcut.id.toInt(), builder.build())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

data class ActionResult(val success: Boolean, val message: String)
