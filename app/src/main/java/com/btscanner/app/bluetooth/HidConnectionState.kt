package com.btscanner.app.bluetooth

/**
 * UI-facing lifecycle of the Bluetooth HID keyboard session.
 */
sealed interface HidConnectionState {
    /** Initial state before [BluetoothHidManager.start] runs, or after a clean stop. */
    data object Idle : HidConnectionState

    /** Bluetooth adapter is turned off. */
    data object BluetoothOff : HidConnectionState

    /** Required runtime permission (BLUETOOTH_CONNECT on API 31+) has not been granted. */
    data object MissingPermission : HidConnectionState

    /** The phone or its ROM does not expose the HID Device profile. */
    data class Unsupported(val reason: String) : HidConnectionState

    /** Profile proxy obtained, `registerApp` in progress. */
    data object Registering : HidConnectionState

    /** HID app registered; waiting for a PC to pair/connect. */
    data object Ready : HidConnectionState

    data class Connecting(val device: HostDevice) : HidConnectionState

    data class Connected(val device: HostDevice) : HidConnectionState

    data class Disconnecting(val device: HostDevice) : HidConnectionState
}

/** Minimal, permission-free snapshot of a remote Bluetooth device. */
data class HostDevice(
    val name: String,
    val address: String,
    val isComputer: Boolean = false
)

val HidConnectionState.isConnected: Boolean
    get() = this is HidConnectionState.Connected

/** Human-readable label for status pills and the foreground notification. */
fun HidConnectionState.label(): String = when (this) {
    HidConnectionState.Idle -> "Disconnected"
    HidConnectionState.BluetoothOff -> "Bluetooth is Off"
    HidConnectionState.MissingPermission -> "Bluetooth Permission Needed"
    is HidConnectionState.Unsupported -> "HID Unsupported on this Device"
    HidConnectionState.Registering -> "Registering HID..."
    HidConnectionState.Ready -> "Ready to Pair"
    is HidConnectionState.Connecting -> "Connecting to ${device.name}..."
    is HidConnectionState.Connected -> "Connected to ${device.name}"
    is HidConnectionState.Disconnecting -> "Disconnecting..."
}
