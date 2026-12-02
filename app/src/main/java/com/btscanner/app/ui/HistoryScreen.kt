package com.btscanner.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.btscanner.app.data.ScanRecord
import com.btscanner.app.ui.components.BtIcon
import com.btscanner.app.ui.components.IconTile
import com.btscanner.app.ui.components.ScreenHeader
import com.btscanner.app.ui.components.SectionCard
import com.btscanner.app.ui.theme.BtScannerTheme
import com.btscanner.app.ui.theme.BtTheme
import com.btscanner.app.ui.theme.MonoStyles
import com.btscanner.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryRoute(viewModel: HistoryViewModel = viewModel()) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    HistoryScreen(
        records = records,
        snackbarHostState = snackbar,
        onCopy = {
            copyToClipboard(context, it.value)
            // Android 13+ shows its own clipboard confirmation.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) scope.launch { snackbar.showSnackbar("Copied") }
        },
        onSend = viewModel::resend,
        onClear = viewModel::clear
    )
}

@Composable
fun HistoryScreen(
    records: List<ScanRecord>,
    snackbarHostState: SnackbarHostState,
    onCopy: (ScanRecord) -> Unit,
    onSend: (ScanRecord) -> Unit,
    onClear: () -> Unit,
    timeFormat: DateFormat = remember { DateFormat.getTimeInstance(DateFormat.MEDIUM) },
) {
    var confirmClear by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "History",
                subtitle = if (records.isEmpty()) "Your last 50 scans appear here" else "${records.size} of 50 recent scans"
            ) {
                if (records.isNotEmpty()) {
                    IconButton(onClick = { confirmClear = true }) {
                        Icon(BtIcon.DeleteSweep.vector, contentDescription = "Clear history", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (records.isEmpty()) {
                EmptyHistory()
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, bottom = Spacing.xxxl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    items(records, key = { "${it.timestampMs}-${it.value}" }) { record ->
                        HistoryRow(
                            record = record,
                            time = timeFormat.format(Date(record.timestampMs)),
                            onCopy = { onCopy(record) },
                            onSend = { onSend(record) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(Spacing.lg))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            icon = { Icon(BtIcon.DeleteSweep.vector, contentDescription = null, tint = BtTheme.colors.danger) },
            title = { Text("Clear history?") },
            text = { Text("All ${records.size} saved scans will be removed from this phone.") },
            confirmButton = {
                TextButton(onClick = { onClear(); confirmClear = false }) { Text("Clear", color = BtTheme.colors.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

private fun isTwoD(format: String) = format in setOf("QR_CODE", "DATA_MATRIX", "PDF417", "AZTEC")

@Composable
private fun HistoryRow(record: ScanRecord, time: String, onCopy: () -> Unit, onSend: () -> Unit, modifier: Modifier = Modifier) {
    SectionCard(modifier = modifier, contentPadding = PaddingValues(start = Spacing.md, end = Spacing.xs, top = Spacing.md, bottom = Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = when {
                    record.format == "MANUAL" -> BtIcon.Keyboard
                    isTwoD(record.format) -> BtIcon.QrCode
                    else -> BtIcon.Barcode
                },
                tint = if (record.sentToPc) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                container = if (record.sentToPc) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(record.value, style = MonoStyles.value.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Spacing.xxs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        record.format.replace('_', '-'),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(6.dp))
                            .padding(horizontal = Spacing.sm - Spacing.xxs, vertical = Spacing.xxs)
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!record.sentToPc) {
                        Spacer(Modifier.width(Spacing.sm))
                        Text("· not sent", style = MaterialTheme.typography.bodySmall, color = BtTheme.colors.pending)
                    }
                }
            }
            IconButton(onClick = onCopy) {
                Icon(BtIcon.Copy.vector, contentDescription = "Copy ${record.value}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onSend) {
                Icon(BtIcon.Send.vector, contentDescription = "Send ${record.value} to PC", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun EmptyHistory() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconTile(BtIcon.History, size = 72.dp)
        Spacer(Modifier.height(Spacing.lg))
        Text("No scans yet", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.xs))
        Text(
            "Scanned barcodes are kept here so you can copy or resend them.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(96.dp))
    }
}

private fun copyToClipboard(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("barcode", text))
}

internal val PreviewRecords = listOf(
    ScanRecord("8901030865278", "EAN_13", 1_733_131_268_000, true),
    ScanRecord("https://upi.example/pay?pa=shop@bank", "QR_CODE", 1_733_131_201_000, true),
    ScanRecord("INV-2024-00981", "CODE_128", 1_733_131_150_000, true),
    ScanRecord("012345678905", "UPC_A", 1_733_131_101_000, false),
    ScanRecord("TORN-LABEL-42", "MANUAL", 1_733_131_020_000, true),
)

@Preview(widthDp = 390, heightDp = 780, backgroundColor = 0xFF090C12, showBackground = true)
@Composable
private fun HistoryPreview() = BtScannerTheme {
    HistoryScreen(PreviewRecords, SnackbarHostState(), {}, {}, {})
}
