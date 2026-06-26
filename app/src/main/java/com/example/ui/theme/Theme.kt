package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = Color(0xFF0A84FF), // iOS Blue
    secondary = Color(0xFF303033),
    tertiary = Color(0xFFBF5AF2), // iOS Purple
    background = Color(0xFF000000), // Pitch Black
    surface = Color(0xFF1C1C1E), // Apple Secondary Background
    surfaceVariant = Color(0xFF2C2C2E), // Apple Tertiary Background
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFE5E5EA),
    outline = Color(0xFF3A3A3C)
  )

private val LightColorScheme =
  lightColorScheme(
    primary = Color(0xFF007AFF), // iOS Blue
    primaryContainer = Color(0xFFE5F1FF),
    onPrimaryContainer = Color(0xFF007AFF),
    secondary = Color(0xFFE5E5EA),
    onSecondary = Color(0xFF1C1C1E),
    background = Color(0xFFF2F2F7), // iOS Background
    onBackground = Color(0xFF1C1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF3A3A3C),
    outline = Color(0xFFD1D1D6)
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is available on Android 12+
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
