# BT Barcode Scanner (Android Bluetooth HID)

Turns an Android phone (Android 9+) into a Bluetooth keyboard-wedge barcode scanner for any
Windows / macOS / Linux PC — no PC software required. See `CLAUDE.md` and `docs/` for the full spec.

## Status
- **Phase 1** – Project bootstrap, permissions gate ✅
- **Phase 2** – Bluetooth HID keyboard engine + Connection screen ✅
- **Phase 3** – CameraX + ML Kit scanner, debounce, beep/vibrate, Continuous & Trigger modes ✅
- **Phase 4** – History (last 50), Settings, Manual Send, Reconnect banner ✅
- **Phase 5** – Auto-reconnect, offline-only permissions, R8 release build ✅
- **v1.1** – Premium dark-first UI: M3 design system (obsidian/slate + emerald), Material Symbols Rounded, frosted camera overlays, spring animations, new adaptive icon (incl. Android 13 themed) + splash ✅
- Hardware verification on real phone + PC: in progress

## Release signing
`./gradlew assembleRelease` signs with your own key when these environment variables are set:
`BTSCANNER_KEYSTORE`, `BTSCANNER_KEYSTORE_PASSWORD`, `BTSCANNER_KEY_ALIAS`, `BTSCANNER_KEY_PASSWORD`.
Otherwise it falls back to the local debug key (OK for sideloading, not for Play Store).

## Build
Requires JDK 17+ and Android SDK (platform 35, build-tools 35.0.0).
```bash
./gradlew testDebugUnitTest assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Screenshots
Rendered on the JVM with Robolectric + Roborazzi (no device needed):
```bash
./gradlew testDebugUnitTest -Pscreenshots   # PNGs in screenshots/
```

## Hardware check (Phase 2)
1. Install the APK, grant permissions.
2. Tap **Make Discoverable**, pair the phone from your PC's Bluetooth settings.
3. Tap **Connect** next to the PC (or let the PC connect), open Notepad, press **Test Type to PC**.
   `TEST-12345` followed by Enter should appear.
