package com.btscanner.app.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.btscanner.app.data.SuffixType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Owns the Android [BluetoothHidDevice] profile proxy and exposes the phone as a
 * standard Bluetooth keyboard.
 *
 * One instance lives for the whole process (see [com.btscanner.app.BtScannerApp]) and is
 * kept alive by [HidForegroundService], so screen rotation or tab switches never drop
 * the PC link.
 *
 * Every framework call that needs `BLUETOOTH_CONNECT` is guarded by [hasConnectPermission]
 * and wrapped in try/catch for [SecurityException], so a revoked permission degrades to
 * [HidConnectionState.MissingPermission] instead of crashing.
 */
@SuppressLint("MissingPermission")
class BluetoothHidManager(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val callbackExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val _state = MutableStateFlow<HidConnectionState>(HidConnectionState.Idle)
    val state: StateFlow<HidConnectionState> = _state.asStateFlow()

    private val _bondedDevices = MutableStateFlow<List<HostDevice>>(emptyList())
    val bondedDevices: StateFlow<List<HostDevice>> = _bondedDevices.asStateFlow()

    /** Emits the address every time a host successfully connects (for "remember last PC"). */
    private val _lastConnectedAddress = MutableStateFlow<String?>(null)
    val lastConnectedAddress: StateFlow<String?> = _lastConnectedAddress.asStateFlow()

    @Volatile private var hidDevice: BluetoothHidDevice? = null
    @Volatile private var hostDevice: BluetoothDevice? = null
    @Volatile private var isRegistered = false
    @Volatile private var proxyRequested = false
    @Volatile private var started = false

    /** True after the user pressed Disconnect; auto-reconnect must respect that. */
    @Volatile var userDisconnected = false
        private set
    private var receiverRegistered = false

    private val typingEngine = HidTypingEngine { report -> sendRawReport(report) }

    // ---------------------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------------------

    /** Idempotent. Obtains the HID profile proxy and registers the keyboard SDP record. */
    @Synchronized
    fun start() {
        started = true
        registerReceiverIfNeeded()
        refreshBondedDevices()

        val bt = adapter
        if (bt == null) {
            _state.value = HidConnectionState.Unsupported("This device has no Bluetooth adapter.")
            return
        }
        if (!hasConnectPermission()) {
            _state.value = HidConnectionState.MissingPermission
            return
        }
        if (!bt.isEnabled) {
            _state.value = HidConnectionState.BluetoothOff
            return
        }
        if (hidDevice != null) {
            if (!isRegistered) registerApp()
            return
        }
        if (proxyRequested) return

        _state.value = HidConnectionState.Registering
        val accepted = try {
            bt.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        } catch (e: SecurityException) {
            Log.w(TAG, "getProfileProxy denied", e)
            _state.value = HidConnectionState.MissingPermission
            return
        } catch (e: Exception) {
            Log.e(TAG, "getProfileProxy failed", e)
            false
        }
        if (!accepted) {
            _state.value = HidConnectionState.Unsupported(
                "This phone's Android ROM does not provide the Bluetooth HID Device profile."
            )
        } else {
            proxyRequested = true
        }
    }

    /** Unregisters the HID app and releases the profile proxy. */
    @Synchronized
    fun stop() {
        started = false
        releaseProxy()
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(bluetoothReceiver) }
            receiverRegistered = false
        }
        _state.value = HidConnectionState.Idle
    }

    private fun releaseProxy() {
        val hid = hidDevice
        if (hid != null) {
            try {
                hostDevice?.let { hid.disconnect(it) }
                if (isRegistered) hid.unregisterApp()
            } catch (e: SecurityException) {
                Log.w(TAG, "unregister denied", e)
            }
            runCatching { adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid) }
        }
        hidDevice = null
        hostDevice = null
        isRegistered = false
        proxyRequested = false
    }

    // ---------------------------------------------------------------------------------
    // Host connection
    // ---------------------------------------------------------------------------------

    fun connect(address: String): Boolean {
        val bt = adapter ?: return false
        val device = try {
            bt.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            return false
        }
        return connect(device)
    }

    fun connect(device: BluetoothDevice): Boolean {
        userDisconnected = false
        val hid = hidDevice ?: return false.also { start() }
        if (!hasConnectPermission()) {
            _state.value = HidConnectionState.MissingPermission
            return false
        }
        return try {
            // Only one host at a time: drop any other link first.
            hostDevice?.takeIf { it.address != device.address }?.let { hid.disconnect(it) }
            _state.value = HidConnectionState.Connecting(device.toHost())
            val ok = hid.connect(device)
            if (!ok) _state.value = readyOrIdle()
            ok
        } catch (e: SecurityException) {
            _state.value = HidConnectionState.MissingPermission
            false
        }
    }

    fun disconnect(): Boolean {
        userDisconnected = true
        val hid = hidDevice ?: return false
        val host = hostDevice ?: hid.safeConnectedDevices().firstOrNull() ?: return false
        return try {
            _state.value = HidConnectionState.Disconnecting(host.toHost())
            hid.disconnect(host)
        } catch (e: SecurityException) {
            _state.value = HidConnectionState.MissingPermission
            false
        }
    }

    // ---------------------------------------------------------------------------------
    // Typing
    // ---------------------------------------------------------------------------------

    /**
     * Types [text] followed by [suffix] on the connected PC. Calls are serialized by a mutex
     * inside [HidTypingEngine]; runs on [Dispatchers.IO].
     */
    suspend fun sendText(
        text: String,
        suffix: SuffixType = SuffixType.ENTER,
        keystrokeDelayMs: Long = HidTypingEngine.DEFAULT_KEYSTROKE_DELAY_MS
    ): HidTypingEngine.Result = withContext(Dispatchers.IO) {
        if (hostDevice == null || hidDevice == null) {
            HidTypingEngine.Result(typedChars = 0, skippedChars = 0, success = false)
        } else {
            typingEngine.type(text, suffix, keystrokeDelayMs)
        }
    }

    private fun sendRawReport(report: ByteArray): Boolean {
        val hid = hidDevice ?: return false
        val host = hostDevice ?: return false
        return try {
            hid.sendReport(host, HidDescriptor.REPORT_ID, report)
        } catch (e: SecurityException) {
            Log.w(TAG, "sendReport denied", e)
            false
        }
    }

    // ---------------------------------------------------------------------------------
    // Bonded devices
    // ---------------------------------------------------------------------------------

    fun refreshBondedDevices() {
        val bt = adapter
        if (bt == null || !hasConnectPermission()) {
            _bondedDevices.value = emptyList()
            return
        }
        _bondedDevices.value = try {
            bt.bondedDevices.orEmpty()
                .map { it.toHost() }
                .sortedWith(compareByDescending<HostDevice> { it.isComputer }.thenBy { it.name.lowercase() })
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    fun hasConnectPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    val isBluetoothEnabled: Boolean
        get() = try {
            adapter?.isEnabled == true
        } catch (e: SecurityException) {
            false
        }

    // ---------------------------------------------------------------------------------
    // Profile proxy + HID callback
    // ---------------------------------------------------------------------------------

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = proxy as BluetoothHidDevice
            proxyRequested = false
            if (started) registerApp() else releaseProxy()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = null
            hostDevice = null
            isRegistered = false
            proxyRequested = false
            _state.value = if (isBluetoothEnabled) HidConnectionState.Idle else HidConnectionState.BluetoothOff
        }
    }

    private fun registerApp() {
        val hid = hidDevice ?: return
        _state.value = HidConnectionState.Registering
        val sdp = BluetoothHidDeviceAppSdpSettings(
            SDP_NAME,
            SDP_DESCRIPTION,
            SDP_PROVIDER,
            BluetoothHidDevice.SUBCLASS1_KEYBOARD,
            HidDescriptor.KEYBOARD_REPORT_DESCRIPTOR
        )
        val ok = try {
            hid.registerApp(sdp, null, null, callbackExecutor, hidCallback)
        } catch (e: SecurityException) {
            _state.value = HidConnectionState.MissingPermission
            return
        } catch (e: Exception) {
            Log.e(TAG, "registerApp threw", e)
            false
        }
        if (!ok) {
            _state.value = HidConnectionState.Unsupported(
                "Bluetooth HID registration was rejected. Another keyboard/HID app may be active, " +
                    "or this ROM blocks the HID Device profile."
            )
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isRegistered = registered
            if (!registered) {
                hostDevice = null
                if (_state.value !is HidConnectionState.Unsupported) {
                    _state.value = if (started && hidDevice != null) HidConnectionState.Registering else HidConnectionState.Idle
                }
                return
            }
            _state.value = HidConnectionState.Ready
            // Host that was "virtually plugged" before: reconnect automatically.
            if (pluggedDevice != null && hostDevice == null) {
                connect(pluggedDevice)
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    hostDevice = device
                    _state.value = HidConnectionState.Connected(device.toHost())
                    _lastConnectedAddress.value = device.address
                }
                BluetoothProfile.STATE_CONNECTING ->
                    _state.value = HidConnectionState.Connecting(device.toHost())
                BluetoothProfile.STATE_DISCONNECTING ->
                    _state.value = HidConnectionState.Disconnecting(device.toHost())
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (hostDevice == null || hostDevice?.address == device.address) {
                        hostDevice = null
                        _state.value = readyOrIdle()
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val hid = hidDevice ?: return
            try {
                if (type == BluetoothHidDevice.REPORT_TYPE_INPUT) {
                    hid.replyReport(device, type, id, HidDescriptor.EMPTY_REPORT.copyOf())
                } else {
                    hid.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "onGetReport reply denied", e)
            }
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray?) {
            // LED output reports (Caps/Num Lock) — acknowledge so strict hosts don't time out.
            try {
                hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
            } catch (e: SecurityException) {
                Log.w(TAG, "onSetReport ack denied", e)
            }
        }

        override fun onSetProtocol(device: BluetoothDevice, protocol: Byte) {
            // Boot and Report protocol share the same 8-byte layout; nothing to switch.
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            if (hostDevice?.address == device.address) {
                hostDevice = null
                _state.value = readyOrIdle()
            }
        }
    }

    private fun readyOrIdle(): HidConnectionState = when {
        !isBluetoothEnabled -> HidConnectionState.BluetoothOff
        isRegistered -> HidConnectionState.Ready
        else -> HidConnectionState.Idle
    }

    // ---------------------------------------------------------------------------------
    // Adapter / bond broadcasts
    // ---------------------------------------------------------------------------------

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                        BluetoothAdapter.STATE_ON -> if (started) start()
                        BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> {
                            synchronized(this@BluetoothHidManager) { releaseProxy() }
                            _state.value = HidConnectionState.BluetoothOff
                        }
                    }
                    refreshBondedDevices()
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> refreshBondedDevices()
            }
        }
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            appContext, bluetoothReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    // ---------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------

    private fun BluetoothDevice.toHost(): HostDevice {
        val (n, isPc) = try {
            (name ?: address) to (bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.COMPUTER)
        } catch (e: SecurityException) {
            address to false
        }
        return HostDevice(name = n, address = address, isComputer = isPc)
    }

    private fun BluetoothHidDevice.safeConnectedDevices(): List<BluetoothDevice> = try {
        connectedDevices
    } catch (e: SecurityException) {
        emptyList()
    }

    companion object {
        private const val TAG = "BluetoothHidManager"
        const val SDP_NAME = "BT Barcode Scanner"
        const val SDP_DESCRIPTION = "Wireless HID Barcode Scanner"
        const val SDP_PROVIDER = "BTScanner"
    }
}
