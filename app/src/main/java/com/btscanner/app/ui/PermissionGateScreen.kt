package com.btscanner.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.btscanner.app.R
import com.btscanner.app.ui.components.AppLogo
import com.btscanner.app.ui.components.BtIcon
import com.btscanner.app.ui.components.GhostButton
import com.btscanner.app.ui.components.IconTile
import com.btscanner.app.ui.components.PrimaryButton
import com.btscanner.app.ui.components.SectionCard
import com.btscanner.app.ui.theme.BtScannerTheme
import com.btscanner.app.ui.theme.BtTheme
import com.btscanner.app.ui.theme.Spacing

data class PermissionItem(val icon: BtIcon, val title: String, val reason: String, val granted: Boolean)

/**
 * Requests only the permissions that are still missing. Calls [onGranted] once every
 * essential Bluetooth permission is held (camera/notifications can be granted later).
 */
@Composable
fun PermissionGateRoute(onGranted: () -> Unit) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var denialCount by remember { mutableIntStateOf(0) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refreshTick++
        if (AppPermissions.missing(context, AppPermissions.essential).isEmpty()) onGranted()
        else if (result.values.any { !it }) denialCount++
    }
    // Re-check when returning from system Settings.
    LifecycleResumeEffect(Unit) {
        refreshTick++
        if (AppPermissions.missing(context, AppPermissions.essential).isEmpty()) onGranted()
        onPauseOrDispose { }
    }

    val missing = remember(refreshTick) { AppPermissions.missing(context) }
    val items = AppPermissions.groups().map { g -> PermissionItem(g.icon, g.title, g.reason, g.permissions.none { it in missing }) }

    PermissionGateScreen(
        items = items,
        showSettingsShortcut = denialCount > 0,
        onGrant = { launcher.launch(missing.toTypedArray()) },
        onOpenSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    )
}

@Composable
fun PermissionGateScreen(
    items: List<PermissionItem>,
    showSettingsShortcut: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.gutter)
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(Spacing.xxxl + Spacing.lg))
            AppLogo(size = 72.dp)
            Spacer(Modifier.height(Spacing.xxl))
            Text("Set up your scanner", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Spacing.sm))
            Text(
                "Your phone becomes a Bluetooth barcode scanner that types straight into any PC. No PC software needed.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(Spacing.xxl))
            SectionCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                items.forEachIndexed { i, item ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 52.dp), color = BtTheme.colors.hairline)
                    PermissionRow(item)
                }
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        val allGranted = items.all { it.granted }
        PrimaryButton(
            text = if (allGranted) "All set" else "Continue",
            onClick = onGrant,
            enabled = !allGranted,
            modifier = Modifier.fillMaxWidth()
        )
        if (showSettingsShortcut) {
            Spacer(Modifier.height(Spacing.sm))
            GhostButton(text = "Open app settings", onClick = onOpenSettings, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(Spacing.lg))
    }
}

@Composable
private fun PermissionRow(item: PermissionItem) {
    val tint by animateColorAsState(
        if (item.granted) BtTheme.colors.connected else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "permTint"
    )
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        IconTile(item.icon, size = 36.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall)
            Text(item.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Spacing.sm))
        Icon(
            if (item.granted) BtIcon.CheckFilled.vector else BtIcon.Unchecked.vector,
            contentDescription = if (item.granted) "Granted" else "Not granted",
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Preview(widthDp = 390, heightDp = 820, backgroundColor = 0xFF090C12, showBackground = true)
@Composable
private fun PermissionPreview() = BtScannerTheme {
    PermissionGateScreen(
        items = listOf(
            PermissionItem(BtIcon.Bluetooth, "Bluetooth", "Act as a keyboard for your PC", true),
            PermissionItem(BtIcon.BarcodeScanner, "Camera", "Read barcodes, fully offline", false),
            PermissionItem(BtIcon.Info, "Notifications", "Show connection status", false),
        ),
        showSettingsShortcut = false, onGrant = {}, onOpenSettings = {}
    )
}
