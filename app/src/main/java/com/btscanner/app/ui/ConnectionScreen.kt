package com.btscanner.app.ui

import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.bluetooth.HostDevice
import com.btscanner.app.bluetooth.label
import com.btscanner.app.ui.theme.StatusAmber
import com.btscanner.app.ui.theme.StatusGreen
import com.btscanner.app.ui.theme.StatusRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionScreen(viewModel: ConnectionViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val devices by viewModel.bondedDevices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isTyping by viewModel.isTyping.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refresh() }

    val enableBtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refresh() }

    fun launchSafely(block: () -> Unit) {
        try {
            block()
        } catch (e: ActivityNotFoundException) {
            // Extremely rare on real phones; ignore.
        } catch (e: SecurityException) {
            // Permission revoked while app was running.
        }
    }

    val connectedAddress = (state as? HidConnectionState.Connected)?.device?.address
    val busyAddress = when (val s = state) {
        is HidConnectionState.Connecting -> s.device.address
        is HidConnectionState.Disconnecting -> s.device.address
        else -> null
    }
    val lastDevice = settings.lastConnectedDeviceAddress?.let { addr -> devices.firstOrNull { it.address == addr } }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Connect to PC") },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { StatusCard(state) }

            if (state is HidConnectionState.Unsupported) {
                item { UnsupportedBanner((state as HidConnectionState.Unsupported).reason) }
            }

            if (state is HidConnectionState.BluetoothOff) {
                item {
                    Button(
                        onClick = {
                            launchSafely {
                                enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Turn On Bluetooth")
                    }
                }
            }

            if (lastDevice != null && connectedAddress == null && state is HidConnectionState.Ready) {
                item {
                    FilledTonalButton(
                        onClick = { viewModel.connect(lastDevice) },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("Reconnect to ${lastDevice.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        launchSafely {
                            discoverableLauncher.launch(
                                Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                                    .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
                            )
                        }
                    },
                    enabled = state !is HidConnectionState.BluetoothOff && state !is HidConnectionState.Unsupported,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.BluetoothSearching, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Make Discoverable (Pair New PC)")
                }
            }

            item {
                OutlinedButton(
                    onClick = { viewModel.testType() },
                    enabled = connectedAddress != null && !isTyping,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Filled.Keyboard, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isTyping) "Typing..." else "Test Type to PC  (\"${ConnectionViewModel.TEST_TEXT}\")")
                }
            }

            item {
                Text(
                    "Paired Devices",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (devices.isEmpty()) {
                item {
                    Text(
                        "No paired devices yet. Tap \"Make Discoverable\", then pair this phone from your PC's Bluetooth settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(devices, key = { it.address }) { device ->
                    DeviceRow(
                        device = device,
                        isConnected = device.address == connectedAddress,
                        isBusy = device.address == busyAddress,
                        canConnect = state is HidConnectionState.Ready || state is HidConnectionState.Connected,
                        onConnect = { viewModel.connect(device) },
                        onDisconnect = { viewModel.disconnect() }
                    )
                }
            }

            item { GuideCard() }
        }
    }
}

@Composable
private fun StatusCard(state: HidConnectionState) {
    val color = when (state) {
        is HidConnectionState.Connected -> StatusGreen
        is HidConnectionState.Connecting,
        is HidConnectionState.Disconnecting,
        HidConnectionState.Registering,
        HidConnectionState.Ready -> StatusAmber
        else -> StatusRed
    }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(18.dp)
                    .background(color, CircleShape)
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    state.label(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val sub = when (state) {
                    is HidConnectionState.Connected -> state.device.address
                    HidConnectionState.Ready -> "Phone is advertising as a Bluetooth keyboard"
                    HidConnectionState.BluetoothOff -> "Turn on Bluetooth to continue"
                    HidConnectionState.MissingPermission -> "Grant Bluetooth permission in Settings"
                    else -> null
                }
                if (sub != null) {
                    Text(
                        sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun UnsupportedBanner(reason: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp)) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Bluetooth HID not available", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(reason, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Try restarting Bluetooth. Some manufacturer ROMs disable the HID Device profile entirely.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: HostDevice,
    isConnected: Boolean,
    isBusy: Boolean,
    canConnect: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Card(
        colors = if (isConnected) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (device.isComputer) Icons.Filled.Computer else Icons.Filled.Devices,
                contentDescription = if (device.isComputer) "Computer" else "Device",
                tint = if (device.isComputer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(device.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    device.address,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                isBusy -> Text("…", style = MaterialTheme.typography.titleMedium)
                isConnected -> OutlinedButton(onClick = onDisconnect) { Text("Disconnect") }
                else -> Button(
                    onClick = onConnect,
                    enabled = canConnect,
                    colors = ButtonDefaults.buttonColors()
                ) { Text("Connect") }
            }
        }
    }
}

@Composable
private fun GuideCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("How to connect", fontWeight = FontWeight.Bold)
            Text("1. Tap \"Make Discoverable\".")
            Text("2. On your PC, open Bluetooth settings and pair this phone.")
            Text("3. Tap Connect above, then \"Test Type\" with Notepad open.")
            Text(
                "No PC software or drivers needed — the phone appears as a normal keyboard.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Unspecified
            )
        }
    }
}
