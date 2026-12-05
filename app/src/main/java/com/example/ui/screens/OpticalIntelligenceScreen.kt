package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.LensRecommendationOutput
import com.example.cv.LensThicknessInput
import com.example.cv.OpticalMathEngine
import com.example.model.MyopiaProgressionRecord
import com.example.model.PatientRecord
import com.example.ui.AiTaskState
import com.example.ui.NexvueMainViewModel
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.ClinicalAmberContainer
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.ClinicalEmeraldContainer
import com.example.ui.theme.NexvueCyanAccent
import com.example.ui.theme.NexvueDeepNavy
import com.example.ui.theme.NexvueLuminousCyan
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpticalIntelligenceScreen(
    viewModel: NexvueMainViewModel,
    initialTab: Int = 0,
    patients: List<PatientRecord>,
    myopiaLogs: List<MyopiaProgressionRecord>,
    recommendationState: AiTaskState<LensRecommendationOutput>,
    quickBriefState: AiTaskState<String>,
    initialRightPd: Double,
    initialLeftPd: Double,
    initialFittingHeight: Double,
    onCreateOrderFromFitting: (String, Double, Double, Double, String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val tabs = listOf("Recommend", "Thickness", "Fitting", "Myopia")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> LensRecommendationTab(viewModel, recommendationState)
            1 -> LensThicknessCalculatorTab()
            2 -> DigitalFittingAssistantTab(
                viewModel = viewModel,
                quickBriefState = quickBriefState,
                initialRightPd = initialRightPd,
                initialLeftPd = initialLeftPd,
                initialFittingHeight = initialFittingHeight,
                onCreateOrder = onCreateOrderFromFitting
            )
            3 -> MyopiaManagementTab(viewModel, patients, myopiaLogs)
        }
    }
}

