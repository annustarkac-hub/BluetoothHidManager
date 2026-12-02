# 03 — CameraX Barcode Scanner & UI/UX Spec

## 1. Barcode Engine (`scanner/BarcodeAnalyzer.kt`)
- **CameraX Setup:**
  - `Preview` + `ImageAnalysis` bound via `ProcessCameraProvider`.
  - Backpressure strategy: `ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST`.
  - Target resolution: `1280x720` (sweet spot for crisp 1D barcode lines + fast ML Kit latency).
  - Continuous auto-focus + tap-to-focus on `PreviewView`.
  - Torch (flashlight) control exposed via `camera.cameraControl.enableTorch(enabled)`.
- **ML Kit Formats (Configurable in Settings):**
  - **1D Retail & Logistics:** `EAN_13`, `EAN_8`, `UPC_A`, `UPC_E`, `CODE_128`, `CODE_39`, `CODE_93`, `CODABAR`, `ITF`
  - **2D Codes:** `QR_CODE`, `DATA_MATRIX`, `PDF417`, `AZTEC`
  - Provide a quick Settings toggle: **All Formats** vs **1D Product Barcodes Only** (useful at retail counters so phone doesn't accidentally scan nearby UPI QR stickers).
- **Important:** Always call `imageProxy.close()` in `addOnCompleteListener` so CameraX never stalls.

## 2. Duplicate Prevention (`scanner/ScanDebouncer.kt`)
- Maintain `lastScannedValue: String?` and `lastScannedTimestampMs: Long`.
- **Continuous Mode:**
  - If `value == lastScannedValue` and `(now - lastScannedTimestampMs) < sameBarcodeCooldownMs` (default `1500L` ms): ignore.
  - Even for a different barcode, enforce a tiny global floor (`350L` ms) so shaky frames don't trigger accidental reads.
- **Trigger Mode (Push-to-Scan):**
  - Analyzer ignores frames unless the user taps or holds the on-screen **SCAN** trigger button.
  - Once a single barcode is decoded during a tap/hold, immediately lock until the user releases/taps again (exact physical barcode gun behavior).

## 3. Audio & Haptic Feedback (`scanner/FeedbackHelper.kt`)
- **Success Beep:** Short crisp tone using `ToneGenerator(AudioManager.STREAM_MUSIC, 90)` with `TONE_PROP_BEEP` (duration `80ms`), only if `beepEnabled == true`.
- **Haptic Tick:** `VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE)`, only if `vibrationEnabled == true`.
- **Error / Not Connected Cue:** Double short vibration + snackbar `"PC connected nahi hai — pehle Connect karein"` (or concise English `"Not connected to PC"` — keep UI labels clean English for retail universality).

## 4. Screen-by-Screen UI Spec (Material 3, Dark-Friendly High Contrast)

### Bottom Navigation (3 Tabs + Top Status Bar)
1. **Scanner** (Primary tab once connected)
2. **Connect** (Pairing & PC selector)
3. **History** (Recent 50 scans)
4. **Settings** (Top-right gear icon or 4th tab)

### Screen A: `ConnectionScreen`
- Top status card with large green/amber/red indicator dot + connected PC name.
- Primary button: **"Make Discoverable (Pair New PC)"**.
- **"Paired Devices"** LazyColumn showing device name, MAC address, and Connect/Disconnect button.
- **"Test Type to PC"** outlined button (sends `"TEST-12345"` + configured suffix) for instant verification in Notepad/Excel.
- Clear 3-step mini-guide card: *1. Tap Discoverable → 2. Pair from PC Bluetooth Settings → 3. Open Scanner tab & scan.*

### Screen B: `ScannerScreen`
- Full-bleed CameraX `PreviewView`.
- Top overlay bar:
  - Compact green/red pill showing PC connection state (tap jumps to Connect tab).
  - Torch (flashlight) icon toggle.
  - Format filter pill (`1D + QR` / `1D Only`).
- Center translucent scanning reticle frame with subtle corner brackets + animated laser line (flashes bright green for `300ms` on successful scan).
- Bottom frosted control sheet:
  - Last scanned barcode text + format badge + **"Resend"** icon button.
  - Mode toggle chip: **Auto (Continuous)** vs **Trigger (Gun Mode)**.
  - When in Trigger mode: large thumb-friendly **"TAP / HOLD TO SCAN"** button.
  - Compact **"Manual Send"** icon to type custom text/barcode to PC if a label is torn.

### Screen C: `HistoryScreen`
- List of last 50 scanned barcodes (newest first): decoded value, format chip (e.g. `EAN_13`), formatted time (`12:41:08 PM`).
- Per-item actions: **Copy** icon + **Send to PC** icon (re-types to PC over HID).
- Top-right **Clear History** button with confirmation dialog.

### Screen D: `SettingsScreen`
- **Auto-Suffix after Scan:** Segmented selector (`Enter` / `Tab` / `None`). Default: `Enter`.
- **Typing Speed (Keystroke Delay):** Slider `10 ms` (Fast) to `60 ms` (Safe/Slow). Default: `20 ms`.
- **Duplicate Cooldown (Continuous Mode):** Slider `0.5 s` to `3.0 s`. Default: `1.5 s`.
- **Barcode Formats:** Toggle `1D Barcodes Only` vs `1D + 2D (QR)`.
- **Feedback:** Switches for `Beep Sound` (ON) and `Vibration` (ON).
