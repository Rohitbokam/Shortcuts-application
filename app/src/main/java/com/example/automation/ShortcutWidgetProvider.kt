package com.example.automation

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.Toast
import com.example.R
import com.example.data.AppDatabase
import com.example.data.ShortcutRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ShortcutWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TRIGGER_SHORTCUT = "com.example.automation.ACTION_TRIGGER_SHORTCUT"
        const val ACTION_WIDGET_PINNED_CALLBACK = "com.example.automation.WIDGET_PINNED_CALLBACK"
        const val EXTRA_SHORTCUT_ID = "shortcut_id"

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            shortcutId: Long,
            shortcutName: String,
            iconName: String,
            colorHex: String
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            views.setTextViewText(R.id.widget_title, shortcutName)

            // Dynamic color parsed from Hex
            val color = try {
                Color.parseColor(colorHex)
            } catch (e: Exception) {
                Color.parseColor("#007AFF")
            }

            // Generate premium iOS style circular icon badge
            val iconSize = 96 // pixels
            val bitmap = android.graphics.Bitmap.createBitmap(iconSize, iconSize, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.color = color
            canvas.drawCircle(iconSize / 2f, iconSize / 2f, iconSize / 2f, paint)

            val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE
                this.textSize = 44f
                this.textAlign = android.graphics.Paint.Align.CENTER
                this.isFakeBoldText = true
            }

            val textToDraw = if (iconName.length <= 3) {
                iconName
            } else {
                iconName.substring(0, 1).uppercase()
            }

            val xPos = iconSize / 2f
            val yPos = (iconSize / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
            canvas.drawText(textToDraw, xPos, yPos, textPaint)

            views.setImageViewBitmap(R.id.widget_icon, bitmap)

            // Setup PendingIntent for Tap Action
            val intent = Intent(context, ShortcutWidgetProvider::class.java).apply {
                action = ACTION_TRIGGER_SHORTCUT
                putExtra(EXTRA_SHORTCUT_ID, shortcutId)
                // Unique request code prevents intent overriding
                putExtra("app_widget_id", appWidgetId)
            }
            
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_container, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
        val database = AppDatabase.getDatabase(context)
        val repository = ShortcutRepository(database.shortcutDao())

        CoroutineScope(Dispatchers.IO).launch {
            for (appWidgetId in appWidgetIds) {
                val shortcutId = prefs.getLong("widget_$appWidgetId", -1L)
                if (shortcutId != -1L) {
                    val shortcut = repository.getShortcutById(shortcutId)
                    if (shortcut != null) {
                        launch(Dispatchers.Main) {
                            updateAppWidget(
                                context,
                                appWidgetManager,
                                appWidgetId,
                                shortcut.id,
                                shortcut.name,
                                shortcut.iconName,
                                shortcut.colorHex
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TRIGGER_SHORTCUT) {
            val shortcutId = intent.getLongExtra(EXTRA_SHORTCUT_ID, -1L)
            if (shortcutId != -1L) {
                val database = AppDatabase.getDatabase(context)
                val repository = ShortcutRepository(database.shortcutDao())
                val executor = ShortcutExecutor(context, repository)

                CoroutineScope(Dispatchers.Default).launch {
                    val shortcut = repository.getShortcutById(shortcutId)
                    if (shortcut != null) {
                        launch(Dispatchers.Main) {
                            Toast.makeText(context, "Running: ${shortcut.name}", Toast.LENGTH_SHORT).show()
                        }
                        executor.executeShortcut(shortcut)
                    }
                }
            }
        } else if (intent.action == ACTION_WIDGET_PINNED_CALLBACK) {
            val shortcutId = intent.getLongExtra("shortcut_id", -1L)
            val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (shortcutId != -1L && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val prefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
                prefs.edit().putLong("widget_$appWidgetId", shortcutId).apply()
                
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val database = AppDatabase.getDatabase(context)
                val repository = ShortcutRepository(database.shortcutDao())
                CoroutineScope(Dispatchers.IO).launch {
                    val shortcut = repository.getShortcutById(shortcutId)
                    if (shortcut != null) {
                        launch(Dispatchers.Main) {
                            updateAppWidget(
                                context,
                                appWidgetManager,
                                appWidgetId,
                                shortcut.id,
                                shortcut.name,
                                shortcut.iconName,
                                shortcut.colorHex
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (appWidgetId in appWidgetIds) {
            editor.remove("widget_$appWidgetId")
        }
        editor.apply()
        super.onDeleted(context, appWidgetIds)
    }
}
