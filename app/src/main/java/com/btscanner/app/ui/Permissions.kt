package com.btscanner.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.btscanner.app.ui.components.BtIcon

/** Runtime permission split between API 28–30 and API 31+. */
object AppPermissions {

    val required: List<String>
        get() = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
            } else {
                add(Manifest.permission.BLUETOOTH)
                add(Manifest.permission.BLUETOOTH_ADMIN)
            }
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

    /** Permissions without which the HID session cannot work at all. */
    val essential: List<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            listOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
        }

    data class Group(val icon: BtIcon, val title: String, val reason: String, val permissions: List<String>)

    /** User-facing grouping of [required] for the permission screen. */
    fun groups(): List<Group> = buildList {
        val bt = required.filter { it.contains("BLUETOOTH") }
        add(Group(BtIcon.Bluetooth, "Bluetooth", "Pair with your PC and type as a keyboard", bt))
        add(Group(BtIcon.BarcodeScanner, "Camera", "Read barcodes — decoded on this phone", listOf(Manifest.permission.CAMERA)))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Group(BtIcon.Info, "Notifications", "Show connection status while you work", listOf(Manifest.permission.POST_NOTIFICATIONS)))
        }
    }

    fun missing(context: Context, permissions: List<String> = required): List<String> =
        permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

    fun describe(permission: String): String = when (permission) {
        Manifest.permission.BLUETOOTH_CONNECT -> "Bluetooth Connect — talk to your paired PC"
        Manifest.permission.BLUETOOTH_SCAN -> "Bluetooth Scan — list nearby devices"
        Manifest.permission.BLUETOOTH_ADVERTISE -> "Bluetooth Advertise — make phone discoverable"
        Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN -> "Bluetooth — act as a keyboard"
        Manifest.permission.CAMERA -> "Camera — scan barcodes"
        Manifest.permission.POST_NOTIFICATIONS -> "Notifications — show connection status"
        else -> permission.substringAfterLast('.')
    }
}
