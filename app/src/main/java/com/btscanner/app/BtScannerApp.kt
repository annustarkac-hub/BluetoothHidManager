package com.btscanner.app

import android.app.Application
import com.btscanner.app.bluetooth.BluetoothHidManager
import com.btscanner.app.data.SettingsRepository

/** Process-wide singletons (manual DI). */
class BtScannerApp : Application() {
    val hidManager: BluetoothHidManager by lazy { BluetoothHidManager(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
}
