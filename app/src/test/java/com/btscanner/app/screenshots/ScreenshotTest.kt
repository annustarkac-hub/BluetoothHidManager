package com.btscanner.app.screenshots

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.btscanner.app.R
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.bluetooth.HostDevice
import com.btscanner.app.data.AppSettings
import com.btscanner.app.data.ScanMode
import com.btscanner.app.data.ScanRecord
import com.btscanner.app.ui.BtNavigationBar
import com.btscanner.app.ui.ConnectionScreen
import com.btscanner.app.ui.FakeCameraFeed
import com.btscanner.app.ui.HistoryScreen
import com.btscanner.app.ui.PermissionGateScreen
import com.btscanner.app.ui.PermissionItem
import com.btscanner.app.ui.ScannerScreen
import com.btscanner.app.ui.SettingsScreen
import com.btscanner.app.ui.Tab
import com.btscanner.app.ui.components.AppLogo
import com.btscanner.app.ui.components.BtIcon
import com.btscanner.app.ui.theme.BtScannerTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.text.DateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Renders every screen on the JVM. Opt-in: `./gradlew testDebugUnitTest -Pscreenshots`
 * writes PNGs to `screenshots/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class ScreenshotTest {

    private fun out(name: String) =
        File(System.getProperty("roborazzi.output.dir") ?: "build/screenshots", "$name.png").path

    private val pc = HostDevice("Billing-Counter-PC", "A4:C3:F0:85:1D:22", isComputer = true)
    private val devices = listOf(
        pc,
        HostDevice("DESKTOP-7Q2KLM", "3C:58:C2:19:AE:07", isComputer = true),
        HostDevice("Galaxy Buds2", "E8:7F:6B:44:90:1C", isComputer = false),
    )

    @Composable
    private fun WithNav(tab: Tab, content: @Composable () -> Unit) = BtScannerTheme {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.weight(1f)) { content() }
            BtNavigationBar(currentRoute = tab.route, onSelect = {})
        }
    }

    private fun scanner(name: String, mode: ScanMode, connected: Boolean, last: ScanRecord?, tick: Int, trigger: Boolean = false) =
        captureRoboImage(out(name)) {
            WithNav(Tab.SCANNER) {
                ScannerScreen(
                    connection = if (connected) HidConnectionState.Connected(pc) else HidConnectionState.Ready,
                    hasCameraPermission = true, oneDimensionalOnly = false, scanMode = mode,
                    lastScan = last, scanTick = tick, triggerActive = trigger, torchOn = false, torchAvailable = true,
                    snackbarHostState = SnackbarHostState(),
                    onRequestCamera = {}, onOpenConnect = {}, onToggleFormat = {}, onToggleTorch = {}, onModeChange = {},
                    onResend = {}, onManualSend = {}, onTriggerPress = {}, onTriggerRelease = {},
                    camera = { FakeCameraFeed() }
                )
            }
        }

    @Test fun scannerContinuous() =
        scanner("01_scanner_auto", ScanMode.CONTINUOUS, true, ScanRecord("8901030865278", "EAN_13", 1L, true), 0)

    @Test fun scannerTrigger() =
        scanner("02_scanner_trigger", ScanMode.TRIGGER, false, null, 0)

    @Test fun connectionConnected() = captureRoboImage(out("03_connect_connected")) {
        WithNav(Tab.CONNECT) {
            ConnectionScreen(
                HidConnectionState.Connected(pc), devices, null, false, SnackbarHostState(),
                {}, {}, {}, {}, {}, {}
            )
        }
    }

    @Test fun connectionReady() = captureRoboImage(out("04_connect_ready")) {
        WithNav(Tab.CONNECT) {
            ConnectionScreen(HidConnectionState.Ready, devices, pc, false, SnackbarHostState(), {}, {}, {}, {}, {}, {})
        }
    }

    @Test fun connectionEmptyBtOff() = captureRoboImage(out("05_connect_bt_off")) {
        WithNav(Tab.CONNECT) {
            ConnectionScreen(HidConnectionState.BluetoothOff, emptyList(), null, false, SnackbarHostState(), {}, {}, {}, {}, {}, {})
        }
    }

    @Test fun history() = captureRoboImage(out("06_history")) {
        val fmt = DateFormat.getTimeInstance(DateFormat.MEDIUM, Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Kolkata") }
        WithNav(Tab.HISTORY) {
            HistoryScreen(
                records = listOf(
                    ScanRecord("8901030865278", "EAN_13", 1_733_131_268_000, true),
                    ScanRecord("https://upi.example/pay?pa=shop@bank", "QR_CODE", 1_733_131_201_000, true),
                    ScanRecord("INV-2024-00981", "CODE_128", 1_733_131_150_000, true),
                    ScanRecord("012345678905", "UPC_A", 1_733_131_101_000, false),
                    ScanRecord("TORN-LABEL-42", "MANUAL", 1_733_131_020_000, true),
                ),
                snackbarHostState = SnackbarHostState(), onCopy = {}, onSend = {}, onClear = {}, timeFormat = fmt
            )
        }
    }

    @Test fun historyEmpty() = captureRoboImage(out("07_history_empty")) {
        WithNav(Tab.HISTORY) { HistoryScreen(emptyList(), SnackbarHostState(), {}, {}, {}) }
    }

    @Test fun settings() = captureRoboImage(out("08_settings")) {
        WithNav(Tab.SETTINGS) { SettingsScreen(AppSettings(), {}, {}, {}, {}, {}, {}, {}) }
    }

    @Test fun permissions() = captureRoboImage(out("09_permissions")) {
        BtScannerTheme {
            PermissionGateScreen(
                items = listOf(
                    PermissionItem(BtIcon.Bluetooth, "Bluetooth", "Pair with your PC and type as a keyboard", true),
                    PermissionItem(BtIcon.BarcodeScanner, "Camera", "Read barcodes — decoded on this phone", false),
                    PermissionItem(BtIcon.Info, "Notifications", "Show connection status while you work", false),
                ),
                showSettingsShortcut = false, onGrant = {}, onOpenSettings = {}
            )
        }
    }

    @Test fun launcherIcon() = captureRoboImage(out("10_launcher_icon")) {
        BtScannerTheme {
            Row(
                Modifier.background(Color(0xFF2B2F36)).padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circle mask (Pixel)
                Box(Modifier.size(160.dp).clip(CircleShape)) {
                    val layer = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
                    Image(painterResource(R.drawable.ic_launcher_background), null, layer)
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, layer)
                }
                AppLogo(size = 160.dp) // squircle
                // Android 13 themed icon (monochrome layer tinted by the system)
                Box(Modifier.size(160.dp).clip(CircleShape).background(Color(0xFFD3E3FD))) {
                    Image(
                        painterResource(R.drawable.ic_launcher_monochrome), null,
                        Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
                        colorFilter = ColorFilter.tint(Color(0xFF0B3A73))
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppLogo(size = 56.dp)
                    Text("BT Scanner", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
