package com.btscanner.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.btscanner.app.ui.AppNavigation
import com.btscanner.app.ui.theme.BtScannerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen() // Android 12+ style splash on every API level (backported)
        super.onCreate(savedInstanceState)
        // Dark-first: transparent bars with light icons, content drawn edge-to-edge.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            BtScannerTheme {
                AppNavigation()
            }
        }
    }
}
