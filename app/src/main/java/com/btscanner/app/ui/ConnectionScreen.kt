package com.btscanner.app.ui

import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.bluetooth.HostDevice
import com.btscanner.app.bluetooth.label
import com.btscanner.app.ui.components.BtIcon
import com.btscanner.app.ui.components.GhostButton
import com.btscanner.app.ui.components.IconTile
import com.btscanner.app.ui.components.PrimaryButton
import com.btscanner.app.ui.components.ScreenHeader
import com.btscanner.app.ui.components.SectionCard
import com.btscanner.app.ui.components.SectionLabel
import com.btscanner.app.ui.components.StatusDot
import com.btscanner.app.ui.components.StatusTone
import com.btscanner.app.ui.components.TonalButton
import com.btscanner.app.ui.components.color
import com.btscanner.app.ui.components.tone
import com.btscanner.app.ui.theme.BtScannerTheme
import com.btscanner.app.ui.theme.BtTheme
import com.btscanner.app.ui.theme.MonoStyles
import com.btscanner.app.ui.theme.Spacing

// -------------------------------------------------------------------------------------
// Route: ViewModel + system intents
// -------------------------------------------------------------------------------------

@Composable
fun ConnectionRoute(viewModel: ConnectionViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val devices by viewModel.bondedDevices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isTyping by viewModel.isTyping.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val discoverable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.refresh() }
    val enableBt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.refresh() }

    fun launchSafely(block: () -> Unit) {
        try {
            block()
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }

    val lastDevice = settings.lastConnectedDeviceAddress?.let { addr -> devices.firstOrNull { it.address == addr } }

    ConnectionScreen(
        state = state,
        devices = devices,
        reconnectDevice = lastDevice,
        isTyping = isTyping,
        snackbarHostState = snackbar,
        onRefresh = viewModel::refresh,
        onEnableBluetooth = { launchSafely { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } },
        onMakeDiscoverable = {
            launchSafely {
                discoverable.launch(
                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                        .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
                )
            }
        },
        onConnect = viewModel::connect,
        onDisconnect = viewModel::disconnect,
        onTestType = viewModel::testType
    )
}

// -------------------------------------------------------------------------------------
// Stateless screen
// -------------------------------------------------------------------------------------

