# Ready-to-Use Claude Code Prompts (Phase-by-Phase)

Run these prompts one by one inside Claude Code from the root folder containing `CLAUDE.md`, `docs/`, and `reference/`.

---

## Prompt 1 — Phase 1 & Phase 2 (Starter Prompt)
```text
Read CLAUDE.md, docs/01-ARCHITECTURE-AND-SPECS.md, docs/02-HID-KEYBOARD-SPEC.md, and the reference files in reference/ carefully. Execute Phase 1 and Phase 2 first:
1. Initialize a clean Android Kotlin + Jetpack Compose project (Min SDK 28, Target SDK 35, package com.btscanner.app) with CameraX, ML Kit Barcode Scanning (17.3.0), and DataStore dependencies using Gradle Kotlin DSL and libs.versions.toml.
2. Implement the complete `bluetooth/` package using `reference/HidDescriptor.kt` and `reference/HidKeyMapper.kt`: 63-byte standard keyboard descriptor, full US-QWERTY key mapper (digits, letters, Shift symbols, Enter, Tab), Mutex-protected `BluetoothHidManager.kt` (with 20ms default key-down/key-up delay and OEM HID support check), and `HidForegroundService.kt`.
3. Build a working Permission Gate and Connection screen with runtime permissions (API 28-30 & API 31+ split), Discoverable trigger, paired PC selector, live connection badge, and a "Test Type to PC" button.
4. Write unit tests for `HidKeyMapper` and run `./gradlew testDebugUnitTest assembleDebug`. Fix all errors until the build passes cleanly before stopping.
```

---

## Prompt 2 — Phase 3 (CameraX + ML Kit Live Barcode Scanner)
```text
Read docs/03-SCANNER-AND-UI-SPEC.md and proceed with Phase 3:
1. Implement `scanner/BarcodeAnalyzer.kt` using CameraX (`STRATEGY_KEEP_ONLY_LATEST`) and bundled ML Kit Barcode Scanning (1D + 2D formats, guaranteed `imageProxy.close()`).
2. Implement `scanner/ScanDebouncer.kt` (same-barcode cooldown + global debounce) with unit tests, and `scanner/FeedbackHelper.kt` (short crisp beep + haptic vibration).
3. Build `ui/ScannerScreen.kt` with full-bleed CameraX preview, scanning reticle with green flash on decode, flashlight (torch) toggle, `FLAG_KEEP_SCREEN_ON`, Continuous vs Trigger (Push-to-Scan) mode, live PC connection pill, and direct HID typing to the connected PC.
4. Connect `ConnectionScreen` and `ScannerScreen` via bottom navigation so Bluetooth HID stays connected while switching tabs.
5. Run `./gradlew testDebugUnitTest assembleDebug` and verify zero errors.
```

---

## Prompt 3 — Phase 4 (Settings, History, Manual Send & Persistence)
```text
Read docs/03-SCANNER-AND-UI-SPEC.md and docs/04-PHASE-PLAN-AND-CHECKLIST.md and proceed with Phase 4:
1. Implement `data/SettingsRepository.kt` (Jetpack DataStore) for Auto-Suffix (Enter/Tab/None), Keystroke Delay (10-60ms), Duplicate Cooldown (0.5-3.0s), Format Filter (1D Only vs 1D+2D), Beep, Vibration, and Last Connected PC MAC address.
2. Implement `data/ScanHistoryStore.kt` persisting the last 50 scanned barcodes with timestamp and format.
3. Build `ui/SettingsScreen.kt` and `ui/HistoryScreen.kt` (with 1-tap Copy, 1-tap Resend to PC, and Clear History confirmation).
4. Add a "Manual Send" dialog on `ScannerScreen` and a 1-tap "Reconnect to <Last PC>" banner on `ConnectionScreen`.
5. Bind all settings live to `BluetoothHidManager`, `BarcodeAnalyzer`, `ScanDebouncer`, and `FeedbackHelper`.
6. Run `./gradlew testDebugUnitTest assembleDebug` and verify zero errors.
```

---

## Prompt 4 — Phase 5 (Edge Cases, ProGuard & Release APK)
```text
Execute Phase 5 from docs/04-PHASE-PLAN-AND-CHECKLIST.md:
1. Audit and harden edge cases: Bluetooth turned off/on dynamically, PC disconnect/sleep recovery, orientation/config changes without dropping HID, unsupported OEM HID alert, and guaranteed all-zero key-up report on cancellation.
2. Configure `proguard-rules.pro` cleanly for ML Kit, CameraX, Compose, and Coroutines, and verify release build config in `app/build.gradle.kts`.
3. Run `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease` and report the exact output APK paths and any remaining warnings.
```
