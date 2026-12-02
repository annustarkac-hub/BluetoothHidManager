package com.btscanner.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.btscanner.app.BuildConfig
import com.btscanner.app.data.AppSettings
import com.btscanner.app.data.SuffixType
import com.btscanner.app.ui.components.BtIcon
import com.btscanner.app.ui.components.IconTile
import com.btscanner.app.ui.components.ScreenHeader
import com.btscanner.app.ui.components.SectionCard
import com.btscanner.app.ui.components.SectionLabel
import com.btscanner.app.ui.components.SegmentedToggle
import com.btscanner.app.ui.theme.BtScannerTheme
import com.btscanner.app.ui.theme.BtTheme
import com.btscanner.app.ui.theme.Spacing
import kotlin.math.roundToLong

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = viewModel()) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    SettingsScreen(
        settings = s,
        onSuffix = { viewModel.setSuffix(it) },
        onKeystrokeDelay = { viewModel.setKeystrokeDelay(it) },
        onCooldown = { viewModel.setCooldown(it) },
        onOneDOnly = { viewModel.setOneDOnly(it) },
        onBeep = { viewModel.setBeep(it) },
        onVibration = { viewModel.setVibration(it) },
        onAutoReconnect = { viewModel.setAutoReconnect(it) }
    )
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSuffix: (SuffixType) -> Unit,
    onKeystrokeDelay: (Long) -> Unit,
    onCooldown: (Long) -> Unit,
    onOneDOnly: (Boolean) -> Unit,
    onBeep: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit,
    onAutoReconnect: (Boolean) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(title = "Settings", subtitle = "Tune typing and scanning for your PC")
        Column(
            Modifier.padding(start = Spacing.gutter, end = Spacing.gutter, bottom = Spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            SectionLabel("Typing")
            SectionCard {
                SettingTitle(BtIcon.KeyboardReturn, "Key after each scan", "Sent after the barcode text")
                Spacer(Modifier.height(Spacing.md))
                SegmentedToggle(
                    options = SuffixType.entries.map { it.label },
                    selectedIndex = settings.suffix.ordinal,
                    onSelect = { onSuffix(SuffixType.entries[it]) },
                    modifier = Modifier.fillMaxWidth()
                )
                Divider()
                var delay by remember(settings.keystrokeDelayMs) { mutableFloatStateOf(settings.keystrokeDelayMs.toFloat()) }
                SettingTitle(BtIcon.Speed, "Typing speed", "Raise if characters go missing on the PC", value = "${delay.roundToLong()} ms")
                Slider(
                    value = delay,
                    onValueChange = { delay = it },
                    onValueChangeFinished = { onKeystrokeDelay(delay.roundToLong()) },
                    valueRange = 10f..60f,
                    steps = 9,
                    colors = sliderColors()
                )
                RangeLabels("Fast", "Safe")
            }

            Spacer(Modifier.height(Spacing.md))
            SectionLabel("Scanning")
            SectionCard {
                var cooldown by remember(settings.sameBarcodeCooldownMs) { mutableFloatStateOf(settings.sameBarcodeCooldownMs / 1000f) }
                SettingTitle(BtIcon.Timer, "Duplicate cooldown", "Same barcode must leave view this long", value = "%.1f s".format(cooldown))
                Slider(
                    value = cooldown,
                    onValueChange = { cooldown = it },
                    onValueChangeFinished = { onCooldown((cooldown * 1000).roundToLong()) },
                    valueRange = 0.5f..3.0f,
                    steps = 4,
                    colors = sliderColors()
                )
                RangeLabels("0.5 s", "3.0 s")
                Divider()
                SwitchSetting(BtIcon.Barcode, "1D barcodes only", "Ignore QR codes, e.g. UPI stickers at the counter", settings.oneDimensionalOnly, onOneDOnly)
            }

            Spacer(Modifier.height(Spacing.md))
            SectionLabel("Feedback")
            SectionCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                SwitchSetting(BtIcon.VolumeUp, "Beep", null, settings.beepEnabled, onBeep)
                Divider(vertical = Spacing.xs)
                SwitchSetting(BtIcon.Vibration, "Vibration", null, settings.vibrationEnabled, onVibration)
            }

            Spacer(Modifier.height(Spacing.md))
            SectionLabel("Connection")
            SectionCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                SwitchSetting(BtIcon.AutoRenew, "Auto-reconnect", "Rejoin the last PC when Bluetooth is ready", settings.autoReconnect, onAutoReconnect)
            }

            Spacer(Modifier.height(Spacing.xl))
            Text(
                "BT Barcode Scanner ${BuildConfig.VERSION_NAME} · works offline",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f),
    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
)

@Composable
private fun Divider(vertical: androidx.compose.ui.unit.Dp = Spacing.lg) {
    HorizontalDivider(Modifier.padding(vertical = vertical), color = BtTheme.colors.hairline)
}

@Composable
private fun SettingTitle(icon: BtIcon, title: String, subtitle: String?, value: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, size = 36.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (value != null) {
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
            )
        }
    }
}

@Composable
private fun RangeLabels(start: String, end: String) {
    Row {
        Text(start, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(end, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchSetting(icon: BtIcon, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, size = 36.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        Switch(
            checked = checked,
            onCheckedChange = null, // row handles the toggle (bigger touch target, one a11y node)
            colors = SwitchDefaults.colors(
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Preview(widthDp = 390, heightDp = 1100, backgroundColor = 0xFF090C12, showBackground = true)
@Composable
private fun SettingsPreview() = BtScannerTheme {
    SettingsScreen(AppSettings(oneDimensionalOnly = true), {}, {}, {}, {}, {}, {}, {})
}
