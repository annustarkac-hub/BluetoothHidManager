package com.btscanner.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.btscanner.app.BuildConfig
import com.btscanner.app.data.SuffixType
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    val s by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text("Settings") }) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Section("Auto-Suffix after Scan") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SuffixType.entries.forEachIndexed { i, type ->
                        SegmentedButton(
                            selected = s.suffix == type,
                            onClick = { viewModel.setSuffix(type) },
                            shape = SegmentedButtonDefaults.itemShape(i, SuffixType.entries.size)
                        ) { Text(type.label) }
                    }
                }
            }

            Section("Typing Speed (Keystroke Delay)") {
                // Local slider state so dragging is smooth; persisted when the drag ends.
                var delay by remember(s.keystrokeDelayMs) { mutableFloatStateOf(s.keystrokeDelayMs.toFloat()) }
                Text("${delay.roundToLong()} ms", fontWeight = FontWeight.Bold)
                Slider(
                    value = delay,
                    onValueChange = { delay = it },
                    onValueChangeFinished = { viewModel.setKeystrokeDelay(delay.roundToLong()) },
                    valueRange = 10f..60f,
                    steps = 9
                )
                Row {
                    Text("Fast", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("Safe / Slow", style = MaterialTheme.typography.bodySmall)
                }
                Hint("If characters go missing or repeat on your PC, move this towards Safe.")
            }

            Section("Duplicate Cooldown (Continuous Mode)") {
                var cooldown by remember(s.sameBarcodeCooldownMs) {
                    mutableFloatStateOf(s.sameBarcodeCooldownMs / 1000f)
                }
                Text("%.1f s".format(cooldown), fontWeight = FontWeight.Bold)
                Slider(
                    value = cooldown,
                    onValueChange = { cooldown = it },
                    onValueChangeFinished = { viewModel.setCooldown((cooldown * 1000).roundToLong()) },
                    valueRange = 0.5f..3.0f,
                    steps = 4
                )
                Hint("The same barcode is typed again only after it has been out of view this long.")
            }

            Section("Barcode Formats") {
                SwitchRow(
                    "1D Barcodes Only",
                    "Ignore QR / 2D codes (e.g. UPI stickers at the counter)",
                    s.oneDimensionalOnly,
                    viewModel::setOneDOnly
                )
            }

            Section("Feedback") {
                SwitchRow("Beep Sound", null, s.beepEnabled, viewModel::setBeep)
                HorizontalDivider()
                SwitchRow("Vibration", null, s.vibrationEnabled, viewModel::setVibration)
            }

            Section("Connection") {
                SwitchRow(
                    "Auto-Reconnect",
                    "Reconnect to the last PC automatically when Bluetooth is ready",
                    s.autoReconnect,
                    viewModel::setAutoReconnect
                )
            }

            Text(
                "BT Barcode Scanner v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (subtitle != null) Hint(subtitle)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
