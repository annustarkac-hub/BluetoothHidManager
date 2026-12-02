package com.btscanner.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.btscanner.app.R

/**
 * Material Symbols Rounded (weight 400) as vector drawables (res/drawable/ic_sym_*.xml),
 * in the style of Now in Android's `NiaIcons`. `*Filled` variants are used for selected states.
 */
enum class BtIcon(@DrawableRes val res: Int) {
    Scanner(R.drawable.ic_sym_qr_code_scanner),
    ScannerFilled(R.drawable.ic_sym_qr_code_scanner_fill),
    Bluetooth(R.drawable.ic_sym_bluetooth),
    BluetoothFilled(R.drawable.ic_sym_bluetooth_fill),
    BluetoothConnected(R.drawable.ic_sym_bluetooth_connected),
    BluetoothSearching(R.drawable.ic_sym_bluetooth_searching),
    BluetoothDisabled(R.drawable.ic_sym_bluetooth_disabled),
    History(R.drawable.ic_sym_history),
    HistoryFilled(R.drawable.ic_sym_history_fill),
    Tune(R.drawable.ic_sym_tune),
    TuneFilled(R.drawable.ic_sym_tune_fill),
    FlashOn(R.drawable.ic_sym_flashlight_on),
    FlashOff(R.drawable.ic_sym_flashlight_off),
    Replay(R.drawable.ic_sym_replay),
    Refresh(R.drawable.ic_sym_refresh),
    Keyboard(R.drawable.ic_sym_keyboard),
    KeyboardReturn(R.drawable.ic_sym_keyboard_return),
    Send(R.drawable.ic_sym_send),
    Copy(R.drawable.ic_sym_content_copy),
    DeleteSweep(R.drawable.ic_sym_delete_sweep),
    Computer(R.drawable.ic_sym_computer),
    Devices(R.drawable.ic_sym_devices),
    Warning(R.drawable.ic_sym_warning),
    Check(R.drawable.ic_sym_check_circle),
    CheckFilled(R.drawable.ic_sym_check_circle_fill),
    Unchecked(R.drawable.ic_sym_radio_button_unchecked),
    Barcode(R.drawable.ic_sym_barcode),
    BarcodeScanner(R.drawable.ic_sym_barcode_scanner),
    QrCode(R.drawable.ic_sym_qr_code),
    LinkOff(R.drawable.ic_sym_link_off),
    Close(R.drawable.ic_sym_close),
    Vibration(R.drawable.ic_sym_vibration),
    VolumeUp(R.drawable.ic_sym_volume_up),
    Speed(R.drawable.ic_sym_speed),
    Timer(R.drawable.ic_sym_timer),
    AutoRenew(R.drawable.ic_sym_autorenew),
    EditNote(R.drawable.ic_sym_edit_note),
    Info(R.drawable.ic_sym_info);

    val vector: ImageVector
        @Composable get() = ImageVector.vectorResource(res)
}
