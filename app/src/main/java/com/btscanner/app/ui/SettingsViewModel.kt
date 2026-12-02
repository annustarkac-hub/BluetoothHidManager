package com.btscanner.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.btscanner.app.BtScannerApp
import com.btscanner.app.data.AppSettings
import com.btscanner.app.data.SuffixType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as BtScannerApp).settingsRepository

    val settings: StateFlow<AppSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setSuffix(v: SuffixType) = viewModelScope.launch { repo.setSuffix(v) }
    fun setKeystrokeDelay(v: Long) = viewModelScope.launch { repo.setKeystrokeDelayMs(v) }
    fun setCooldown(v: Long) = viewModelScope.launch { repo.setSameBarcodeCooldownMs(v) }
    fun setOneDOnly(v: Boolean) = viewModelScope.launch { repo.setOneDimensionalOnly(v) }
    fun setBeep(v: Boolean) = viewModelScope.launch { repo.setBeepEnabled(v) }
    fun setVibration(v: Boolean) = viewModelScope.launch { repo.setVibrationEnabled(v) }
    fun setAutoReconnect(v: Boolean) = viewModelScope.launch { repo.setAutoReconnect(v) }
}
