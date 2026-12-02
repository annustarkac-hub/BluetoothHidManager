package com.btscanner.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.btscanner.app.BtScannerApp
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.bluetooth.HidForegroundService
import com.btscanner.app.ui.components.BtIcon
import com.btscanner.app.ui.theme.BtTheme

enum class Tab(val route: String, val label: String, val icon: BtIcon, val selectedIcon: BtIcon) {
    SCANNER("scanner", "Scan", BtIcon.Scanner, BtIcon.ScannerFilled),
    CONNECT("connect", "Connect", BtIcon.Bluetooth, BtIcon.BluetoothFilled),
    HISTORY("history", "History", BtIcon.History, BtIcon.HistoryFilled),
    SETTINGS("settings", "Settings", BtIcon.Tune, BtIcon.TuneFilled)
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
        PermissionGateRoute(onGranted = { permissionsOk = true })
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

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.weight(1f)) {
            NavHost(
                navController,
                startDestination = startRoute,
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(160)) }
            ) {
                composable(Tab.SCANNER.route) { ScannerRoute(onOpenConnect = { go(Tab.CONNECT.route) }) }
                composable(Tab.CONNECT.route) { ConnectionRoute() }
                composable(Tab.HISTORY.route) { HistoryRoute() }
                composable(Tab.SETTINGS.route) { SettingsRoute() }
            }
        }
        BtNavigationBar(currentRoute = currentRoute, onSelect = { go(it.route) })
    }
}

@Composable
fun BtNavigationBar(currentRoute: String?, onSelect: (Tab) -> Unit, windowInsets: WindowInsets? = null) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(BtTheme.colors.hairline))
        val insets = windowInsets ?: androidx.compose.material3.NavigationBarDefaults.windowInsets
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 0.dp,
            windowInsets = insets
        ) {
            Tab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon((if (selected) tab.selectedIcon else tab.icon).vector, contentDescription = null) },
                    label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}
