package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lens
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceCalibrationState
import com.example.model.EyeMeasurementRecord
import com.example.model.LensOrder
import com.example.model.PatientRecord
import com.example.model.ProfessionalProfile
import com.example.model.ProfessionalRole
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.ClinicalAmberContainer
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.ClinicalEmeraldContainer
import com.example.ui.theme.ClinicalWhite
import com.example.ui.theme.NexvueCyanAccent
import com.example.ui.theme.NexvueDeepNavy
import com.example.ui.theme.NexvueLuminousCyan
import com.example.ui.theme.NexvueRoyalBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppRoute(val route: String, val title: String) {
    DASHBOARD("dashboard", "Dashboard"),
    EYE_STUDIO("eye_studio", "Eye Studio"),
    INTELLIGENCE("intelligence", "Optical AI"),
    INSPECTION("inspection", "Lens Inspect"),
    CATALOG("catalog", "Catalogue"),
    PATIENTS("patients", "Patients"),
    ORDERS("orders", "Orders"),
    ASSISTANT("assistant", "Assistant"),
    ADMIN_PORTAL("admin_portal", "Admin & Dist")
}

private data class DashboardModuleTile(
    val route: AppRoute,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String
)

private data class DashboardBannerItem(
    @DrawableRes val drawableRes: Int,
    val contentDescription: String,
    val route: AppRoute,
    val testTag: String
)

