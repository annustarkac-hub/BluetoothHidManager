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
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.btscanner.app.bluetooth.HidConnectionState
import com.btscanner.app.bluetooth.HostDevice
import com.btscanner.app.data.ScanMode
import com.btscanner.app.data.ScanRecord
import com.btscanner.app.ui.components.BtIcon
import com.btscanner.app.ui.components.GlassIconButton
import com.btscanner.app.ui.components.PrimaryButton
import com.btscanner.app.ui.components.SegmentedToggle
import com.btscanner.app.ui.components.StatusDot
import com.btscanner.app.ui.components.StatusTone
import com.btscanner.app.ui.components.color
import com.btscanner.app.ui.components.glass
import com.btscanner.app.ui.components.pressScale
import com.btscanner.app.ui.components.tone
import com.btscanner.app.ui.theme.BtScannerTheme
import com.btscanner.app.ui.theme.BtTheme
import com.btscanner.app.ui.theme.MonoStyles
import com.btscanner.app.ui.theme.Spacing
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

// -------------------------------------------------------------------------------------
// Route: permissions, camera, ViewModel
// -------------------------------------------------------------------------------------

@Composable
fun ScannerRoute(onOpenConnect: () -> Unit, viewModel: ScannerViewModel = viewModel()) {
    val context = LocalContext.current
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }

    // FLAG_KEEP_SCREEN_ON while the scanner is visible.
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

    ScannerScreen(
        connection = connection,
        hasCameraPermission = hasCamera,
        oneDimensionalOnly = settings.oneDimensionalOnly,
        scanMode = settings.scanMode,
        lastScan = lastScan,
        scanTick = scanTick,
        triggerActive = triggerHeld,
        torchOn = torchOn,
        torchAvailable = camera?.cameraInfo?.hasFlashUnit() == true,
        snackbarHostState = snackbar,
        onRequestCamera = { cameraLauncher.launch(Manifest.permission.CAMERA) },
        onOpenConnect = onOpenConnect,
        onToggleFormat = viewModel::toggleFormatFilter,
        onToggleTorch = {
            torchOn = !torchOn
            camera?.cameraControl?.enableTorch(torchOn)
        },
        onModeChange = viewModel::setScanMode,
        onResend = viewModel::resendLast,
        onManualSend = { showManual = true },
        onTriggerPress = viewModel::onTriggerPressed,
        onTriggerRelease = viewModel::onTriggerReleased,
        camera = {
            CameraPreview(analyzer = viewModel.analyzer, onCamera = { camera = it; torchOn = false })
        }
    )

    if (showManual) {
        ManualSendDialog(
            onDismiss = { showManual = false },
            onSend = { viewModel.manualSend(it); showManual = false }
        )
    }
}

// -------------------------------------------------------------------------------------
// Stateless screen
// -------------------------------------------------------------------------------------

@Composable
fun ScannerScreen(
    connection: HidConnectionState,
    hasCameraPermission: Boolean,
    oneDimensionalOnly: Boolean,
    scanMode: ScanMode,
    lastScan: ScanRecord?,
    scanTick: Int,
    triggerActive: Boolean,
    torchOn: Boolean,
    torchAvailable: Boolean,
    snackbarHostState: SnackbarHostState,
    onRequestCamera: () -> Unit,
    onOpenConnect: () -> Unit,
    onToggleFormat: () -> Unit,
    onToggleTorch: () -> Unit,
    onModeChange: (ScanMode) -> Unit,
    onResend: () -> Unit,
    onManualSend: () -> Unit,
    onTriggerPress: () -> Unit,
    onTriggerRelease: () -> Unit,
    camera: @Composable BoxScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) camera() else CameraPermissionPrompt(onRequestCamera)

        // Vignette scrims keep overlays legible over any scene.
        Box(
            Modifier.fillMaxWidth().height(180.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth().height(320.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
        )

        if (hasCameraPermission) {
            Reticle(
                scanTick = scanTick,
                dimmed = scanMode == ScanMode.TRIGGER && !triggerActive,
                modifier = Modifier.align(Alignment.Center).offset(y = (-72).dp)
            )
        }

        TopOverlay(
            connection = connection,
            oneDimensionalOnly = oneDimensionalOnly,
            torchOn = torchOn,
            torchAvailable = torchAvailable,
            onOpenConnect = onOpenConnect,
            onToggleFormat = onToggleFormat,
            onToggleTorch = onToggleTorch,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        BottomSheet(
            lastScan = lastScan,
            scanMode = scanMode,
            triggerActive = triggerActive,
            onModeChange = onModeChange,
            onResend = onResend,
            onManualSend = onManualSend,
            onTriggerPress = onTriggerPress,
            onTriggerRelease = onTriggerRelease,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        SnackbarHost(
            snackbarHostState,
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 72.dp)
        )
    }
}

@Composable
private fun TopOverlay(
    connection: HidConnectionState,
    oneDimensionalOnly: Boolean,
    torchOn: Boolean,
    torchAvailable: Boolean,
    onOpenConnect: () -> Unit,
    onToggleFormat: () -> Unit,
    onToggleTorch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            ConnectionPill(connection, onOpenConnect)
        }
        Spacer(Modifier.width(Spacing.sm))
        FormatPill(oneDimensionalOnly, onToggleFormat)
        Spacer(Modifier.width(Spacing.sm))
        GlassIconButton(
            icon = if (torchOn) BtIcon.FlashOn else BtIcon.FlashOff,
            contentDescription = if (torchOn) "Turn torch off" else "Turn torch on",
            onClick = onToggleTorch,
            enabled = torchAvailable,
            active = torchOn,
            size = 44.dp
        )
    }
}

