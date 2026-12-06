package app.pantryvault.android.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.provider.Settings
import android.util.Size
import android.view.HapticFeedbackConstants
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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.pantryvault.android.ui.theme.JetBrainsMonoFontFamily
import java.util.concurrent.Executors

enum class ScanMode(val label: String) {
    ADD_STOCK("Add Stock"),
    QUICK_CONSUME("Quick Consume"),
}

@Composable
fun ScannerScreen(
    isPaused: Boolean,
    rapidUnpackMode: Boolean,
    scanBeepEnabled: Boolean,
    scanMode: ScanMode,
    onScanModeChange: (ScanMode) -> Unit,
    onToggleRapidMode: () -> Unit,
    onBarcodeDetected: (DecodedBarcode) -> Unit,
    onAddManualWithoutBarcode: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var showManualCodeDialog by remember { mutableStateOf(false) }
    var lastAnnouncement by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val currentOnDetected by rememberUpdatedState(onBarcodeDetected)
    val currentBeep by rememberUpdatedState(scanBeepEnabled)

    val handleDecoded: (DecodedBarcode) -> Unit = remember {
        { decoded ->
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            if (currentBeep) {
                try {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60)
                    tg.startTone(ToneGenerator.TONE_PROP_ACK, 120)
                    tg.release()
                } catch (_: Exception) {
                }
            }
            lastAnnouncement = "Barcode detected: ${decoded.value}"
            currentOnDetected(decoded)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            CameraPreviewWithZxing(
                isPaused = isPaused,
                rapidUnpackMode = rapidUnpackMode,
                scanMode = scanMode,
                onScanModeChange = onScanModeChange,
                onToggleRapidMode = onToggleRapidMode,
                onDecoded = handleDecoded,
                onOpenManualCode = { showManualCodeDialog = true },
                onClose = onClose,
                announcement = lastAnnouncement,
            )
        } else {
            CameraPermissionFallback(
                permissionRequestedOnce = permissionRequestedOnce,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    runCatching { context.startActivity(intent) }
                },
                onTypeBarcodeManually = { showManualCodeDialog = true },
                onAddWithoutBarcode = onAddManualWithoutBarcode,
                onClose = onClose,
            )
        }
    }

    if (showManualCodeDialog) {
        ManualBarcodeDialog(
            onDismiss = { showManualCodeDialog = false },
            onSubmit = { code ->
                showManualCodeDialog = false
                handleDecoded(DecodedBarcode(value = code.trim(), format = "MANUAL"))
            },
        )
    }
}

