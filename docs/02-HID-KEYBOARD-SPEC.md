# 02 — Bluetooth HID Keyboard Protocol Spec

## 1. How Phone-as-HID-Keyboard Works
Android 9+ provides `android.bluetooth.BluetoothHidDevice`. When registered with a Keyboard SDP record and Boot Keyboard HID Report Descriptor:
1. The PC sees the Android phone as a standard **Bluetooth Keyboard** during pairing.
2. Once connected (`BluetoothProfile.STATE_CONNECTED`), the app calls `hidDevice.sendReport(hostDevice, REPORT_ID, byteArray)`.
3. The host OS immediately injects the keystrokes into whichever window has keyboard focus.

## 2. SDP Settings (`BluetoothHidDeviceAppSdpSettings`)
- **Name:** `"BT Barcode Scanner"`
- **Description:** `"Wireless HID Barcode Scanner"`
- **Provider:** `"BTScanner"`
- **Subclass:** `BluetoothHidDevice.SUBCLASS1_KEYBOARD` (`0x40`)
- **Descriptors:** `HidDescriptor.KEYBOARD_REPORT_DESCRIPTOR` (exact 63 bytes from `reference/HidDescriptor.kt`)

## 3. 8-Byte Input Report Structure
Every keystroke report sent via `sendReport(hostDevice, 0, report)` is strictly 8 bytes:
| Byte Index | Meaning | Value |
|---|---|---|
| `0` | Modifier Bitmap | `0x00` = None, `0x02` = Left Shift |
| `1` | Reserved | Always `0x00` |
| `2` | Key Usage ID #1 | USB HID Usage ID (`0x04`..`0x65`) |
| `3..7` | Key Usage IDs #2..#6 | `0x00` (single key per packet for max compatibility) |

## 4. Transmission State Machine & Timing
To prevent dropped or doubled characters on Windows, macOS, and slower billing apps (Tally, legacy ERP, browser POS):
1. Guard `sendText(text: String, suffix: SuffixType)` with a `kotlinx.coroutines.sync.Mutex` so concurrent scans queue cleanly instead of garbling reports.
2. For each character in `text` (state transitions — one report per character):
   - Look up `HidKeyMapper.mapChar(ch)`. If unsupported (e.g., non-ASCII emoji), skip safely without crashing.
   - If the previous report held the same key, or the Shift state changes, first send the all-zero report.
   - If Shift is needed and not already held, send `[0x02, 0, 0, …]` (Shift alone).
   - Send `byteArrayOf(mapping.modifier, 0, mapping.keyCode, 0, 0, 0, 0, 0)`.
   - `delay(keystrokeDelayMs)` after every report (default `20L`, configurable `10L..60L`); retry any `sendReport` that returns `false`.
   - After ≥1 s idle, start with a warm-up all-zero report and wait ~80 ms.
3. After the string finishes, send configured suffix:
   - `SuffixType.ENTER` -> KeyCode `0x28` (default)
   - `SuffixType.TAB` -> KeyCode `0x2B`
   - `SuffixType.NONE` -> No extra key
4. Always send the final all-zero report (3 times) inside a `finally` block so a modifier/key is NEVER stuck down on the PC if a coroutine cancels or disconnects mid-transmission.

## 5. Pairing & Connection UX Flow
1. On `ConnectionScreen`, show:
   - Live status pill: `Disconnected` / `Registering HID...` / `Ready to Pair` / `Connecting...` / `Connected to <PC Name>` / `HID Unsupported on this Device`.
   - **"Make Phone Discoverable (120s)"** button triggering `BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE`.
   - List of already-bonded Bluetooth devices (`bluetoothAdapter.bondedDevices`) filtered/highlighted with a **"Connect"** / **"Disconnect"** action button.
   - Auto-remember `lastConnectedDeviceAddress` in DataStore and show a 1-tap **"Reconnect to <PC Name>"** banner if disconnected.
2. Handle `BluetoothHidDevice.Callback`:
   - `onAppStatusChanged(pluggedDevice, registered)`: Update registration state; if `registered && pluggedDevice != null`, reflect connection readiness.
   - `onConnectionStateChanged(device, state)`: Update `StateFlow<HidConnectionState>` immediately and refresh Foreground Service notification text.
   - `onGetReport` / `onSetReport`: Reply safely via `replyReport` / `reportError` so strict Bluetooth hosts (macOS/Linux BlueZ) do not timeout or drop the link.
