package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.EyeVisionVerificationResult
import com.example.cv.EyeCaptureAnalysis
import com.example.cv.EyeCvAnalyzer
import com.example.cv.EyeCvLiveTelemetry
import com.example.cv.OpticalMathEngine
import com.example.data.DeviceCalibrationState
import com.example.model.EyeMeasurementRecord
import com.example.model.PatientRecord
import com.example.ui.AiTaskState
import com.example.ui.NexvueMainViewModel
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.ClinicalAmberContainer
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.ClinicalEmeraldContainer
import com.example.ui.theme.ClinicalWhite
import com.example.ui.theme.NexvueCyanAccent
import com.example.ui.theme.NexvueDeepNavy
import com.example.ui.theme.NexvueLuminousCyan
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@Composable
fun EyeMeasurementStudioScreen(
    viewModel: NexvueMainViewModel,
    calibration: DeviceCalibrationState,
    patients: List<PatientRecord>,
    eyeAiState: AiTaskState<EyeVisionVerificationResult>,
    onSendToDigitalFitting: (Double, Double, Double) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var measurementMode by remember { mutableStateOf("DISTANCE") }
    var useFrontCamera by remember { mutableStateOf(false) }
    var liveTelemetry by remember { mutableStateOf(EyeCvLiveTelemetry()) }
    var repeatabilitySamples by remember { mutableStateOf<List<Double>>(emptyList()) }
    var captureAnalysis by remember { mutableStateOf<EyeCaptureAnalysis?>(null) }

    // Calibration UI state
    var showCalibrationPanel by remember { mutableStateOf(false) }
    var refCardPixelSlider by remember { mutableFloatStateOf(580f) }
    var workingDistanceCm by remember { mutableIntStateOf(calibration.workingDistanceCm) }

    // Manual clinician verification & adjustment values
    var rightMonoPd by remember { mutableDoubleStateOf(31.5) }
    var leftMonoPd by remember { mutableDoubleStateOf(31.5) }
    var fittingHeightMm by remember { mutableDoubleStateOf(18.5) }
    var verifiedByClinician by remember { mutableStateOf(false) }
    var selectedPatient by remember(patients) { mutableStateOf(patients.firstOrNull()) }
    var customPatientCode by remember { mutableStateOf("NVX-WALKIN-01") }
    var clinicalNote by remember { mutableStateOf("") }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    BackHandler(enabled = captureAnalysis != null) {
        captureAnalysis = null
        repeatabilitySamples = emptyList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI EYE MEASUREMENT STUDIO",
                        style = MaterialTheme.typography.labelMedium,
                        color = NexvueCyanAccent
                    )
                    Text("Guided Optical Capture", style = MaterialTheme.typography.headlineMedium)
                }
                OutlinedButton(
                    onClick = { showCalibrationPanel = !showCalibrationPanel },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_calibration_button")
                ) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (calibration.referenceCardCalibrated) "Calibrated" else "Calibrate")
                }
            }
        }

        // Calibration warning when uncalibrated
        if (!calibration.referenceCardCalibrated) {
            item {
                Surface(
                    color = ClinicalAmberContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ClinicalAmber.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = ClinicalAmber)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Device camera is uncalibrated. Smartphone measurements without a reference scale are estimates and require clinician verification.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ClinicalAmber
                        )
                    }
                }
            }
        }

        // Reference Scale & Device Calibration Card
        if (showCalibrationPanel) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("85.6 mm Reference-Card & Device Calibration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Device: ${calibration.deviceModelLabel} • Active Scale: ${"%.4f".format(calibration.mmPerPixelAtRefDistance)} mm/px @ $workingDistanceCm cm",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Align a standard ISO/IEC 7810 ID-1 card (85.6 mm width) in the viewfinder frame and match its pixel span (${refCardPixelSlider.toInt()} px):",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = refCardPixelSlider,
                            onValueChange = { refCardPixelSlider = it },
                            valueRange = 280f..900f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("External Macro / Calibration Clip Attached", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = calibration.externalMacroAccessory,
                                onCheckedChange = { viewModel.toggleExternalMacro(it) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    viewModel.calibrateWithReferenceCard(
                                        refCardPixelSlider.toDouble(),
                                        workingDistanceCm,
                                        calibration.externalMacroAccessory
                                    )
                                    showCalibrationPanel = false
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save Calibration")
                            }
                            OutlinedButton(
                                onClick = { viewModel.resetCalibration() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }
        }

        // Measurement Mode Chips (Scrollable for narrow screens)
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("DISTANCE", "NEAR", "CALIBRATED_REFERENCE")) { mode ->
                    FilterChip(
                        selected = measurementMode == mode,
                        onClick = { measurementMode = mode },
                        label = { Text(mode.replace("_", " ")) }
                    )
                }
            }
        }

        // Camera Viewfinder or Captured Annotated View
        item {
            if (!hasCameraPermission) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, NexvueLuminousCyan.copy(alpha = 0.25f)),
                    colors = CardDefaults.cardColors(containerColor = NexvueDeepNavy)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = NexvueLuminousCyan.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "Camera Required",
                                    tint = NexvueLuminousCyan,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            "Camera Permission Required",
                            style = MaterialTheme.typography.titleLarge,
                            color = ClinicalWhite
                        )
                        Text(
                            "Grant camera access to run real-time ocular alignment, focus sharpness, lighting verification, and CV pupil/iris localization.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ClinicalWhite.copy(alpha = 0.84f)
                        )
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexvueLuminousCyan,
                                contentColor = NexvueDeepNavy
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("grant_camera_permission_button")
                        ) {
                            Text("Enable Camera Studio", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else if (captureAnalysis == null) {
                // Live CameraX Preview + Precision Optical HUD Overlay
                val aligned = liveTelemetry.eyesAligned
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(430.dp),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        width = if (aligned) 2.dp else 1.dp,
                        color = if (aligned) ClinicalEmerald else NexvueLuminousCyan.copy(alpha = 0.45f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }
                            },
                            update = { previewView ->
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val analyzer = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                            .also { analysis ->
                                                analysis.setAnalyzer(
                                                    cameraExecutor,
                                                    EyeCvAnalyzer(
                                                        calibrationProvider = { calibration },
                                                        onTelemetry = { t ->
                                                            liveTelemetry = t
                                                            if (t.eyesAligned && repeatabilitySamples.size < 5) {
                                                                repeatabilitySamples = (repeatabilitySamples + t.estimatedBinocularIpdMm).takeLast(5)
                                                            }
                                                        }
                                                    )
                                                )
                                            }
                                        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                                        else CameraSelector.DEFAULT_BACK_CAMERA
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            selector,
                                            preview,
                                            imageCapture,
                                            analyzer
                                        )
                                    } catch (_: Exception) {
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Precision Clinical HUD & Pupil/Iris Tracking Overlay
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val reticleColor = if (aligned) ClinicalEmerald else NexvueLuminousCyan
                            val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                            // Viewfinder L-brackets for optical frame alignment
                            val padX = w * 0.08f
                            val topY = h * 0.16f
                            val botY = h * 0.72f
                            val corner = 26f
                            val bracketStroke = 3f
                            // Top-left
                            drawLine(reticleColor, Offset(padX, topY), Offset(padX + corner, topY), bracketStroke)
                            drawLine(reticleColor, Offset(padX, topY), Offset(padX, topY + corner), bracketStroke)
                            // Top-right
                            drawLine(reticleColor, Offset(w - padX, topY), Offset(w - padX - corner, topY), bracketStroke)
                            drawLine(reticleColor, Offset(w - padX, topY), Offset(w - padX, topY + corner), bracketStroke)
                            // Bottom-left
                            drawLine(reticleColor, Offset(padX, botY), Offset(padX + corner, botY), bracketStroke)
                            drawLine(reticleColor, Offset(padX, botY), Offset(padX, botY - corner), bracketStroke)
                            // Bottom-right
                            drawLine(reticleColor, Offset(w - padX, botY), Offset(w - padX - corner, botY), bracketStroke)
                            drawLine(reticleColor, Offset(w - padX, botY), Offset(w - padX, botY - corner), bracketStroke)

                            // Nasal bridge vertical axis & horizontal eye-level horizon
                            val eyeLineY = h * 0.44f
                            drawLine(
                                color = ClinicalWhite.copy(alpha = 0.28f),
                                start = Offset(w * 0.5f, topY + 12f),
                                end = Offset(w * 0.5f, botY - 12f),
                                strokeWidth = 1.5f,
                                pathEffect = dashedEffect
                            )
                            drawLine(
                                color = ClinicalWhite.copy(alpha = 0.25f),
                                start = Offset(padX + 12f, eyeLineY),
                                end = Offset(w - padX - 12f, eyeLineY),
                                strokeWidth = 1.5f,
                                pathEffect = dashedEffect
                            )

                            // Left & Right Ocular Guide Reticles
                            val odCenter = Offset(w * 0.32f, eyeLineY)
                            val osCenter = Offset(w * 0.68f, eyeLineY)
                            val guideRadius = w * 0.125f
                            listOf(odCenter, osCenter).forEach { center ->
                                drawCircle(
                                    color = reticleColor.copy(alpha = 0.72f),
                                    radius = guideRadius,
                                    center = center,
                                    style = Stroke(width = 2.5f)
                                )
                                drawCircle(
                                    color = reticleColor.copy(alpha = 0.35f),
                                    radius = guideRadius * 0.5f,
                                    center = center,
                                    style = Stroke(width = 1.5f)
                                )
                            }

                            // Live CV Pupil & Visible Iris Rings + Caliper Line
                            val od = liveTelemetry.rightPupilNorm
                            val os = liveTelemetry.leftPupilNorm
                            if (od != null && os != null) {
                                val odPt = Offset(od.x * w, od.y * h)
                                val osPt = Offset(os.x * w, os.y * h)
                                drawLine(
                                    color = NexvueLuminousCyan,
                                    start = odPt,
                                    end = osPt,
                                    strokeWidth = 3f
                                )
                                // Mid-bridge tick
                                val midPt = Offset((odPt.x + osPt.x) / 2f, (odPt.y + osPt.y) / 2f)
                                drawLine(
                                    color = Color.Yellow,
                                    start = Offset(midPt.x, midPt.y - 10f),
                                    end = Offset(midPt.x, midPt.y + 10f),
                                    strokeWidth = 2.5f
                                )
                                drawCircle(
                                    color = Color.Yellow,
                                    radius = (liveTelemetry.rightPupilRadiusNorm * w).coerceIn(6f, 28f),
                                    center = odPt,
                                    style = Stroke(width = 2.5f)
                                )
                                drawCircle(
                                    color = NexvueLuminousCyan,
                                    radius = (liveTelemetry.rightIrisRadiusNorm * w).coerceIn(16f, 54f),
                                    center = odPt,
                                    style = Stroke(width = 2f)
                                )
                                drawCircle(
                                    color = Color.Yellow,
                                    radius = (liveTelemetry.leftPupilRadiusNorm * w).coerceIn(6f, 28f),
                                    center = osPt,
                                    style = Stroke(width = 2.5f)
                                )
                                drawCircle(
                                    color = NexvueLuminousCyan,
                                    radius = (liveTelemetry.leftIrisRadiusNorm * w).coerceIn(16f, 54f),
                                    center = osPt,
                                    style = Stroke(width = 2f)
                                )
                            }
                        }

                        // Top HUD Status Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(NexvueDeepNavy.copy(alpha = 0.85f), Color.Transparent)
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = NexvueDeepNavy.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ClinicalWhite.copy(alpha = 0.16f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (liveTelemetry.focusSharpnessScore >= 45f) ClinicalEmerald else ClinicalAmber)
                                        )
                                        Text(
                                            text = "${liveTelemetry.lightingCondition.label} • Focus ${liveTelemetry.focusSharpnessScore.toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ClinicalWhite
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { useFrontCamera = !useFrontCamera },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NexvueDeepNavy.copy(alpha = 0.88f))
                            ) {
                                Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Switch Camera", tint = ClinicalWhite)
                            }
                        }

                        // Bottom HUD Telemetry & Capture Bar
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            NexvueDeepNavy.copy(alpha = 0.78f),
                                            Color(0xFF021127).copy(alpha = 0.94f)
                                        )
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = liveTelemetry.guidancePrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (aligned) Color(0xFF6EE7B7) else ClinicalWhite
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HudMetricBadge("IPD", "${liveTelemetry.estimatedBinocularIpdMm} mm")
                                    HudMetricBadge("PUPIL", "${liveTelemetry.estimatedRightPupilMm} mm")
                                    HudMetricBadge("CONF", "${liveTelemetry.confidenceScore.toInt()}%")
                                }
                                Button(
                                    onClick = {
                                        imageCapture.takePicture(
                                            cameraExecutor,
                                            object : ImageCapture.OnImageCapturedCallback() {
                                                override fun onCaptureSuccess(image: ImageProxy) {
                                                    val bmp = imageProxyToBitmap(image)
                                                    image.close()
                                                    if (bmp != null) {
                                                        val analysis = viewModel.analyzeCapturedEyeBitmap(
                                                            bmp,
                                                            repeatabilitySamples
                                                        )
                                                        scope.launch {
                                                            captureAnalysis = analysis
                                                            rightMonoPd = analysis.telemetry.estimatedRightMonoIpdMm
                                                            leftMonoPd = analysis.telemetry.estimatedLeftMonoIpdMm
                                                            viewModel.resetEyeAiVerification()
                                                        }
                                                    }
                                                }

                                                override fun onError(exception: ImageCaptureException) {
                                                    scope.launch {
                                                        saveMessage = "Capture failed: ${exception.localizedMessage}"
                                                    }
                                                }
                                            }
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NexvueLuminousCyan,
                                        contentColor = NexvueDeepNavy
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("capture_eye_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Capture", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            } else {
                // Captured Frame Review + Landmarks + Measurements
                val analysis = captureAnalysis!!
                val t = analysis.telemetry
                val effectiveBinocular = if (measurementMode == "NEAR") {
                    OpticalMathEngine.nearPdFromDistance(rightMonoPd + leftMonoPd)
                } else {
                    ((rightMonoPd + leftMonoPd) * 10.0).toInt() / 10.0
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Captured Ocular Analysis", style = MaterialTheme.typography.titleLarge)
                            OutlinedButton(onClick = {
                                captureAnalysis = null
                                repeatabilitySamples = emptyList()
                            }) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retake")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            Image(
                                bitmap = analysis.bitmap.asImageBitmap(),
                                contentDescription = "Captured ocular analysis frame",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val od = t.rightPupilNorm
                                val os = t.leftPupilNorm
                                if (od != null && os != null) {
                                    val odPt = Offset(od.x * size.width, od.y * size.height)
                                    val osPt = Offset(os.x * size.width, os.y * size.height)
                                    drawLine(NexvueLuminousCyan, odPt, osPt, strokeWidth = 3f)
                                    drawCircle(Color.Yellow, 18f, odPt, style = Stroke(3f))
                                    drawCircle(Color.Yellow, 18f, osPt, style = Stroke(3f))
                                }
                            }
                        }

                        // Confidence Progress & Repeatability
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Measurement Confidence", style = MaterialTheme.typography.labelLarge)
                            Text("${t.confidenceScore.toInt()}% • Spread ${"%.1f".format(analysis.repeatabilitySpreadMm)} mm", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
                        }
                        LinearProgressIndicator(
                            progress = { (t.confidenceScore / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Metrics Grid: IPD, Pupil Diameter, Visible Iris
                        MeasurementMetricRow("Binocular IPD ($measurementMode)", "$effectiveBinocular mm", "Monocular OD $rightMonoPd / OS $leftMonoPd mm")
                        MeasurementMetricRow("Pupil Diameter (${t.lightingCondition.label})", "OD ${t.estimatedRightPupilMm} mm / OS ${t.estimatedLeftPupilMm} mm", "Documented ambient luminance: ${t.meanLuminance.toInt()} luma")
                        MeasurementMetricRow("Visible Iris (HVID Estimate)", "OD ${t.estimatedRightIrisMm} mm / OS ${t.estimatedLeftIrisMm} mm", "Distinct from true anatomical corneal diameter")

                        // Warnings
                        analysis.warnings.forEach { w ->
                            Surface(color = ClinicalAmberContainer, shape = RoundedCornerShape(10.dp)) {
                                Text(w, style = MaterialTheme.typography.bodyMedium, color = ClinicalAmber, modifier = Modifier.padding(10.dp))
                            }
                        }

                        // Gemini AI Capture Verification
                        OutlinedButton(
                            onClick = {
                                viewModel.verifyEyeCaptureWithAi(
                                    analysis.bitmap,
                                    "IPD=$effectiveBinocular mm, Pupil OD/OS=${t.estimatedRightPupilMm}/${t.estimatedLeftPupilMm} mm, Focus=${t.focusSharpnessScore.toInt()}%, Lighting=${t.lightingCondition.label}"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_verify_eye_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Run Gemini 4 Carbon Quality & Symmetry Audit")
                        }

                        when (eyeAiState) {
                            is AiTaskState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                            is AiTaskState.Success -> {
                                val res = eyeAiState.data
                                Surface(
                                    color = if (res.imageQualityPass) ClinicalEmeraldContainer else ClinicalAmberContainer,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "AI Vision Audit • Reliability ${res.estimatedReliabilityPercent}%",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("Pupil: ${res.pupilClarityNote}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Limbus/Iris: ${res.limbusNote}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Corneal Reflex: ${res.cornealReflexSymmetry}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Guidance: ${res.clinicianGuidance}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            is AiTaskState.Error -> {
                                Text(eyeAiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            }
                            else -> Unit
                        }

                        // Manual Clinician Verification & Override Sliders
                        Text("Manual Clinician Verification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("OD Monocular PD: ${"%.1f".format(rightMonoPd)} mm", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = rightMonoPd.toFloat(),
                            onValueChange = { rightMonoPd = ((it * 2f).toInt() / 2.0) },
                            valueRange = 24f..39f
                        )
                        Text("OS Monocular PD: ${"%.1f".format(leftMonoPd)} mm", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = leftMonoPd.toFloat(),
                            onValueChange = { leftMonoPd = ((it * 2f).toInt() / 2.0) },
                            valueRange = 24f..39f
                        )
                        Text("Fitting Height: ${"%.1f".format(fittingHeightMm)} mm", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = fittingHeightMm.toFloat(),
                            onValueChange = { fittingHeightMm = ((it * 2f).toInt() / 2.0) },
                            valueRange = 12f..32f
                        )

                        // Patient Attachment & Save
                        if (patients.isNotEmpty()) {
                            Text("Link to Patient Record:", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(patients, key = { it.id }) { p ->
                                    FilterChip(
                                        selected = selectedPatient?.id == p.id,
                                        onClick = { selectedPatient = p },
                                        label = { Text(p.patientCode) }
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = customPatientCode,
                                onValueChange = { customPatientCode = it },
                                label = { Text("Patient Reference Code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = clinicalNote,
                            onValueChange = { clinicalNote = it },
                            label = { Text("Clinician Observation Note") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = verifiedByClinician,
                                onCheckedChange = { verifiedByClinician = it }
                            )
                            Text(
                                "I confirm manual clinician verification of these optical parameters.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (saveMessage != null) {
                            Text(saveMessage!!, color = ClinicalEmerald, style = MaterialTheme.typography.bodyMedium)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val record = EyeMeasurementRecord(
                                            patientId = selectedPatient?.id ?: "walkin",
                                            patientCode = selectedPatient?.patientCode ?: customPatientCode.ifBlank { "NVX-WALKIN" },
                                            measurementMode = measurementMode,
                                            binocularIpdMm = effectiveBinocular,
                                            rightMonoIpdMm = rightMonoPd,
                                            leftMonoIpdMm = leftMonoPd,
                                            rightPupilDiameterMm = t.estimatedRightPupilMm,
                                            leftPupilDiameterMm = t.estimatedLeftPupilMm,
                                            rightVisibleIrisMm = t.estimatedRightIrisMm,
                                            leftVisibleIrisMm = t.estimatedLeftIrisMm,
                                            lightingLuxLevel = t.lightingCondition.name,
                                            focusSharpnessScore = t.focusSharpnessScore.toDouble(),
                                            confidenceScore = t.confidenceScore.toDouble(),
                                            calibrationSource = analysis.calibrationSource,
                                            verifiedByClinician = verifiedByClinician,
                                            fittingHeightMm = fittingHeightMm,
                                            clinicalNote = clinicalNote
                                        )
                                        val res = viewModel.saveMeasurement(record)
                                        saveMessage = res.fold(
                                            onSuccess = { "Measurement saved to clinical record." },
                                            onFailure = { "Save failed: ${it.localizedMessage}" }
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_measurement_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Record")
                            }

                            OutlinedButton(
                                onClick = { onSendToDigitalFitting(rightMonoPd, leftMonoPd, fittingHeightMm) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fit & Order")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMetricBadge(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ClinicalWhite.copy(alpha = 0.65f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = NexvueLuminousCyan,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MeasurementMetricRow(title: String, value: String, subtitle: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return try {
        val raw = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees
        if (rotation == 0) raw
        else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        }
    } catch (_: Exception) {
        null
    }
}
