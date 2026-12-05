package com.example.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ClinicalWhite
import com.example.ui.theme.NexvueDeepNavy
import com.example.ui.theme.NexvueLuminousCyan
import com.example.ui.theme.NexvueRoyalBlue
import kotlinx.coroutines.delay

@Composable
fun NexvueSplashScreen(
    onInitializeServices: suspend () -> Unit,
    onSplashFinished: () -> Unit
) {
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.94f) }
    val containerAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing))
        onInitializeServices()
        delay(1700L)
        containerAlpha.animateTo(0f, animationSpec = tween(durationMillis = 420))
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF020F24),
                        NexvueDeepNavy,
                        NexvueRoyalBlue,
                        Color(0xFF03142E)
                    )
                )
            )
            .alpha(containerAlpha.value),
        contentAlignment = Alignment.Center
    ) {
        // Subtle optical precision reticle watermark behind the official logo
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.48f)
            val baseRadius = size.minDimension * 0.34f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NexvueLuminousCyan.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.8f
                ),
                radius = baseRadius * 1.8f,
                center = center
            )
            drawCircle(
                color = NexvueLuminousCyan.copy(alpha = 0.08f),
                radius = baseRadius * 1.15f,
                center = center,
                style = Stroke(width = 1.5f)
            )
            drawCircle(
                color = NexvueLuminousCyan.copy(alpha = 0.05f),
                radius = baseRadius * 1.55f,
                center = center,
                style = Stroke(width = 1f)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 28.dp)
                .alpha(logoAlpha.value)
                .scale(logoScale.value)
        ) {
            Surface(
                shape = RoundedCornerShape(36.dp),
                color = Color(0xFF010B1C),
                border = BorderStroke(1.dp, NexvueLuminousCyan.copy(alpha = 0.28f)),
                tonalElevation = 8.dp,
                shadowElevation = 18.dp,
                modifier = Modifier.size(220.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nexvue_logo),
                    contentDescription = "NEXVUE Ophthalmic Lenses Official Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(36.dp))
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "OPTICAL INTELLIGENCE",
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 3.sp),
                color = NexvueLuminousCyan
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(NexvueLuminousCyan)
                )
                Text(
                    text = "CLINICAL PRECISION SUITE",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                    color = ClinicalWhite.copy(alpha = 0.72f)
                )
            }
        }
    }
}
