package com.example

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.example.ui.DashboardScreen
import com.example.ui.ShortcutBuilderScreen
import com.example.ui.ShortcutViewModel
import com.example.ui.theme.MyApplicationTheme

import androidx.compose.animation.AnimatedContentTransitionScope

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request POST_NOTIFICATIONS runtime permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        setContent {
            val context = LocalContext.current
            val prefs = remember { context.getSharedPreferences("app_settings", Context.MODE_PRIVATE) }
            val isSystemDark = isSystemInDarkTheme()
            
            var darkModeEnabled by remember {
                mutableStateOf(
                    if (prefs.contains("dark_mode_enabled")) {
                        prefs.getBoolean("dark_mode_enabled", false)
                    } else {
                        isSystemDark
                    }
                )
            }
            
            DisposableEffect(prefs) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == "dark_mode_enabled") {
                        darkModeEnabled = prefs.getBoolean("dark_mode_enabled", false)
                    }
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose {
                    prefs.unregisterOnSharedPreferenceChangeListener(listener)
                }
            }

            MyApplicationTheme(darkTheme = darkModeEnabled) {
                AppNavigation(
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val viewModel: ShortcutViewModel = viewModel()
    val context = LocalContext.current
    val activity = context as? MainActivity

    LaunchedEffect(activity?.intent) {
        val intent = activity?.intent
        if (intent != null && intent.hasExtra("shortcut_id")) {
            val id = intent.getLongExtra("shortcut_id", -1L)
            intent.removeExtra("shortcut_id") // clear to prevent re-execution on config change
            if (id != -1L) {
                viewModel.runShortcutById(id) { name ->
                    android.widget.Toast.makeText(context, "Running: $name", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = "dashboard",
        modifier = modifier,
        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300)) },
        exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(300)) },
        popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300)) },
        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(300)) }
    ) {
        composable("dashboard") {
            DashboardScreen(
                viewModel = viewModel,
                onCreateShortcut = { navController.navigate("builder/-1") },
                onEditShortcut = { id -> navController.navigate("builder/$id") }
            )
        }
        composable("builder/{shortcutId}") { backStackEntry ->
            val shortcutIdStr = backStackEntry.arguments?.getString("shortcutId") ?: "-1"
            val shortcutId = shortcutIdStr.toLongOrNull() ?: -1L
            
            ShortcutBuilderScreen(
                shortcutId = shortcutId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
