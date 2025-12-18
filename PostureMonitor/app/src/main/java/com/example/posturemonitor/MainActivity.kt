package com.example.posturemonitor.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.posturemonitor.PostureViewModel
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PostureApp()
        }
    }
}

@Composable
fun PostureApp() {
    val navController = rememberNavController()
    val viewModel: PostureViewModel = viewModel()

    // 1. WATCH FOR DARK MODE
    val isDarkMode by viewModel.isDarkMode.collectAsState()

    // 2. AUTH LISTENER (Handles Login/Logout automatically)
    var isLoggedIn by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser != null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            isLoggedIn = (auth.currentUser != null)
        }
        FirebaseAuth.getInstance().addAuthStateListener(listener)
        onDispose { FirebaseAuth.getInstance().removeAuthStateListener(listener) }
    }

    // 3. DEFINE COLORS
    val DarkColorScheme = darkColorScheme(
        primary = Color(0xFFBB86FC),
        background = Color(0xFF121212),
        surface = Color(0xFF2C2C2C),
        onSurface = Color.White
    )

    val LightColorScheme = lightColorScheme(
        primary = Color(0xFF6200EE),
        background = Color(0xFFF5F6F8),
        surface = Color.White,
        onSurface = Color.Black
    )

    // 4. APPLY THEME
    MaterialTheme(
        colorScheme = if (isDarkMode) DarkColorScheme else LightColorScheme
    ) {
        if (isLoggedIn) {
            // --- MAIN APP (USER IS LOGGED IN) ---

            // Load this specific user's data immediately
            LaunchedEffect(Unit) {
                viewModel.refreshData()
            }

            Scaffold(
                bottomBar = {
                    NavigationBar {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStackEntry?.destination?.route

                        val items = listOf(
                            "Monitor" to Icons.Default.MonitorHeart,
                            "Stats" to Icons.Default.BarChart,
                            "Tips" to Icons.Default.Lightbulb,
                            "Settings" to Icons.Default.Settings
                        )

                        items.forEach { (label, icon) ->
                            val route = label.lowercase()
                            NavigationBarItem(
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(label) },
                                selected = currentRoute == route,
                                onClick = {
                                    navController.navigate(route) {
                                        // Pop up to the start destination of the graph to
                                        // avoid building up a large stack of destinations
                                        popUpTo("monitor") { saveState = true }
                                        // Avoid multiple copies of the same destination
                                        launchSingleTop = true
                                        // Restore state when reselecting a previously selected item
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = "monitor",
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable("monitor") { MonitorScreen(viewModel) }
                    composable("stats") { StatScreen(viewModel = viewModel) }
                    composable("tips") { TipsScreen(viewModel = viewModel) }
                    composable("settings") { SettingsScreen(viewModel) }
                }
            }

        } else {
            // --- LOGIN SCREEN (USER IS LOGGED OUT) ---
            LoginScreen(
                onLoginSuccess = {
                    // No manual navigation needed here;
                    // the AuthListener (step 2) detects the change and updates 'isLoggedIn' automatically.
                }
            )
        }
    }
}