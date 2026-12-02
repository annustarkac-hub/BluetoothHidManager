package com.btscanner.app.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.btscanner.app.BtScannerApp
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.data.AppSettings
import com.btscanner.app.data.ScanMode
import com.btscanner.app.data.ScanRecord
import com.btscanner.app.scanner.BarcodeAnalyzer
import com.btscanner.app.scanner.FeedbackHelper
import com.btscanner.app.scanner.ScanDebouncer
import com.btscanner.app.scanner.ScanDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BtScannerApp
    private val dispatcher = app.scanDispatcher
    private val settingsRepo = app.settingsRepository
    private val feedback = FeedbackHelper(application)
    private val debouncer = ScanDebouncer()

    val connection: StateFlow<HidConnectionState> = app.hidManager.state
    val settings: StateFlow<AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _lastScan = MutableStateFlow<ScanRecord?>(null)
    val lastScan: StateFlow<ScanRecord?> = _lastScan.asStateFlow()

    /** Increments on every accepted scan; the UI flashes the reticle green. */
    private val _scanTick = MutableStateFlow(0)
    val scanTick: StateFlow<Int> = _scanTick.asStateFlow()

    private val _triggerHeld = MutableStateFlow(false)
    val triggerHeld: StateFlow<Boolean> = _triggerHeld.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val analyzer = BarcodeAnalyzer(
        isListening = { debouncer.isListening(now()) },
        onBarcode = ::onBarcode
    )

    init {
        viewModelScope.launch {
            settings.collect { s ->
                debouncer.sameBarcodeCooldownMs = s.sameBarcodeCooldownMs
                debouncer.mode = s.scanMode
                analyzer.oneDimensionalOnly = s.oneDimensionalOnly
            }
        }
    }

    private fun now() = SystemClock.elapsedRealtime()

    private fun onBarcode(value: String, format: String) {
        if (!debouncer.accept(value, now())) return
        _triggerHeld.value = false
        val s = settings.value
        _scanTick.value++
        viewModelScope.launch {
            val connected = connection.value is HidConnectionState.Connected
            if (connected) feedback.success(s.beepEnabled, s.vibrationEnabled) else feedback.error(s.vibrationEnabled)
            _lastScan.value = ScanRecord(value, format, System.currentTimeMillis(), sentToPc = false)
            val outcome = dispatcher.dispatch(value, format)
            _lastScan.value = _lastScan.value?.copy(sentToPc = outcome == ScanDispatcher.Outcome.SENT)
            report(outcome)
        }
    }

    fun resendLast() {
        val last = _lastScan.value ?: return
        send(last.value, last.format, addToHistory = false)
    }

    fun manualSend(text: String) {
        if (text.isBlank()) return
        send(text, "MANUAL", addToHistory = true)
    }

    private fun send(value: String, format: String, addToHistory: Boolean) {
        viewModelScope.launch {
            val outcome = dispatcher.dispatch(value, format, addToHistory)
            if (outcome != ScanDispatcher.Outcome.SENT) feedback.error(settings.value.vibrationEnabled)
            report(outcome, successMessage = "Sent to PC")
        }
    }

    private suspend fun report(outcome: ScanDispatcher.Outcome, successMessage: String? = null) {
        when (outcome) {
            ScanDispatcher.Outcome.SENT -> successMessage?.let { _messages.send(it) }
            ScanDispatcher.Outcome.NOT_CONNECTED -> _messages.send("Not connected to PC")
            ScanDispatcher.Outcome.FAILED -> _messages.send("Typing failed — connection lost?")
        }
    }

    fun setScanMode(mode: ScanMode) {
        viewModelScope.launch { settingsRepo.setScanMode(mode) }
    }

    fun toggleFormatFilter() {
        viewModelScope.launch { settingsRepo.setOneDimensionalOnly(!settings.value.oneDimensionalOnly) }
    }

    fun onTriggerPressed() {
        debouncer.onTriggerPressed(now())
        _triggerHeld.value = true
    }

    fun onTriggerReleased() {
        debouncer.onTriggerReleased(now())
        _triggerHeld.value = debouncer.isListening(now())
        if (_triggerHeld.value) {
            // Tap mode: clear the "armed" indicator when the tap window expires.
            viewModelScope.launch {
                kotlinx.coroutines.delay(ScanDebouncer.DEFAULT_TAP_ARM_WINDOW_MS + 50)
                _triggerHeld.value = debouncer.isListening(now())
            }
        }
    }

    override fun onCleared() {
        analyzer.close()
        feedback.release()
        super.onCleared()
    }
}