@Composable
private fun LensRecommendationTab(
    viewModel: NexvueMainViewModel,
    recommendationState: AiTaskState<LensRecommendationOutput>
) {
    var odSph by remember { mutableStateOf("-3.50") }
    var odCyl by remember { mutableStateOf("-1.25") }
    var odAxis by remember { mutableStateOf("180") }
    var odAdd by remember { mutableStateOf("0.00") }
    var osSph by remember { mutableStateOf("-3.25") }
    var osCyl by remember { mutableStateOf("-1.00") }
    var osAxis by remember { mutableStateOf("175") }
    var osAdd by remember { mutableStateOf("0.00") }
    var frameDims by remember { mutableStateOf("52-18-140") }
    var preferredIndex by remember { mutableStateOf("1.60") }
    var usageProfile by remember { mutableStateOf("Night driving + 8h daily software monitor work") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("AI Lens Recommendation Engine", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Powered by Gemini 4 Carbon (High Reasoning) against verified Nexvue optical portfolio.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Right Eye (OD) Rx", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(odSph, { odSph = it }, label = { Text("Sph") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(odCyl, { odCyl = it }, label = { Text("Cyl") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(odAxis, { odAxis = it }, label = { Text("Axis") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(odAdd, { odAdd = it }, label = { Text("Add") }, modifier = Modifier.weight(1f), singleLine = true)
                    }

                    Text("Left Eye (OS) Rx", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(osSph, { osSph = it }, label = { Text("Sph") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(osCyl, { osCyl = it }, label = { Text("Cyl") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(osAxis, { osAxis = it }, label = { Text("Axis") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(osAdd, { osAdd = it }, label = { Text("Add") }, modifier = Modifier.weight(1f), singleLine = true)
                    }

                    OutlinedTextField(frameDims, { frameDims = it }, label = { Text("Frame Dimensions (A-DBL-Temple)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(usageProfile, { usageProfile = it }, label = { Text("Intended Patient Usage") }, modifier = Modifier.fillMaxWidth())

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("1.50", "1.56", "1.60", "1.67", "1.74")) { idx ->
                            FilterChip(
                                selected = preferredIndex == idx,
                                onClick = { preferredIndex = idx },
                                label = { Text("Index $idx") }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.runLensRecommendation(
                                odSphere = odSph.toDoubleOrNull() ?: 0.0,
                                odCylinder = odCyl.toDoubleOrNull() ?: 0.0,
                                odAxis = odAxis.toIntOrNull() ?: 0,
                                odAdd = odAdd.toDoubleOrNull() ?: 0.0,
                                osSphere = osSph.toDoubleOrNull() ?: 0.0,
                                osCylinder = osCyl.toDoubleOrNull() ?: 0.0,
                                osAxis = osAxis.toIntOrNull() ?: 0,
                                osAdd = osAdd.toDoubleOrNull() ?: 0.0,
                                frameDimensions = frameDims,
                                intendedUsage = usageProfile,
                                preferredIndex = preferredIndex
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_lens_recommendation_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Analyze & Recommend Nexvue Lens")
                    }
                }
            }
        }

        item {
            when (recommendationState) {
                is AiTaskState.Loading -> {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Running Gemini 4 Carbon deep optical reasoning...")
                        }
                    }
                }
                is AiTaskState.Success -> {
                    val r = recommendationState.data
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Primary Match: ${r.primaryProductName}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text("SKU: ${r.primarySku} • Index: ${r.recommendedIndex} • Coating: ${r.recommendedCoating}", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
                            Text("Alternative Option: ${r.alternativeProductName}", style = MaterialTheme.typography.titleMedium)
                            Text(r.clinicalRationale, style = MaterialTheme.typography.bodyLarge)
                            Text("Fitting Advisory: ${r.fittingAdvisory}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(color = ClinicalAmberContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(r.verificationDisclaimer, style = MaterialTheme.typography.bodyMedium, color = ClinicalAmber, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
                is AiTaskState.Error -> {
                    Text(recommendationState.message, color = MaterialTheme.colorScheme.error)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun LensThicknessCalculatorTab() {
    var sphere by remember { mutableDoubleStateOf(-4.50) }
    var cylinder by remember { mutableDoubleStateOf(-1.25) }
    var axis by remember { mutableIntStateOf(180) }
    var selectedIndex by remember { mutableDoubleStateOf(1.60) }
    var frameA by remember { mutableDoubleStateOf(52.0) }
    var frameB by remember { mutableDoubleStateOf(38.0) }
    var dbl by remember { mutableDoubleStateOf(18.0) }
    var monoPd by remember { mutableDoubleStateOf(31.5) }
    var designType by remember { mutableStateOf("Aspheric") }

    val result = remember(sphere, cylinder, axis, selectedIndex, frameA, frameB, dbl, monoPd, designType) {
        OpticalMathEngine.calculateLensThickness(
            LensThicknessInput(
                sphereDiopter = sphere,
                cylinderDiopter = cylinder,
                axisDegrees = axis,
                lensIndex = selectedIndex,
                frameAMm = frameA,
                frameBMm = frameB,
                bridgeDblMm = dbl,
                monocularPdMm = monoPd,
                designType = designType
            )
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Lens Thickness Calculator", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Cross-section sagittal edge estimation by index, decentration, and frame A/B.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Cross-section Visualization Canvas
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = NexvueDeepNavy)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Horizontal Meridian Profile (180°)", style = MaterialTheme.typography.labelMedium, color = NexvueLuminousCyan)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val midY = h / 2f
                        val scale = 8.5f
                        val nasalHalf = (result.nasalEdgeThicknessMm.toFloat() * scale).coerceIn(6f, h * 0.42f)
                        val centerHalf = (result.centerThicknessMm.toFloat() * scale).coerceIn(4f, h * 0.42f)
                        val tempHalf = (result.temporalEdgeThicknessMm.toFloat() * scale).coerceIn(6f, h * 0.42f)
                        val gridColor = Color.White.copy(alpha = 0.09f)
                        val dashed = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

                        // Subtle CAD grid & optical center axis
                        listOf(0.25f, 0.5f, 0.75f).forEach { xf ->
                            drawLine(gridColor, Offset(w * xf, 0f), Offset(w * xf, h), strokeWidth = 1f)
                        }
                        drawLine(
                            color = NexvueLuminousCyan.copy(alpha = 0.4f),
                            start = Offset(12f, midY),
                            end = Offset(w - 12f, midY),
                            strokeWidth = 1.5f,
                            pathEffect = dashed
                        )

                        val path = Path().apply {
                            moveTo(24f, midY - nasalHalf)
                            quadraticTo(w * 0.5f, midY - centerHalf, w - 24f, midY - tempHalf)
                            lineTo(w - 24f, midY + tempHalf)
                            quadraticTo(w * 0.5f, midY + centerHalf, 24f, midY + nasalHalf)
                            close()
                        }
                        drawPath(path, color = NexvueLuminousCyan.copy(alpha = 0.28f))
                        drawPath(path, color = NexvueLuminousCyan, style = Stroke(width = 3f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Nasal: ${result.nasalEdgeThicknessMm} mm", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Text("Center: ${result.centerThicknessMm} mm", style = MaterialTheme.typography.labelMedium, color = NexvueLuminousCyan)
                        Text("Temporal: ${result.temporalEdgeThicknessMm} mm", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                    Text(
                        "Blank Dia: ${result.effectiveBlankDiameterMm} mm • Est. Weight: ${result.estimatedSingleLensWeightGrams} g/lens",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Sliders
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sphere: ${"%.2f".format(sphere)} D", style = MaterialTheme.typography.labelMedium)
                    Slider(value = sphere.toFloat(), onValueChange = { sphere = ((it * 4f).toInt() / 4.0) }, valueRange = -12f..8f)

                    Text("Cylinder: ${"%.2f".format(cylinder)} D (Axis $axis°)", style = MaterialTheme.typography.labelMedium)
                    Slider(value = cylinder.toFloat(), onValueChange = { cylinder = ((it * 4f).toInt() / 4.0) }, valueRange = -6f..0f)

                    Text("Refractive Index", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(1.50, 1.56, 1.60, 1.67, 1.74)) { idx ->
                            FilterChip(
                                selected = selectedIndex == idx,
                                onClick = { selectedIndex = idx },
                                label = { Text("$idx") }
                            )
                        }
                    }

                    Text("Frame A: ${frameA.toInt()} mm | DBL: ${dbl.toInt()} mm | Mono PD: $monoPd mm", style = MaterialTheme.typography.labelMedium)
                    Slider(value = frameA.toFloat(), onValueChange = { frameA = it.toInt().toDouble() }, valueRange = 42f..62f)
                    Slider(value = monoPd.toFloat(), onValueChange = { monoPd = ((it * 2f).toInt() / 2.0) }, valueRange = 25f..38f)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Aspheric", "Spherical").forEach { d ->
                            FilterChip(selected = designType == d, onClick = { designType = d }, label = { Text(d) })
                        }
                    }
                }
            }
        }

        // Assumptions & Limitations
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Optical Calculation Assumptions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    result.assumptions.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Spacer(Modifier.height(4.dp))
                    Text("Limitations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ClinicalAmber)
                    result.limitations.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

@Composable
private fun DigitalFittingAssistantTab(
    viewModel: NexvueMainViewModel,
    quickBriefState: AiTaskState<String>,
    initialRightPd: Double,
    initialLeftPd: Double,
    initialFittingHeight: Double,
    onCreateOrder: (String, Double, Double, Double, String) -> Unit
) {
    var frameA by remember { mutableStateOf("52") }
    var frameB by remember { mutableStateOf("38") }
    var bridge by remember { mutableStateOf("18") }
    var temple by remember { mutableStateOf("140") }
    var rightPd by remember(initialRightPd) { mutableDoubleStateOf(initialRightPd) }
    var leftPd by remember(initialLeftPd) { mutableDoubleStateOf(initialLeftPd) }
    var fitHeight by remember(initialFittingHeight) { mutableDoubleStateOf(initialFittingHeight) }
    var pantoscopicTilt by remember { mutableStateOf("8°") }
    var vertexMm by remember { mutableStateOf("12 mm") }
    var clinicianVerified by remember { mutableStateOf(false) }

    val frameSummary = "${frameA.ifBlank { "52" }}-${bridge.ifBlank { "18" }}-${temple.ifBlank { "140" }} (B:${frameB.ifBlank { "38" }})"

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Digital Fitting Assistant", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Verify monocular PD, optical center height, and frame geometry prior to submitting lab orders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Frame Boxing Dimensions (mm)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(frameA, { frameA = it }, label = { Text("A (Lens W)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(frameB, { frameB = it }, label = { Text("B (Lens H)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(bridge, { bridge = it }, label = { Text("DBL") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(temple, { temple = it }, label = { Text("Temple") }, modifier = Modifier.weight(1f), singleLine = true)
                    }

                    Text("OD Monocular PD: $rightPd mm | OS Monocular PD: $leftPd mm", style = MaterialTheme.typography.labelMedium)
                    Slider(value = rightPd.toFloat(), onValueChange = { rightPd = ((it * 2f).toInt() / 2.0) }, valueRange = 24f..39f)
                    Slider(value = leftPd.toFloat(), onValueChange = { leftPd = ((it * 2f).toInt() / 2.0) }, valueRange = 24f..39f)

                    Text("Fitting / Optical Center Height: $fitHeight mm", style = MaterialTheme.typography.labelMedium)
                    Slider(value = fitHeight.toFloat(), onValueChange = { fitHeight = ((it * 2f).toInt() / 2.0) }, valueRange = 12f..32f)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(pantoscopicTilt, { pantoscopicTilt = it }, label = { Text("Pantoscopic Tilt") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(vertexMm, { vertexMm = it }, label = { Text("Back Vertex Dist") }, modifier = Modifier.weight(1f), singleLine = true)
                    }

                    // Low-latency gemini-3.1-flash-lite quick fitting checkpoint
                    OutlinedButton(
                        onClick = {
                            viewModel.fetchQuickFittingBrief(
                                productName = "NexVue Digital RX",
                                index = "1.60",
                                odRx = "Monocular PD $rightPd mm",
                                osRx = "Monocular PD $leftPd mm",
                                pdSummary = "Fit Height $fitHeight mm, Frame $frameSummary, Tilt $pantoscopicTilt, BVD $vertexMm"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Instant Fitting Check (Gemini 3.1 Flash-Lite)")
                    }

                    when (quickBriefState) {
                        is AiTaskState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        is AiTaskState.Success -> {
                            Surface(color = ClinicalEmeraldContainer, shape = RoundedCornerShape(10.dp)) {
                                Text(quickBriefState.data, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                            }
                        }
                        is AiTaskState.Error -> Text(quickBriefState.message, color = MaterialTheme.colorScheme.error)
                        else -> Unit
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clinicianVerified, onCheckedChange = { clinicianVerified = it })
                        Text("Fitting parameters verified by dispensing professional.", style = MaterialTheme.typography.bodyMedium)
                    }

                    Button(
                        onClick = { onCreateOrder("NVX-UVHD-156", rightPd, leftPd, fitHeight, frameSummary) },
                        enabled = clinicianVerified,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("fitting_to_order_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Proceed to Digital Lens Order")
                    }
                }
            }
        }
    }
}

@Composable
private fun MyopiaManagementTab(
    viewModel: NexvueMainViewModel,
    patients: List<PatientRecord>,
    logs: List<MyopiaProgressionRecord>
) {
    val scope = rememberCoroutineScope()
    var selectedPatient by remember(patients) { mutableStateOf(patients.firstOrNull()) }
    var odSe by remember { mutableStateOf("-2.50") }
    var osSe by remember { mutableStateOf("-2.25") }
    var odAxial by remember { mutableStateOf("24.1") }
    var followUpMonths by remember { mutableStateOf("6") }
    var note by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    val patientLogs = remember(logs, selectedPatient) {
        if (selectedPatient == null) logs
        else logs.filter { it.patientId == selectedPatient?.id || it.patientCode == selectedPatient?.patientCode }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Myopia Management Tracking", style = MaterialTheme.typography.headlineMedium)
            Surface(color = ClinicalAmberContainer, shape = RoundedCornerShape(10.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = ClinicalAmber)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Clinical Notice: This module tracks spherical equivalent history and follow-up reminders. It does not independently diagnose or treat myopia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ClinicalAmber
                    )
                }
            }
        }

        // Progression Trend Chart Canvas
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Spherical Equivalent Progression (D)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (patientLogs.size < 2) {
                        Text(
                            "Log at least 2 follow-up visits to render progression trajectory.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val chronological = patientLogs.reversed()
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("● OD (Right)", style = MaterialTheme.typography.labelSmall, color = NexvueCyanAccent)
                            Text("● OS (Left)", style = MaterialTheme.typography.labelSmall, color = ClinicalEmerald)
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        ) {
                            listOf(0.2f, 0.4f, 0.6f, 0.8f).forEach { yf ->
                                drawLine(
                                    color = Color.Gray.copy(alpha = 0.2f),
                                    start = Offset(0f, size.height * yf),
                                    end = Offset(size.width, size.height * yf),
                                    strokeWidth = 1f
                                )
                            }
                            val stepX = size.width / (chronological.size - 1).coerceAtLeast(1)
                            val odPoints = chronological.mapIndexed { i, rec ->
                                val yNorm = ((-rec.odSphericalEq) / 10.0).toFloat().coerceIn(0.05f, 0.95f)
                                Offset(i * stepX, yNorm * size.height)
                            }
                            val osPoints = chronological.mapIndexed { i, rec ->
                                val yNorm = ((-rec.osSphericalEq) / 10.0).toFloat().coerceIn(0.05f, 0.95f)
                                Offset(i * stepX, yNorm * size.height)
                            }
                            for (i in 0 until odPoints.size - 1) {
                                drawLine(NexvueCyanAccent, odPoints[i], odPoints[i + 1], strokeWidth = 4f)
                                drawLine(ClinicalEmerald, osPoints[i], osPoints[i + 1], strokeWidth = 3f)
                            }
                            odPoints.forEach { pt -> drawCircle(NexvueCyanAccent, 7f, pt) }
                            osPoints.forEach { pt -> drawCircle(ClinicalEmerald, 6f, pt) }
                        }
                    }
                }
            }
        }

        // Log Follow-up Entry
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Record Progression Follow-Up", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (patients.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            patients.take(3).forEach { p ->
                                FilterChip(
                                    selected = selectedPatient?.id == p.id,
                                    onClick = { selectedPatient = p },
                                    label = { Text(p.patientCode) }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(odSe, { odSe = it }, label = { Text("OD SE (D)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(osSe, { osSe = it }, label = { Text("OS SE (D)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(odAxial, { odAxial = it }, label = { Text("OD Axial mm") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(followUpMonths, { followUpMonths = it }, label = { Text("Next Follow-up Reminder (Months)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text("Clinical Follow-up Note") }, modifier = Modifier.fillMaxWidth())

                    if (feedback != null) {
                        Text(feedback!!, color = ClinicalEmerald, style = MaterialTheme.typography.bodyMedium)
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val res = viewModel.addMyopiaLog(
                                    MyopiaProgressionRecord(
                                        patientId = selectedPatient?.id ?: "general",
                                        patientCode = selectedPatient?.patientCode ?: "NVX-PED-01",
                                        odSphericalEq = odSe.toDoubleOrNull() ?: -2.0,
                                        osSphericalEq = osSe.toDoubleOrNull() ?: -2.0,
                                        odAxialLengthMm = odAxial.toDoubleOrNull(),
                                        followUpMonths = (followUpMonths.toLongOrNull() ?: 6L).coerceIn(1L, 24L),
                                        clinicalNote = note
                                    )
                                )
                                feedback = res.fold(
                                    onSuccess = { "Progression entry recorded." },
                                    onFailure = { "Error: ${it.localizedMessage}" }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Myopia Progression Record")
                    }
                }
            }
        }

        // MYOCARE / Myopia Control Advisory Card
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Myopia Control Product Reference (MYOCARE / NexVue Jr.)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "NexVue offers impact-resistant UV HD Prime Jr. (1.50 / 1.56 / 1.60) for active pediatric wearers. Where specialized peripheral-defocus myopia control designs (such as MyoCare C.A.R.E. technology) are prescribed, confirm regional availability and fitting centration with your authorized Nexvue distributor.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