@Composable
fun ConnectionScreen(
    state: HidConnectionState,
    devices: List<HostDevice>,
    reconnectDevice: HostDevice?,
    isTyping: Boolean,
    snackbarHostState: SnackbarHostState,
    onRefresh: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onConnect: (HostDevice) -> Unit,
    onDisconnect: () -> Unit,
    onTestType: () -> Unit,
) {
    val connectedAddress = (state as? HidConnectionState.Connected)?.device?.address
    val busyAddress = when (state) {
        is HidConnectionState.Connecting -> state.device.address
        is HidConnectionState.Disconnecting -> state.device.address
        else -> null
    }
    val canPair = state !is HidConnectionState.BluetoothOff && state !is HidConnectionState.Unsupported

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, bottom = Spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            item {
                ScreenHeader(
                    title = "Connect",
                    subtitle = "Your phone works as a Bluetooth keyboard",
                    horizontalPadding = 0.dp
                ) {
                    IconButton(onClick = onRefresh) {
                        Icon(BtIcon.Refresh.vector, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                StatusHero(
                    state = state,
                    isTyping = isTyping,
                    canPair = canPair,
                    onEnableBluetooth = onEnableBluetooth,
                    onMakeDiscoverable = onMakeDiscoverable,
                    onTestType = onTestType,
                    onDisconnect = onDisconnect
                )
            }

            if (state is HidConnectionState.Unsupported) {
                item { UnsupportedBanner(state.reason) }
            }

            item {
                AnimatedVisibility(
                    visible = reconnectDevice != null && connectedAddress == null && state is HidConnectionState.Ready,
                    enter = fadeIn() + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    reconnectDevice?.let { ReconnectCard(it, onConnect = { onConnect(it) }) }
                }
            }

            item {
                Spacer(Modifier.height(Spacing.sm))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Paired devices", Modifier.weight(1f))
                    if (connectedAddress != null || state is HidConnectionState.Ready) {
                        Text(
                            "${devices.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = Spacing.xs, bottom = Spacing.sm)
                        )
                    }
                }
                if (devices.isEmpty()) {
                    EmptyDevices(canPair, onMakeDiscoverable)
                } else {
                    SectionCard(contentPadding = PaddingValues(vertical = Spacing.xs)) {
                        devices.forEachIndexed { i, device ->
                            if (i > 0) HorizontalDivider(Modifier.padding(start = 68.dp), color = BtTheme.colors.hairline)
                            DeviceRow(
                                device = device,
                                isConnected = device.address == connectedAddress,
                                isBusy = device.address == busyAddress,
                                canConnect = state is HidConnectionState.Ready || state is HidConnectionState.Connected,
                                onConnect = { onConnect(device) },
                                onDisconnect = onDisconnect
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(Spacing.sm))
                SectionLabel("How it works")
                GuideCard()
            }
        }

        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(Spacing.lg))
    }
}

@Composable
private fun StatusHero(
    state: HidConnectionState,
    isTyping: Boolean,
    canPair: Boolean,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onTestType: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val tone = state.tone()
    val accent = tone.color()
    val glow by animateColorAsState(
        if (tone == StatusTone.Connected) accent.copy(alpha = 0.16f) else Color.Transparent,
        label = "heroGlow"
    )
    val title = when (state) {
        is HidConnectionState.Connected -> state.device.name
        HidConnectionState.Ready -> "Ready to pair"
        else -> state.label()
    }
    val subtitle = when (state) {
        is HidConnectionState.Connected -> "Connected · typing goes to this PC"
        HidConnectionState.Ready -> "Visible to PCs as “BT Barcode Scanner”"
        HidConnectionState.BluetoothOff -> "Turn on Bluetooth to continue"
        HidConnectionState.MissingPermission -> "Allow Bluetooth access in system settings"
        HidConnectionState.Registering -> "Setting up the keyboard profile…"
        is HidConnectionState.Connecting -> "Waiting for the PC to accept…"
        is HidConnectionState.Unsupported -> "See details below"
        else -> "Not connected"
    }

    SectionCard(
        modifier = Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(
            Modifier
                .background(Brush.verticalGradient(listOf(glow, Color.Transparent)))
                .padding(Spacing.xl)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(accent, pulsing = tone == StatusTone.Connected || tone == StatusTone.Pending)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    when (tone) {
                        StatusTone.Connected -> "CONNECTED"
                        StatusTone.Pending -> "STANDBY"
                        StatusTone.Danger -> "ATTENTION"
                        StatusTone.Idle -> "OFFLINE"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            Spacer(Modifier.height(Spacing.md))
            AnimatedContent(
                targetState = title,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "heroTitle"
            ) { t ->
                Text(t, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state is HidConnectionState.Connected) {
                Text(state.device.address, style = MonoStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(Spacing.xl))

            when {
                state is HidConnectionState.Connected -> Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PrimaryButton(
                        text = if (isTyping) "Typing…" else "Test type",
                        icon = BtIcon.Keyboard,
                        onClick = onTestType,
                        enabled = !isTyping,
                        modifier = Modifier.weight(1f)
                    )
                    TonalButton(text = "Disconnect", icon = BtIcon.LinkOff, onClick = onDisconnect)
                }
                state is HidConnectionState.BluetoothOff -> PrimaryButton(
                    text = "Turn on Bluetooth",
                    icon = BtIcon.Bluetooth,
                    onClick = onEnableBluetooth,
                    modifier = Modifier.fillMaxWidth()
                )
                else -> PrimaryButton(
                    text = "Pair a new PC",
                    icon = BtIcon.BluetoothSearching,
                    onClick = onMakeDiscoverable,
                    enabled = canPair,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (state is HidConnectionState.Connected) {
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    "Test type sends “${ConnectionViewModel.TEST_TEXT}” to the focused window.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReconnectCard(device: HostDevice, onConnect: () -> Unit) {
    SectionCard(contentPadding = PaddingValues(Spacing.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(BtIcon.Replay, tint = MaterialTheme.colorScheme.primary, container = MaterialTheme.colorScheme.primaryContainer)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text("Last used", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(device.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            GhostButton(text = "Reconnect", onClick = onConnect)
        }
    }
}

@Composable
private fun UnsupportedBanner(reason: String) {
    SectionCard(
        containerColor = BtTheme.colors.dangerContainer,
        borderColor = BtTheme.colors.danger.copy(alpha = 0.3f)
    ) {
        Row {
            Icon(BtIcon.Warning.vector, contentDescription = null, tint = BtTheme.colors.danger)
            Spacer(Modifier.width(Spacing.md))
            Column {
                Text("Bluetooth keyboard mode unavailable", style = MaterialTheme.typography.titleSmall, color = BtTheme.colors.danger)
                Spacer(Modifier.height(Spacing.xs))
                Text(reason, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    "Try turning Bluetooth off and on. Some manufacturer ROMs disable this profile entirely.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyDevices(canPair: Boolean, onMakeDiscoverable: () -> Unit) {
    SectionCard(contentPadding = PaddingValues(Spacing.xxl)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(BtIcon.Computer, size = 56.dp)
            Spacer(Modifier.height(Spacing.md))
            Text("No paired PCs yet", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Spacing.xs))
            Text(
                "Make the phone discoverable, then pair it from your PC’s Bluetooth settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (canPair) {
                Spacer(Modifier.height(Spacing.lg))
                GhostButton(text = "Make discoverable", icon = BtIcon.BluetoothSearching, onClick = onMakeDiscoverable)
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
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(
            icon = if (isConnected) BtIcon.BluetoothConnected else if (device.isComputer) BtIcon.Computer else BtIcon.Devices,
            tint = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            container = if (isConnected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
        )
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(device.address, style = MonoStyles.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Spacing.sm))
        when {
            isBusy -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
            isConnected -> GhostButton(text = "Disconnect", onClick = onDisconnect)
            else -> GhostButton(text = "Connect", onClick = onConnect, enabled = canConnect)
        }
    }
}

@Composable
private fun GuideCard() {
    SectionCard {
        val steps = listOf(
            "Tap “Pair a new PC” to make this phone visible.",
            "On the PC, open Bluetooth settings and add “BT Barcode Scanner”.",
            "Open the Scanner tab — barcodes type into the focused window."
        )
        steps.forEachIndexed { i, step ->
            if (i > 0) Spacer(Modifier.height(Spacing.md))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(Spacing.md))
                Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 1.dp))
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(
            "No PC software or drivers needed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// -------------------------------------------------------------------------------------
// Previews
// -------------------------------------------------------------------------------------

internal val PreviewDevices = listOf(
    HostDevice("Billing-Counter-PC", "A4:C3:F0:85:1D:22", isComputer = true),
    HostDevice("DESKTOP-7Q2KLM", "3C:58:C2:19:AE:07", isComputer = true),
    HostDevice("Galaxy Buds2", "E8:7F:6B:44:90:1C", isComputer = false),
)

@Preview(widthDp = 390, heightDp = 1000, backgroundColor = 0xFF090C12, showBackground = true)
@Composable
private fun ConnectionConnectedPreview() = BtScannerTheme {
    ConnectionScreen(
        state = HidConnectionState.Connected(PreviewDevices[0]),
        devices = PreviewDevices, reconnectDevice = null, isTyping = false,
        snackbarHostState = SnackbarHostState(),
        onRefresh = {}, onEnableBluetooth = {}, onMakeDiscoverable = {}, onConnect = {}, onDisconnect = {}, onTestType = {}
    )
}

@Preview(widthDp = 390, heightDp = 900, backgroundColor = 0xFF090C12, showBackground = true)
@Composable
private fun ConnectionReadyPreview() = BtScannerTheme {
    ConnectionScreen(
        state = HidConnectionState.Ready,
        devices = PreviewDevices, reconnectDevice = PreviewDevices[0], isTyping = false,
        snackbarHostState = SnackbarHostState(),
        onRefresh = {}, onEnableBluetooth = {}, onMakeDiscoverable = {}, onConnect = {}, onDisconnect = {}, onTestType = {}
    )
}
