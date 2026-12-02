package com.btscanner.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.util.Size
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.data.ScanMode
import com.btscanner.app.ui.theme.StatusGreen
import com.btscanner.app.ui.theme.StatusRed
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    onOpenConnect: () -> Unit,
    viewModel: ScannerViewModel = viewModel()
) {
    val context = LocalContext.current
    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { hasCamera = it }

    // Never let the phone sleep while the scanner is visible.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lastScan by viewModel.lastScan.collectAsStateWithLifecycle()
    val scanTick by viewModel.scanTick.collectAsStateWithLifecycle()
    val triggerHeld by viewModel.triggerHeld.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCamera) {
            CameraPreview(
                analyzer = viewModel.analyzer,
                onCamera = { camera = it; torchOn = false }
            )
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Camera permission is needed to scan barcodes.", color = Color.White)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Allow Camera")
                }
            }
        }

        if (hasCamera) {
            Reticle(scanTick = scanTick, modifier = Modifier.align(Alignment.Center))
        }

        // ---- Top overlay ----
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConnectionPill(connection, onClick = onOpenConnect)
            Spacer(Modifier.weight(1f))
            Pill(
                text = if (settings.oneDimensionalOnly) "1D Only" else "1D + QR",
                onClick = viewModel::toggleFormatFilter
            )
            Spacer(Modifier.width(8.dp))
            val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
            IconButton(
                onClick = {
                    torchOn = !torchOn
                    camera?.cameraControl?.enableTorch(torchOn)
                },
                enabled = hasFlash,
                modifier = Modifier.background(Color(0x99000000), CircleShape)
            ) {
                Icon(
                    if (torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = if (torchOn) "Turn torch off" else "Turn torch on",
                    tint = if (hasFlash) Color.White else Color.Gray
                )
            }
        }

        // ---- Bottom control sheet ----
        Surface(
            color = Color(0xE6121821),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            lastScan?.value ?: "Point the camera at a barcode",
                            color = Color.White,
                            fontFamily = if (lastScan != null) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = if (lastScan != null) FontWeight.Bold else FontWeight.Normal,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        lastScan?.let {
                            Text(
                                it.format + if (it.sentToPc) "  •  sent" else "",
                                color = if (it.sentToPc) StatusGreen else Color(0xFFB4BECB),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    IconButton(onClick = viewModel::resendLast, enabled = lastScan != null) {
                        Icon(Icons.Filled.Replay, contentDescription = "Resend last barcode", tint = Color.White)
                    }
                    IconButton(onClick = { showManual = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Manual send", tint = Color.White)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.scanMode == ScanMode.CONTINUOUS,
                        onClick = { viewModel.setScanMode(ScanMode.CONTINUOUS) },
                        label = { Text("Auto (Continuous)") }
                    )
                    FilterChip(
                        selected = settings.scanMode == ScanMode.TRIGGER,
                        onClick = { viewModel.setScanMode(ScanMode.TRIGGER) },
                        label = { Text("Trigger (Gun)") }
                    )
                }
                if (settings.scanMode == ScanMode.TRIGGER) {
                    TriggerButton(
                        active = triggerHeld,
                        onPress = viewModel::onTriggerPressed,
                        onRelease = viewModel::onTriggerReleased
                    )
                }
            }
        }

        SnackbarHost(
            snackbar,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp)
        )
    }

    if (showManual) {
        ManualSendDialog(
            onDismiss = { showManual = false },
            onSend = {
                viewModel.manualSend(it)
                showManual = false
            }
        )
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun CameraPreview(
    analyzer: ImageAnalysis.Analyzer,
    onCamera: (Camera) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        providerFuture.addListener({
            val p = try {
                providerFuture.get()
            } catch (e: Exception) {
                return@addListener
            }
            provider = p
            val resolution = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                )
                .build()
            val preview = Preview.Builder().setResolutionSelector(resolution).build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolution)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(analysisExecutor, analyzer) }
            try {
                p.unbindAll()
                val cam = p.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
                onCamera(cam)
                previewView.setOnTouchListener { v, event ->
                    if (event.action == MotionEvent.ACTION_UP) {
                        val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                        cam.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
                        v.performClick()
                    }
                    true
                }
            } catch (e: Exception) {
                // No back camera or camera in use by another app.
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            provider?.unbindAll()
            analysisExecutor.shutdown()
        }
    }

    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}

@Composable
private fun Reticle(scanTick: Int, modifier: Modifier = Modifier) {
    var flashing by remember { mutableStateOf(false) }
    LaunchedEffect(scanTick) {
        if (scanTick > 0) {
            flashing = true
            delay(300)
            flashing = false
        }
    }
    val color by animateColorAsState(
        if (flashing) StatusGreen else Color.White.copy(alpha = 0.85f),
        label = "reticle"
    )
    val laser = rememberInfiniteTransition(label = "laser")
    val laserPos by laser.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "laserPos"
    )

    Canvas(
        modifier
            .fillMaxWidth(0.8f)
            .aspectRatio(1.6f)
    ) {
        val stroke = 5.dp.toPx()
        val len = size.minDimension * 0.18f
        val w = size.width
        val h = size.height
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(color, Offset(x, y), Offset(x + dx * len, y), stroke, StrokeCap.Round)
            drawLine(color, Offset(x, y), Offset(x, y + dy * len), stroke, StrokeCap.Round)
        }
        corner(0f, 0f, 1f, 1f)
        corner(w, 0f, -1f, 1f)
        corner(0f, h, 1f, -1f)
        corner(w, h, -1f, -1f)
        if (flashing) {
            drawRect(StatusGreen.copy(alpha = 0.18f))
        }
        val y = h * laserPos
        drawLine(
            (if (flashing) StatusGreen else StatusRed).copy(alpha = 0.9f),
            Offset(w * 0.05f, y), Offset(w * 0.95f, y), 2.dp.toPx()
        )
    }
}

@Composable
private fun ConnectionPill(state: HidConnectionState, onClick: () -> Unit) {
    val connected = state is HidConnectionState.Connected
    val text = when (state) {
        is HidConnectionState.Connected -> state.device.name
        is HidConnectionState.Connecting -> "Connecting..."
        else -> "Not connected"
    }
    Row(
        Modifier
            .background(Color(0x99000000), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).background(if (connected) StatusGreen else StatusRed, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(IntrinsicMaxPillWidth)
        )
    }
}

private val IntrinsicMaxPillWidth = 140.dp

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .background(Color(0x99000000), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun TriggerButton(active: Boolean, onPress: () -> Unit, onRelease: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(72.dp)
            .background(
                if (active) StatusGreen else MaterialTheme.colorScheme.primaryContainer,
                RoundedCornerShape(16.dp)
            )
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onPress()
                    tryAwaitRelease()
                    onRelease()
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (active) "SCANNING..." else "TAP / HOLD TO SCAN",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = if (active) Color.Black else MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun ManualSendDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manual Send") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Barcode / text") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onSend(text.trim()) }, enabled = text.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Send to PC")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
