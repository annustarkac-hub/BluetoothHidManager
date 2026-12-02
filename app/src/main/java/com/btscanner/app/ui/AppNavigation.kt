package com.btscanner.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.btscanner.app.BtScannerApp
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.bluetooth.HidForegroundService

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    SCANNER("scanner", "Scanner", Icons.Filled.QrCodeScanner),
    CONNECT("connect", "Connect", Icons.Filled.Bluetooth),
    HISTORY("history", "History", Icons.Filled.History),
    SETTINGS("settings", "Settings", Icons.Filled.Settings)
}

/**
 * Root of the UI. Shows the permission gate until essential Bluetooth permissions are
 * granted, then starts the HID foreground service and shows the tabbed app. The HID
 * session lives in the service/app scope, so switching tabs never drops the PC link.
 */
@Composable
fun AppNavigation() {
    val context = LocalContext.current
    var permissionsOk by rememberSaveable {
        mutableStateOf(AppPermissions.missing(context, AppPermissions.essential).isEmpty())
    }

    if (!permissionsOk) {
        PermissionGateScreen(onGranted = { permissionsOk = true })
        return
    }

    LaunchedEffect(Unit) { HidForegroundService.start(context) }

    val navController = rememberNavController()
    val startRoute = remember {
        val connected = (context.applicationContext as BtScannerApp).hidManager.state.value is HidConnectionState.Connected
        if (connected) Tab.SCANNER.route else Tab.CONNECT.route
    }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    fun go(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = { go(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        // Only consume the bottom bar height: screens handle the status bar themselves
        // (the scanner draws its camera preview edge-to-edge underneath it).
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            NavHost(navController, startDestination = startRoute) {
                composable(Tab.SCANNER.route) { ScannerScreen(onOpenConnect = { go(Tab.CONNECT.route) }) }
                composable(Tab.CONNECT.route) { ConnectionScreen() }
                composable(Tab.HISTORY.route) { HistoryScreen() }
                composable(Tab.SETTINGS.route) { SettingsScreen() }
            }
        }
    }
}
