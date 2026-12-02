package com.btscanner.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.btscanner.app.BtScannerApp
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.bluetooth.HidForegroundService
import com.btscanner.app.bluetooth.HostDevice
import com.btscanner.app.data.AppSettings
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ConnectionViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BtScannerApp
    private val manager = app.hidManager

    val state: StateFlow<HidConnectionState> = manager.state
    val bondedDevices: StateFlow<List<HostDevice>> = manager.bondedDevices
    val settings: StateFlow<AppSettings> = app.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun refresh() {
        // (Re)start the foreground service: it may have been stopped from the notification.
        HidForegroundService.start(getApplication())
        manager.start()
        manager.refreshBondedDevices()
    }

    fun connect(device: HostDevice) {
        if (!manager.connect(device.address)) {
            _messages.trySend("Could not start connection to ${device.name}")
        }
    }

    fun disconnect() {
        manager.disconnect()
    }

    fun testType() {
        if (_isTyping.value) return
        if (manager.state.value !is HidConnectionState.Connected) {
            _messages.trySend("Not connected to PC")
            return
        }
        _isTyping.value = true
        viewModelScope.launch {
            try {
                val s = settings.value
                val result = manager.sendText(TEST_TEXT, s.suffix, s.keystrokeDelayMs)
                val retryNote = if (result.retries > 0) " (${result.retries} Bluetooth retries)" else ""
                _messages.send(
                    if (result.success) "Typed \"$TEST_TEXT\" on PC$retryNote"
                    else "Typing failed — connection lost?$retryNote"
                )
            } finally {
                _isTyping.value = false
            }
        }
    }

    companion object {
        const val TEST_TEXT = "TEST-12345"
    }
}
