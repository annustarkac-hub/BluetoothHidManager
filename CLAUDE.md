# Project: BT Barcode Scanner (Android Bluetooth HID)

## Core Goal
Build a fast, reliable native Android app (Kotlin + Jetpack Compose) that turns an Android phone into a standard **Bluetooth Wireless Barcode Scanner** for any Windows, macOS, or Linux PC using Android's `BluetoothHidDevice` API (Bluetooth HID Keyboard Profile).
**Zero PC-side software or drivers may be required.** When the user scans any 1D/2D barcode with the phone camera, the app types the decoded text directly into whichever window/cursor is active on the paired PC (Excel, Tally, Notepad, browser, POS billing app) and appends an optional suffix (`Enter` / `Tab` / `None`).

## Architecture & Tech Stack (Non-Negotiable)
- **Language & UI:** Kotlin + Jetpack Compose (Material 3)
- **Build System:** Gradle Kotlin DSL (`build.gradle.kts`) with version catalog (`gradle/libs.versions.toml`)
- **SDK Levels:** `minSdk = 28` (Android 9, required for `BluetoothHidDevice`), `targetSdk = 35`, `compileSdk = 35`
- **Package Name:** `com.btscanner.app`
- **Barcode Scanning:** CameraX + bundled Google ML Kit (`com.google.mlkit:barcode-scanning`) — 100% offline, never use Camera1/Camera2 boilerplate directly.
- **Bluetooth HID:** Native `android.bluetooth.BluetoothHidDevice` running inside a Foreground Service (`foregroundServiceType="connectedDevice"`).
- **Persistence:** Jetpack DataStore (Preferences) for user settings + lightweight local store (DataStore/JSON or Room) for last 50 scanned barcodes.
- **Architecture Pattern:** MVVM + Kotlin Coroutines + `StateFlow`.

## Hard Technical Rules
1. **HID Report Format:** Use the verified 63-byte Boot Keyboard descriptor in `reference/HidDescriptor.kt` (8-byte input report: `[modifier, 0x00, key1, 0x00, 0x00, 0x00, 0x00, 0x00]`, `REPORT_ID = 0`).
2. **State-Transition Typing (see `bluetooth/HidTypingEngine.kt`):** A HID report is the full keyboard state, so each character is ONE report:
   - Different consecutive keys transition directly: `[8] → [9]` (releases 8, presses 9).
   - Insert an all-zero report only when the same key repeats (`"00"`) or the Shift state changes; when Shift is needed, send Shift alone first, then Shift+key.
   - Pace every report evenly by `keystrokeDelayMs` (default `20L` ms, 10–60), retry `sendReport` on `false` (safe: reports are idempotent), warm-up all-zero report + ~80 ms after ≥1 s idle, and send the final all-zero release 3 times (also in `finally`).
   - *Why:* real-PC testing showed Android silently drops HID reports when they queue faster than the link drains. Down/up pairs then produced doubled characters, runaway auto-repeat and merged scans. Transitions halve the report count and make duplicates harmless. Do not go back to per-character down/up pairs.
   All HID transmission MUST run sequentially on a single-threaded/mutex-protected background coroutine (`Dispatchers.IO`) so fast scans never interleave characters.
3. **Full US-QWERTY ASCII Mapping:** Use `reference/HidKeyMapper.kt` so digits, lowercase, uppercase, Shift symbols (`@`, `#`, `-`, `_`, `/`, `:`, `?`, `=`, etc.), `Enter`, and `Tab` all type accurately.
4. **Permissions Split:**
   - Android 12+ (API 31+): `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `CAMERA`, `POST_NOTIFICATIONS` (API 33+)
   - Android 9–11 (API 28–30): `BLUETOOTH`, `BLUETOOTH_ADMIN`, `CAMERA`
   - Always declare `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_CONNECTED_DEVICE`.
5. **OEM HID Compatibility Check:** Check `bluetoothAdapter.getProfileProxy(context, listener, BluetoothProfile.HID_DEVICE)`. If `false` or unsupported on the device ROM, show a clear diagnostic banner instead of crashing.
6. **Modular Folder Structure:** Keep code cleanly separated under `bluetooth/`, `scanner/`, `data/`, and `ui/`. Do not dump logic into `MainActivity.kt`.

## Read Before Coding
Read all specification files in `docs/` and reference code in `reference/` before writing code:
- `docs/01-ARCHITECTURE-AND-SPECS.md`
- `docs/02-HID-KEYBOARD-SPEC.md`
- `docs/03-SCANNER-AND-UI-SPEC.md`
- `docs/04-PHASE-PLAN-AND-CHECKLIST.md`
- `reference/HidDescriptor.kt`
- `reference/HidKeyMapper.kt`

## Verification Rule
- After every phase or major change, run `./gradlew assembleDebug` and resolve ALL compilation, lint, and Compose errors before reporting completion.
- Write unit tests for `HidKeyMapper` and `ScanDebouncer` and verify `./gradlew testDebugUnitTest` passes.
