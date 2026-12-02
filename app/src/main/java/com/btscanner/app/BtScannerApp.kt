package com.btscanner.app

import android.app.Application
import com.btscanner.app.bluetooth.BluetoothHidManager
import com.btscanner.app.data.ScanHistoryStore
import com.btscanner.app.data.SettingsRepository
import com.btscanner.app.scanner.ScanDispatcher

/** Process-wide singletons (manual DI). */
class BtScannerApp : Application() {
    val hidManager: BluetoothHidManager by lazy { BluetoothHidManager(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val historyStore: ScanHistoryStore by lazy { ScanHistoryStore(this) }
    val scanDispatcher: ScanDispatcher by lazy {
        ScanDispatcher(hidManager, settingsRepository, historyStore)
    }
}
