package com.btscanner.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.btscanner.app.BtScannerApp
import com.btscanner.app.data.ScanRecord
import com.btscanner.app.scanner.ScanDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BtScannerApp

    val records: StateFlow<List<ScanRecord>> = app.historyStore.records
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun resend(record: ScanRecord) {
        viewModelScope.launch {
            val msg = when (app.scanDispatcher.dispatch(record.value, record.format, addToHistory = false)) {
                ScanDispatcher.Outcome.SENT -> "Sent \"${record.value}\" to PC"
                ScanDispatcher.Outcome.NOT_CONNECTED -> "Not connected to PC"
                ScanDispatcher.Outcome.FAILED -> "Typing failed — connection lost?"
            }
            _messages.send(msg)
        }
    }

    fun clear() {
        viewModelScope.launch { app.historyStore.clear() }
    }
}
