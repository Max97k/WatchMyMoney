package com.watchmymoney

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme
import com.watchmymoney.ui.MainScreen

class MainActivity : ComponentActivity() {
    private val deepLinkRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        deepLinkRoute.value = intent?.getStringExtra("route")
        setContent {
            val dynamicColors = dynamicColorScheme(LocalContext.current)
            MaterialTheme(
                colorScheme = dynamicColors ?: ColorScheme()
            ) {
                MainScreen(initialRoute = deepLinkRoute.value)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = intent.getStringExtra("route")
        if (route != null) {
            deepLinkRoute.value = route
        }
    }
}
