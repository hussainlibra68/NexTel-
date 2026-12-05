package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.LensInspectionResult
import com.example.ui.AiTaskState
import com.example.ui.NexvueMainViewModel
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.ClinicalAmberContainer
import com.example.ui.theme.ClinicalCrimson
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.NexvueCyanAccent
import com.example.ui.theme.NexvueLuminousCyan

@Composable
fun LensInspectionScreen(
    viewModel: NexvueMainViewModel,
    inspectionState: AiTaskState<LensInspectionResult>
) {
    val context = LocalContext.current
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var inspectionContext by remember { mutableStateOf("Post-edging AR coated ophthalmic lens surface inspection") }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    val quickCameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) selectedBitmap = bmp
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("AI LENS INSPECTION STUDIO", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
            Text("Optical Surface & Coating Inspection", style = MaterialTheme.typography.headlineMedium)
        }

        item {
            Surface(color = ClinicalAmberContainer, shape = RoundedCornerShape(12.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = ClinicalAmber)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Technical Scope: Visual photo inspection detects surface scratches, dust/smudges, coating haze, and capture artifacts. It cannot measure UV400 filtration, refractive index, or blue-light spectrum — dedicated optical lab instruments are required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ClinicalAmber
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_lens_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photo Picker")
                        }
                        OutlinedButton(
                            onClick = { quickCameraLauncher.launch(null) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Capture Photo")
                        }
                    }

                    OutlinedTextField(
                        value = inspectionContext,
                        onValueChange = { inspectionContext = it },
                        label = { Text("Inspection Context / Lighting Setup") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (selectedBitmap != null) {
                        val defects = (inspectionState as? AiTaskState.Success)?.data?.defects.orEmpty()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            Image(
                                bitmap = selectedBitmap!!.asImageBitmap(),
                                contentDescription = "Selected lens for surface inspection",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                defects.forEach { d ->
                                    val color = when (d.severity.lowercase()) {
                                        "high" -> ClinicalCrimson
                                        "moderate" -> ClinicalAmber
                                        else -> NexvueLuminousCyan
                                    }
                                    drawCircle(
                                        color = color,
                                        radius = (d.radiusNorm * size.minDimension).coerceIn(18f, 90f),
                                        center = Offset(d.xNorm * size.width, d.yNorm * size.height),
                                        style = Stroke(width = 4f)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.inspectLensBitmap(selectedBitmap!!, inspectionContext) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("run_lens_inspection_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Analyze Surface with Gemini 4 Carbon")
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "Select or capture a close-up dark-field lens photo to highlight scratches, contamination, or coating irregularities.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        when (inspectionState) {
            is AiTaskState.Loading -> {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Inspecting optical surface via Gemini 4 Carbon...")
                        }
                    }
                }
            }
            is AiTaskState.Success -> {
                val res = inspectionState.data
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Condition: ${res.overallCondition}", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Image Quality: ${if (res.imageQualityAdequate) "Adequate for Visual Screening" else "Poor Focus / Lighting"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (res.imageQualityAdequate) ClinicalEmerald else ClinicalAmber
                            )
                            Text(res.summary, style = MaterialTheme.typography.bodyLarge)
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Text(res.opticalLabLimitationNotice, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
                items(res.defects) { d ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${d.category} • ${d.severity}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(d.description, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text("${d.confidencePercent}%", style = MaterialTheme.typography.labelLarge, color = NexvueCyanAccent)
                        }
                    }
                }
            }
            is AiTaskState.Error -> {
                item {
                    Text(inspectionState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            else -> Unit
        }
    }
}
