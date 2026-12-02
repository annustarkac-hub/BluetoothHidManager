package com.btscanner.app.scanner

import com.btscanner.app.bluetooth.BluetoothHidManager
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.data.ScanHistoryStore
import com.btscanner.app.data.ScanRecord
import com.btscanner.app.data.SettingsRepository
import kotlinx.coroutines.flow.first

/**
 * Single path for "type this value on the PC": used by live scans, History resend and
 * Manual Send. Applies the current suffix / keystroke delay and records history.
 */
class ScanDispatcher(
    private val hidManager: BluetoothHidManager,
    private val settingsRepository: SettingsRepository,
    private val historyStore: ScanHistoryStore
) {
    enum class Outcome { SENT, NOT_CONNECTED, FAILED }

    suspend fun dispatch(value: String, format: String, addToHistory: Boolean = true): Outcome {
        val connected = hidManager.state.value is HidConnectionState.Connected
        val outcome = if (!connected) {
            Outcome.NOT_CONNECTED
        } else {
            val s = settingsRepository.settings.first()
            val result = hidManager.sendText(value, s.suffix, s.keystrokeDelayMs)
            if (result.success) Outcome.SENT else Outcome.FAILED
        }
        if (addToHistory) {
            historyStore.add(
                ScanRecord(
                    value = value,
                    format = format,
                    timestampMs = System.currentTimeMillis(),
                    sentToPc = outcome == Outcome.SENT
                )
            )
        }
        return outcome
    }
}
