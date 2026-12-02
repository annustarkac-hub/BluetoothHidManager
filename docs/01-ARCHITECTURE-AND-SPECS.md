# 01 — Architecture, Dependencies & Permissions Spec

## 1. Overview
The application emulates a physical Bluetooth HID Keyboard over Classic Bluetooth (HID Device Profile) while using the rear camera to decode 1D/2D barcodes in real time.

## 2. Package & Directory Layout
```text
app/src/main/java/com/btscanner/app/
├── MainActivity.kt
├── BtScannerApp.kt
├── bluetooth/
│   ├── HidDescriptor.kt          # 63-byte Boot Keyboard HID descriptor
│   ├── HidKeyMapper.kt           # ASCII char -> (Modifier, KeyCode)
│   ├── BluetoothHidManager.kt    # Profile proxy, registerApp, connect, sendText
│   ├── HidConnectionState.kt     # Sealed UI state for connection lifecycle
│   └── HidForegroundService.kt   # Keeps HID session alive while scanning
├── scanner/
│   ├── BarcodeAnalyzer.kt        # CameraX ImageAnalysis.Analyzer + ML Kit
│   ├── ScanDebouncer.kt          # Duplicate suppression + cooldown window
│   └── FeedbackHelper.kt         # ToneGenerator crisp beep + VibrationEffect
├── data/
│   ├── AppSettings.kt            # Settings data class + SuffixType + ScanMode enums
│   ├── SettingsRepository.kt     # Jetpack Preferences DataStore
│   ├── ScanRecord.kt             # Timestamped barcode history entry
│   └── ScanHistoryStore.kt       # Persisted last-50 scan history
└── ui/
    ├── theme/                    # Material 3 Dark/Light theme (high-contrast retail UI)
    ├── AppNavigation.kt          # Bottom nav / NavHost + Permission gate
    ├── PermissionGateScreen.kt   # Runtime permission handler for API 28-35
    ├── ConnectionScreen.kt       # Paired PCs, Discoverable trigger, status, test type
    ├── ScannerScreen.kt          # Live CameraX preview, reticle, torch, trigger/continuous
    ├── HistoryScreen.kt          # Last 50 scans + Copy + Resend to PC
    └── SettingsScreen.kt         # Suffix, typing delay, cooldown, beep, format filters
```

## 3. Gradle Configuration (`minSdk 28`, `targetSdk 35`, `compileSdk 35`)
Use Gradle Kotlin DSL with `libs.versions.toml`. Required libraries:
- **Kotlin & Coroutines:** `kotlinx-coroutines-android`
- **Jetpack Compose:** Compose BOM + `material3`, `material-icons-extended`, `navigation-compose`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`
- **CameraX:**
  - `androidx.camera:camera-core`
  - `androidx.camera:camera-camera2`
  - `androidx.camera:camera-lifecycle`
  - `androidx.camera:camera-view`
- **Barcode Engine (Offline Bundled):**
  - `com.google.mlkit:barcode-scanning:17.3.0`
- **Storage:**
  - `androidx.datastore:datastore-preferences`
- **Testing:**
  - `junit:junit`
  - `org.jetbrains.kotlinx:kotlinx-coroutines-test`

## 4. `AndroidManifest.xml` Requirements
```xml
<!-- Camera -->
<uses-feature android:name="android.hardware.camera" android:required="true" />
<uses-permission android:name="android.permission.CAMERA" />

<!-- Bluetooth Legacy (Android 9 - 11 / API 28 - 30) -->
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />

<!-- Bluetooth Modern (Android 12+ / API 31+) -->
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission
    android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" />
<uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE" />

<!-- Foreground Service & Feedback -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" />
<uses-permission android:name="android.permission.VIBRATE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```

Service declaration inside `<application>`:
```xml
<service
    android:name=".bluetooth.HidForegroundService"
    android:enabled="true"
    android:exported="false"
    android:foregroundServiceType="connectedDevice" />
```

## 5. Threading & Lifecycle Rules
- `HidForegroundService` holds the singleton/shared `BluetoothHidManager` instance so rotating the screen or switching tabs never drops the PC Bluetooth connection.
- CameraX binds to the `ScannerScreen` lifecycle owner so the camera releases cleanly when navigating to History or Settings while Bluetooth HID stays connected.
- `ScannerScreen` enables `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` while visible so the phone never sleeps mid-billing.