@Composable
fun DashboardScreen(
    profile: ProfessionalProfile,
    calibration: DeviceCalibrationState,
    patients: List<PatientRecord>,
    measurements: List<EyeMeasurementRecord>,
    orders: List<LensOrder>,
    onNavigate: (AppRoute) -> Unit,
    onOpenThicknessTab: () -> Unit,
    onOpenFittingTab: () -> Unit,
    onSignOut: () -> Unit
) {
    val modules = buildList {
        add(DashboardModuleTile(AppRoute.EYE_STUDIO, "AI Eye Measurement", "IPD, Pupil & Iris CV", Icons.Default.CenterFocusStrong, NexvueCyanAccent, "tile_eye_studio"))
        add(DashboardModuleTile(AppRoute.INTELLIGENCE, "Lens Recommendation", "Gemini 4 Carbon Rx", Icons.Default.AutoAwesome, NexvueRoyalBlue, "tile_recommendation"))
        add(DashboardModuleTile(AppRoute.INSPECTION, "AI Lens Inspection", "Surface & Coating", Icons.Default.Search, Color(0xFF0284C7), "tile_inspection"))
        add(DashboardModuleTile(AppRoute.PATIENTS, "Patient Records", "${patients.size} Clinical Files", Icons.Default.Group, ClinicalEmerald, "tile_patients"))
        add(DashboardModuleTile(AppRoute.CATALOG, "Nexvue Catalogue", "Verified Portfolio", Icons.Default.Inventory2, NexvueDeepNavy, "tile_catalog"))
        add(DashboardModuleTile(AppRoute.ORDERS, "Digital Orders", "${orders.size} Lab Pipeline", Icons.Default.LocalShipping, Color(0xFF0F766E), "tile_orders"))
        add(DashboardModuleTile(AppRoute.ASSISTANT, "Optical AI Assistant", "Search-Grounded Q&A", Icons.Default.Psychology, Color(0xFF1D4ED8), "tile_assistant"))
        if (profile.parsedRole == ProfessionalRole.ADMIN || profile.parsedRole == ProfessionalRole.DISTRIBUTOR) {
            add(DashboardModuleTile(AppRoute.ADMIN_PORTAL, "Admin & Distributor", "Approvals & Audit", Icons.Default.AdminPanelSettings, Color(0xFFB45309), "tile_admin"))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Clinician Top Identity Bar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NexvueDeepNavy),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.nexvue_logo),
                                contentDescription = "Nexvue Emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = profile.fullName.ifBlank { "Verified Clinician" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Verified Account",
                                    tint = NexvueCyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "${profile.parsedRole.displayName} • ${profile.workplaceName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("dashboard_sign_out")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign Out",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Guest Preview Banner
        if (profile.userId == "guest_preview") {
            item {
                Surface(
                    color = ClinicalAmberContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ClinicalAmber.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Guest Preview Mode • Local Session",
                            style = MaterialTheme.typography.labelLarge,
                            color = ClinicalAmber,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = NexvueDeepNavy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable(onClick = onSignOut)
                        ) {
                            Text(
                                text = "Google Sign-In",
                                style = MaterialTheme.typography.labelMedium,
                                color = ClinicalWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Clinical Summary Telemetry Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardKpiCard(
                    label = "Patients",
                    value = patients.size.toString(),
                    accent = ClinicalEmerald,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppRoute.PATIENTS) }
                )
                DashboardKpiCard(
                    label = "Eye Scans",
                    value = measurements.size.toString(),
                    accent = NexvueCyanAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppRoute.EYE_STUDIO) }
                )
                DashboardKpiCard(
                    label = "Lab Orders",
                    value = orders.size.toString(),
                    accent = NexvueRoyalBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppRoute.ORDERS) }
                )
            }
        }

        // Moving Nexvue Official Banners Carousel
        item {
            val banners = listOf(
                DashboardBannerItem(
                    drawableRes = R.drawable.banner_nexvue_rx,
                    contentDescription = "NEXVUE Precision Lenses RX 2026 Catalogue Banner",
                    route = AppRoute.CATALOG,
                    testTag = "banner_nexvue_rx"
                ),
                DashboardBannerItem(
                    drawableRes = R.drawable.banner_nexvue_tomorrow,
                    contentDescription = "NEXVUE Next Generation Vision Clearer Vision Brighter Tomorrow Banner",
                    route = AppRoute.EYE_STUDIO,
                    testTag = "banner_nexvue_tomorrow"
                ),
                DashboardBannerItem(
                    drawableRes = R.drawable.banner_nexvue_days,
                    contentDescription = "NEXVUE Clearer Vision Brighter Days Everyday Lenses Banner",
                    route = AppRoute.INTELLIGENCE,
                    testTag = "banner_nexvue_days"
                )
            )
            val pagerState = rememberPagerState(
                initialPage = banners.size * 1000,
                pageCount = { Int.MAX_VALUE }
            )
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(banners.size) {
                while (true) {
                    delay(3000L)
                    if (!pagerState.isScrollInProgress) {
                        pagerState.animateScrollToPage(
                            page = pagerState.currentPage + 1,
                            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val banner = banners[page % banners.size]
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(banner.route) }
                            .testTag(banner.testTag),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        colors = CardDefaults.cardColors(containerColor = ClinicalWhite)
                    ) {
                        Image(
                            painter = painterResource(id = banner.drawableRes),
                            contentDescription = banner.contentDescription,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.94f)
                        )
                    }
                }

                // Animated Carousel Indicator Dots
                val activeDot = pagerState.currentPage % banners.size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(banners.size) { idx ->
                        val isSelected = activeDot == idx
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 24.dp else 7.dp,
                            animationSpec = tween(durationMillis = 280),
                            label = "bannerDotWidth"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (isSelected) NexvueCyanAccent else MaterialTheme.colorScheme.outline,
                            animationSpec = tween(durationMillis = 280),
                            label = "bannerDotColor"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(7.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    coroutineScope.launch {
                                        val current = pagerState.currentPage
                                        val delta = idx - (current % banners.size)
                                        pagerState.animateScrollToPage(current + delta)
                                    }
                                }
                        )
                    }
                }

                // Direct Quick Launch CTA for AI Eye Measurement Studio
                Button(
                    onClick = { onNavigate(AppRoute.EYE_STUDIO) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexvueDeepNavy,
                        contentColor = ClinicalWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("start_eye_measurement_cta")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(19.dp), tint = NexvueLuminousCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Start AI Eye Measurement Studio", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Quick Optical Calculators Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenThicknessTab() }
                        .testTag("quick_thickness_calc"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = NexvueCyanAccent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Calculate, contentDescription = null, tint = NexvueCyanAccent, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Thickness", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Sagittal mm", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenFittingTab() }
                        .testTag("quick_digital_fitting"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = NexvueRoyalBlue.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Straighten, contentDescription = null, tint = NexvueRoyalBlue, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Digital Fit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("PD & Height", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Clinical Modules Grid (2 columns)
        item {
            Text(
                text = "Clinical & Optical Modules",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        val rows = modules.chunked(2)
        items(rows) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { tile ->
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigate(tile.route) }
                            .testTag(tile.testTag),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tile.accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(tile.icon, contentDescription = null, tint = tile.accent, modifier = Modifier.size(22.dp))
                            }
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Recent Measurement History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Recent Measurement History", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = "Patients →",
                    style = MaterialTheme.typography.labelLarge,
                    color = NexvueCyanAccent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onNavigate(AppRoute.PATIENTS) }
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                )
            }
        }

        if (measurements.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lens, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "No optical measurements saved yet. Launch AI Eye Measurement Studio to capture and verify your first scan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(measurements.take(4)) { m ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(AppRoute.PATIENTS) },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${m.patientCode} • ${m.measurementMode}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    color = if (m.verifiedByClinician) ClinicalEmeraldContainer else ClinicalAmberContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (m.verifiedByClinician) "Verified" else "Estimate",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (m.verifiedByClinician) ClinicalEmerald else ClinicalAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "IPD ${m.binocularIpdMm} mm (OD ${m.rightMonoIpdMm} / OS ${m.leftMonoIpdMm}) • Conf ${m.confidenceScore.toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "View record",
                            tint = NexvueCyanAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
