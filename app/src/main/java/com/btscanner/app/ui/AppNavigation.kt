package com.btscanner.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.btscanner.app.bluetooth.HidForegroundService

/**
 * Root of the UI. Shows the permission gate until essential Bluetooth permissions are
 * granted, then starts the HID foreground service and shows the Connection screen.
 * (Scanner / History / Settings tabs are added in Phases 3–4.)
 */
@Composable
fun AppNavigation() {
    val context = LocalContext.current
    var permissionsOk by rememberSaveable {
        mutableStateOf(AppPermissions.missing(context, AppPermissions.essential).isEmpty())
    }

    if (!permissionsOk) {
        PermissionGateScreen(onGranted = { permissionsOk = true })
    } else {
        LaunchedEffect(Unit) { HidForegroundService.start(context) }
        ConnectionScreen()
    }
}
