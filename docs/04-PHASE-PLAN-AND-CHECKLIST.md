# 04 — 5-Phase Execution Plan & Verification Checklist

Execute one phase at a time in Claude Code. Do NOT jump ahead until the current phase compiles cleanly (`./gradlew assembleDebug`).

## Phase 1: Project Bootstrap & Permissions
- [ ] Scaffold Gradle Kotlin DSL Android project (`minSdk = 28`, `targetSdk = 35`, `compileSdk = 35`, package `com.btscanner.app`).
- [ ] Add `libs.versions.toml` with Compose BOM, Material 3, CameraX, ML Kit Barcode Scanning `17.3.0`, DataStore, Coroutines.
- [ ] Configure `AndroidManifest.xml` with API 28–30 vs API 31+ Bluetooth permissions, Camera, Vibrate, Notifications, and `HidForegroundService` (`connectedDevice`).
- [ ] Implement `PermissionGateScreen.kt` requesting only missing permissions cleanly.
- [ ] **Build Gate:** `./gradlew assembleDebug` succeeds with zero errors.

## Phase 2: Bluetooth HID Keyboard Engine
- [ ] Copy/integrate `reference/HidDescriptor.kt` and `reference/HidKeyMapper.kt` into `com.btscanner.app.bluetooth`.
- [ ] Implement `BluetoothHidManager.kt` (profile proxy, `registerApp`, `connect`, `disconnect`, Mutex-protected `sendText`, stuck-key `finally` cleanup, OEM HID unsupported detection).
- [ ] Implement `HidForegroundService.kt` with persistent status notification and Disconnect action.
- [ ] Build `ConnectionScreen.kt` with Discoverable button, bonded devices list, status badge, and **"Test Type 'HELLO-123'"** button.
- [ ] Add unit tests for `HidKeyMapper` covering digits, uppercase, lowercase, all Shift symbols, Enter, and Tab.
- [ ] **Build Gate:** `./gradlew testDebugUnitTest assembleDebug` passes.
- [ ] **Hardware Check:** Pair Android phone with Windows/macOS/Linux PC, open Notepad, press Test Type, confirm `HELLO-123` + newline appears with zero dropped chars.

## Phase 3: CameraX + ML Kit Barcode Scanner
- [ ] Implement `BarcodeAnalyzer.kt` (`STRATEGY_KEEP_ONLY_LATEST`, `imageProxy.close()` guaranteed).
- [ ] Implement `ScanDebouncer.kt` + unit tests for cooldown and duplicate filtering.
- [ ] Implement `FeedbackHelper.kt` (short crisp beep + haptic vibration).
- [ ] Build `ScannerScreen.kt` with live preview, reticle overlay, green scan flash, torch toggle, `FLAG_KEEP_SCREEN_ON`, Continuous vs Trigger (Gun) mode, and live HID typing on decode.
- [ ] **Build Gate:** `./gradlew testDebugUnitTest assembleDebug` passes.
- [ ] **Hardware Check:** Scan a retail EAN-13 packet and a QR code while Excel/Notepad is open on PC. Verify instant typing + Enter.

## Phase 4: Production UI, History & Settings
- [ ] Implement `SettingsRepository.kt` (DataStore) and `ScanHistoryStore.kt` (last 50 scans persisted).
- [ ] Wire `SettingsScreen.kt` (Suffix Enter/Tab/None, Keystroke Delay 10–60ms, Cooldown 0.5–3.0s, 1D-only vs 1D+2D toggle, Beep/Vibrate).
- [ ] Wire `HistoryScreen.kt` (list, Copy, 1-tap Resend to PC, Clear All) and Manual Send dialog on `ScannerScreen`.
- [ ] Wire auto-remember last connected PC address + 1-tap Reconnect banner.
- [ ] **Build Gate:** `./gradlew testDebugUnitTest assembleDebug` passes.
- [ ] **Hardware Check:** Scan 5 different items continuously into Excel; verify cursor moves down row by row without duplicates or missed digits.

## Phase 5: Polish, Edge Cases & Release APK
- [ ] Verify clean recovery on PC sleep, Bluetooth toggle off/on, and phone screen rotation.
- [ ] Add `proguard-rules.pro` rules for ML Kit and Kotlin Coroutines/DataStore if minifyEnabled is turned on.
- [ ] Configure release build variant (`isShrinkResources = true`, `isMinifyEnabled = true`, debug-key fallback or keystore env vars).
- [ ] Generate signed/unsigned Release APK via `./gradlew assembleRelease` and confirm final APK size and installation.