@Composable
private fun CameraPreviewWithZxing(
    isPaused: Boolean,
    rapidUnpackMode: Boolean,
    scanMode: ScanMode,
    onScanModeChange: (ScanMode) -> Unit,
    onToggleRapidMode: () -> Unit,
    onDecoded: (DecodedBarcode) -> Unit,
    onOpenManualCode: () -> Unit,
    onClose: () -> Unit,
    announcement: String,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPaused by rememberUpdatedState(isPaused)

    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(cameraRef) {
                detectTransformGestures { _, _, zoom, _ ->
                    val cam = cameraRef ?: return@detectTransformGestures
                    val zoomState = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                    val next = (zoomRatio * zoom).coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                    zoomRatio = next
                    cam.cameraControl.setZoomRatio(next)
                }
            },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }

                previewView.setOnTouchListener { v, event ->
                    if (event.action == MotionEvent.ACTION_UP) {
                        val factory = previewView.meteringPointFactory
                        val point = factory.createPoint(event.x, event.y)
                        val action = FocusMeteringAction.Builder(point).build()
                        cameraRef?.cameraControl?.startFocusAndMetering(action)
                        v.performClick()
                    }
                    true
                }

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener(
                    {
                        try {
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }

                            val resolutionSelector = ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(1280, 720),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                    ),
                                )
                                .build()

                            val analysis = ImageAnalysis.Builder()
                                .setResolutionSelector(resolutionSelector)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also {
                                    it.setAnalyzer(
                                        executor,
                                        BarcodeAnalyzer(
                                            isPausedProvider = { currentPaused },
                                            onBarcodeDecoded = { decoded ->
                                                ContextCompat.getMainExecutor(ctx).execute {
                                                    onDecoded(decoded)
                                                }
                                            },
                                        ),
                                    )
                                }

                            provider.unbindAll()
                            cameraRef = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis,
                            )
                        } catch (_: Exception) {
                        }
                    },
                    ContextCompat.getMainExecutor(ctx),
                )
                previewView
            },
        )

        // Viewfinder reticle overlay with animated scan beam
        ScannerReticleOverlay(
            accentColor = if (scanMode == ScanMode.ADD_STOCK) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.secondary
            },
            isPaused = isPaused,
        )

        // Screen reader live region announcement
        if (announcement.isNotEmpty()) {
            Text(
                text = announcement,
                color = Color.Transparent,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        // Top controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("scanner_close_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close scanner",
                    tint = Color.White,
                )
            }

            // Mode switcher pill: Add Stock vs Quick Consume
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(24.dp),
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    ScanMode.entries.forEach { mode ->
                        val selected = mode == scanMode
                        Surface(
                            onClick = { onScanModeChange(mode) },
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("scan_mode_${mode.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (mode == ScanMode.ADD_STOCK) Icons.Default.Add else Icons.Default.RemoveCircleOutline,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }

            // Torch toggle
            IconButton(
                onClick = {
                    val next = !torchEnabled
                    torchEnabled = next
                    cameraRef?.cameraControl?.enableTorch(next)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (torchEnabled) MaterialTheme.colorScheme.secondary else Color.Black.copy(alpha = 0.55f),
                    )
                    .testTag("scanner_torch_button"),
            ) {
                Icon(
                    imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight",
                    tint = Color.White,
                )
            }
        }

        // Bottom ergonomics bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (scanMode == ScanMode.ADD_STOCK) {
                    "Point at any grocery barcode — recognized offline forever"
                } else {
                    "Scan item to deduct earliest-expiring (FEFO) batch"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onToggleRapidMode,
                    color = if (rapidUnpackMode) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        Color.Black.copy(alpha = 0.65f)
                    },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.testTag("scanner_rapid_mode_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (rapidUnpackMode) "Rapid Unpack: ON" else "Rapid Unpack",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    onClick = onOpenManualCode,
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.testTag("scanner_type_code_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Type Code",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay(
    accentColor: Color,
    isPaused: Boolean,
) {
    val transition = rememberInfiniteTransition(label = "scan_beam")
    val beamProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "beam_y",
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val boxWidth = size.width * 0.78f
        val boxHeight = (boxWidth * 0.62f).coerceAtMost(size.height * 0.36f)
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) / 2f
        val cornerRadius = 20.dp.toPx()

        val cutout = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(left, top, left + boxWidth, top + boxHeight),
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                ),
            )
        }

        clipPath(cutout, clipOp = ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.56f))
        }

        // Crisp border frame
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        // Bold corner brackets
        val stroke = 4.dp.toPx()
        val arm = 26.dp.toPx()
        // Top-left
        drawLine(accentColor, Offset(left, top + arm), Offset(left, top), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(left, top), Offset(left + arm, top), stroke, StrokeCap.Round)
        // Top-right
        drawLine(accentColor, Offset(left + boxWidth - arm, top), Offset(left + boxWidth, top), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(left + boxWidth, top), Offset(left + boxWidth, top + arm), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(accentColor, Offset(left, top + boxHeight - arm), Offset(left, top + boxHeight), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(left, top + boxHeight), Offset(left + arm, top + boxHeight), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(accentColor, Offset(left + boxWidth - arm, top + boxHeight), Offset(left + boxWidth, top + boxHeight), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(left + boxWidth, top + boxHeight - arm), Offset(left + boxWidth, top + boxHeight), stroke, StrokeCap.Round)

        if (!isPaused) {
            val y = top + 16.dp.toPx() + (boxHeight - 32.dp.toPx()) * beamProgress
            drawLine(
                color = accentColor.copy(alpha = 0.85f),
                start = Offset(left + 14.dp.toPx(), y),
                end = Offset(left + boxWidth - 14.dp.toPx(), y),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    permissionRequestedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onTypeBarcodeManually: () -> Unit,
    onAddWithoutBarcode: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("camera_fallback_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(84.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Offline Barcode Scanner",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Camera access lets PantryVault decode barcodes 100% locally on your device. No camera frames or barcodes ever leave your phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            if (!permissionRequestedOnce) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth().testTag("request_camera_permission_button"),
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Allow Camera Access")
                }
            } else {
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth().testTag("open_app_settings_button"),
                ) {
                    Text("Open Android App Settings")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onTypeBarcodeManually,
                modifier = Modifier.fillMaxWidth().testTag("manual_barcode_fallback_button"),
            ) {
                Icon(Icons.Default.Keyboard, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Enter Barcode Number Manually")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onAddWithoutBarcode,
                modifier = Modifier.fillMaxWidth().testTag("add_without_barcode_fallback_button"),
            ) {
                Text("Add Item Without Barcode")
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ManualBarcodeDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enter Barcode Manually") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "For damaged or glossy barcodes, enter the digits printed below the bars.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Barcode digits") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("manual_barcode_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(code) },
                enabled = code.trim().isNotEmpty(),
                modifier = Modifier.testTag("manual_barcode_lookup_button"),
            ) {
                Text("Look Up")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
