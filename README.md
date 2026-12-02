# BT Barcode Scanner (Android Bluetooth HID)

Turns an Android phone (Android 9+) into a Bluetooth keyboard-wedge barcode scanner for any
Windows / macOS / Linux PC — no PC software required. See `CLAUDE.md` and `docs/` for the full spec.

## Status
- **Phase 1** – Project bootstrap, permissions gate ✅
- **Phase 2** – Bluetooth HID keyboard engine + Connection screen ✅
- Phase 3–5 – Scanner, History/Settings, Release (pending)

## Build
Requires JDK 17+ and Android SDK (platform 35, build-tools 35.0.0).
```bash
./gradlew testDebugUnitTest assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Hardware check (Phase 2)
1. Install the APK, grant permissions.
2. Tap **Make Discoverable**, pair the phone from your PC's Bluetooth settings.
3. Tap **Connect** next to the PC (or let the PC connect), open Notepad, press **Test Type to PC**.
   `TEST-12345` followed by Enter should appear.