@Composable
private fun ConnectionPill(state: HidConnectionState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tone = state.tone()
    val text = when (state) {
        is HidConnectionState.Connected -> state.device.name
        is HidConnectionState.Connecting -> "Connecting…"
        HidConnectionState.BluetoothOff -> "Bluetooth off"
        else -> "Not connected"
    }
    Row(
        modifier
            .height(44.dp)
            .glass(CircleShape)
            .clickable(onClick = onClick, onClickLabel = "Open connection settings")
            .padding(start = Spacing.md + Spacing.xxs, end = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(tone.color(), pulsing = tone == StatusTone.Connected, size = 9.dp)
        Spacer(Modifier.width(Spacing.sm + Spacing.xxs))
        Text(
            text,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FormatPill(oneDimensionalOnly: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(44.dp)
            .glass(CircleShape)
            .clickable(onClick = onClick, onClickLabel = "Switch barcode formats")
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (oneDimensionalOnly) BtIcon.Barcode.vector else BtIcon.QrCode.vector,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(Spacing.xs + Spacing.xxs))
        AnimatedContent(oneDimensionalOnly, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "format") { oneD ->
            Text(if (oneD) "1D only" else "1D + 2D", color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun BottomSheet(
    lastScan: ScanRecord?,
    scanMode: ScanMode,
    triggerActive: Boolean,
    onModeChange: (ScanMode) -> Unit,
    onResend: () -> Unit,
    onManualSend: () -> Unit,
    onTriggerPress: () -> Unit,
    onTriggerRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.md)
            .glass(MaterialTheme.shapes.extraLarge, strong = true)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        LastScanRow(lastScan, onResend, onManualSend)
        SegmentedToggle(
            options = listOf("Auto scan", "Trigger"),
            selectedIndex = if (scanMode == ScanMode.CONTINUOUS) 0 else 1,
            onSelect = { onModeChange(if (it == 0) ScanMode.CONTINUOUS else ScanMode.TRIGGER) },
            glass = true,
            modifier = Modifier.fillMaxWidth()
        )
        AnimatedVisibility(
            visible = scanMode == ScanMode.TRIGGER,
            enter = fadeIn() + expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut() + shrinkVertically()
        ) {
            TriggerButton(triggerActive, onTriggerPress, onTriggerRelease)
        }
    }
}

@Composable
private fun LastScanRow(lastScan: ScanRecord?, onResend: () -> Unit, onManualSend: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = lastScan,
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) { it / 2 } + fadeIn()) togetherWith
                        (slideOutVertically { -it / 2 } + fadeOut())
                },
                contentKey = { it?.timestampMs },
                label = "lastScan"
            ) { scan ->
                if (scan == null) {
                    Column {
                        Text("Ready to scan", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Point the camera at a barcode",
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Column {
                        Text(scan.value, color = Color.White, style = MonoStyles.value, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(Spacing.xs))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                scan.format.replace('_', '-'),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
                            )
                            Spacer(Modifier.width(Spacing.sm))
                            SentBadge(scan.sentToPc)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        GlassIconButton(BtIcon.Replay, "Resend last barcode", onResend, enabled = lastScan != null, size = 44.dp)
        Spacer(Modifier.width(Spacing.sm))
        GlassIconButton(BtIcon.Keyboard, "Type text manually", onManualSend, size = 44.dp)
    }
}

@Composable
private fun SentBadge(sent: Boolean) {
    val color by animateColorAsState(if (sent) BtTheme.colors.connected else Color.White.copy(alpha = 0.5f), label = "sent")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (sent) BtIcon.CheckFilled.vector else BtIcon.Unchecked.vector,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(Spacing.xs))
        Text(if (sent) "Sent to PC" else "Not sent", color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun TriggerButton(active: Boolean, onPress: () -> Unit, onRelease: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val bg by animateColorAsState(
        if (active) BtTheme.colors.connected else Color.White.copy(alpha = 0.1f),
        spring(stiffness = Spring.StiffnessMedium),
        label = "triggerBg"
    )
    val fg by animateColorAsState(if (active) MaterialTheme.colorScheme.onPrimary else Color.White, label = "triggerFg")
    val glow = BtTheme.colors.connected
    Box(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .pressScale(interaction, 0.97f)
            .drawBehind {
                if (active) {
                    drawRoundRect(
                        glow.copy(alpha = 0.35f),
                        topLeft = Offset(-6.dp.toPx(), -6.dp.toPx()),
                        size = GeoSize(size.width + 12.dp.toPx(), size.height + 12.dp.toPx()),
                        cornerRadius = CornerRadius(size.height)
                    )
                }
            }
            .background(bg, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { offset ->
                    val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                    interaction.tryEmit(press)
                    onPress()
                    tryAwaitRelease()
                    interaction.tryEmit(androidx.compose.foundation.interaction.PressInteraction.Release(press))
                    onRelease()
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(BtIcon.BarcodeScanner.vector, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(Spacing.sm))
            Text(if (active) "Scanning…" else "Tap or hold to scan", color = fg, style = MaterialTheme.typography.titleMedium)
        }
    }
}

// -------------------------------------------------------------------------------------
// Reticle: rounded corner brackets, sweeping laser with glow, green flash + spring pop
// -------------------------------------------------------------------------------------

@Composable
private fun Reticle(scanTick: Int, dimmed: Boolean, modifier: Modifier = Modifier) {
    val successColor = BtTheme.colors.connected
    val flash = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(scanTick) {
        if (scanTick > 0) {
            flash.snapTo(1f)
            pop.snapTo(1.06f)
            coroutineScope {
                launch { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
                launch { flash.animateTo(0f, tween(durationMillis = 300, delayMillis = 120)) }
            }
        }
    }
    val dim by androidx.compose.animation.core.animateFloatAsState(if (dimmed) 0.45f else 1f, label = "dim")
    val sweep = rememberInfiniteTransition(label = "laser")
    val laserPos by sweep.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "laserPos"
    )

    Canvas(
        modifier
            .fillMaxWidth(0.78f)
            .aspectRatio(1.45f)
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = dim }
    ) {
        val f = flash.value
        val bracketColor = androidx.compose.ui.graphics.lerp(Color.White, successColor, f)
        val w = size.width
        val h = size.height
        val stroke = 4.dp.toPx()
        val arm = size.minDimension * 0.2f
        val r = 18.dp.toPx()

        if (f > 0f) {
            drawRoundRect(successColor.copy(alpha = 0.14f * f), cornerRadius = CornerRadius(r))
        }

        fun bracket(x: Float, y: Float, sx: Float, sy: Float) {
            val p = Path().apply {
                moveTo(x, y + sy * arm)
                lineTo(x, y + sy * r)
                quadraticTo(x, y, x + sx * r, y)
                lineTo(x + sx * arm, y)
            }
            drawPath(p, bracketColor, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val i = stroke / 2
        bracket(i, i, 1f, 1f)
        bracket(w - i, i, -1f, 1f)
        bracket(i, h - i, 1f, -1f)
        bracket(w - i, h - i, -1f, -1f)

        // Laser: soft glow band + crisp core line, fading at both ends.
        val y = h * laserPos
        val laser = androidx.compose.ui.graphics.lerp(successColor, Color.White, f * 0.4f)
        val glowH = 28.dp.toPx()
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, laser.copy(alpha = 0.28f), Color.Transparent),
                startY = y - glowH / 2, endY = y + glowH / 2
            ),
            topLeft = Offset(w * 0.06f, y - glowH / 2),
            size = GeoSize(w * 0.88f, glowH)
        )
        drawLine(
            Brush.horizontalGradient(
                listOf(Color.Transparent, laser, laser, Color.Transparent),
                startX = w * 0.06f, endX = w * 0.94f
            ),
            Offset(w * 0.06f, y), Offset(w * 0.94f, y),
            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round
        )
    }
}

// -------------------------------------------------------------------------------------
// Camera
// -------------------------------------------------------------------------------------

@Composable
private fun CameraPermissionPrompt(onRequest: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(BtIcon.BarcodeScanner.vector, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(Spacing.lg))
        Text("Camera access needed", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(Spacing.sm))
        Text(
            "Barcodes are decoded on this phone. Nothing is uploaded.",
            color = Color.White.copy(alpha = 0.65f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.xl))
        PrimaryButton(text = "Allow camera", onClick = onRequest)
        Spacer(Modifier.height(160.dp))
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun CameraPreview(analyzer: ImageAnalysis.Analyzer, onCamera: (Camera) -> Unit) {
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
            val preview = CameraXPreview.Builder().setResolutionSelector(resolution).build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolution)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(analysisExecutor, analyzer) }
            try {
                p.unbindAll()
                val cam = p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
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
                // No back camera, or camera in use by another app.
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
private fun ManualSendDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        icon = { Icon(BtIcon.Keyboard.vector, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Type to PC") },
        text = {
            Column {
                Text(
                    "For torn or unreadable labels. Sent with your configured suffix.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(Spacing.lg))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Barcode or text") },
                    singleLine = true,
                    textStyle = MonoStyles.value,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(text.trim()) }, enabled = text.isNotBlank()) {
                Icon(BtIcon.Send.vector, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.xs + Spacing.xxs))
                Text("Send")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// -------------------------------------------------------------------------------------
// Previews (camera replaced by a dark gradient)
// -------------------------------------------------------------------------------------

@Composable
internal fun FakeCameraFeed() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Color(0xFF3A4350), Color(0xFF1A1F26), Color(0xFF0B0D10)), radius = 1400f)
        )
    ) {
        // A pretend product label with a barcode, so the reticle has something to frame.
        Canvas(Modifier.align(Alignment.Center).offset(y = (-72).dp).fillMaxWidth(0.55f).aspectRatio(1.9f)) {
            drawRoundRect(Color(0xFFEDEBE6), cornerRadius = CornerRadius(10.dp.toPx()))
            val widths = listOf(3, 1, 2, 1, 4, 1, 1, 3, 2, 1, 3, 1, 2, 4, 1, 2, 1, 3, 1, 2, 1, 4, 2, 1, 3)
            val unit = size.width * 0.84f / widths.sum().times(1.6f)
            var x = size.width * 0.08f
            widths.forEachIndexed { i, wd ->
                if (i % 2 == 0) drawRect(Color(0xFF15171A), Offset(x, size.height * 0.16f), GeoSize(wd * unit, size.height * 0.62f))
                x += wd * unit * 1.6f
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun ScannerPreview() = BtScannerTheme {
    ScannerScreen(
        connection = HidConnectionState.Connected(HostDevice("Billing-Counter-PC", "A4:C3:F0:85:1D:22", true)),
        hasCameraPermission = true, oneDimensionalOnly = false, scanMode = ScanMode.CONTINUOUS,
        lastScan = ScanRecord("8901030865278", "EAN_13", 1L, sentToPc = true),
        scanTick = 0, triggerActive = false, torchOn = false, torchAvailable = true,
        snackbarHostState = SnackbarHostState(),
        onRequestCamera = {}, onOpenConnect = {}, onToggleFormat = {}, onToggleTorch = {}, onModeChange = {},
        onResend = {}, onManualSend = {}, onTriggerPress = {}, onTriggerRelease = {},
        camera = { FakeCameraFeed() }
    )
}
