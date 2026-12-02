package com.btscanner.app.data

/** One decoded barcode, newest-first in [ScanHistoryStore]. */
data class ScanRecord(
    val value: String,
    val format: String,
    val timestampMs: Long,
    val sentToPc: Boolean
)
