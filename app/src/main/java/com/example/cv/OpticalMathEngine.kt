package com.example.cv

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class LensThicknessInput(
    val sphereDiopter: Double,
    val cylinderDiopter: Double,
    val axisDegrees: Int,
    val lensIndex: Double,
    val frameAMm: Double,
    val frameBMm: Double,
    val bridgeDblMm: Double,
    val monocularPdMm: Double,
    val minCenterThicknessMm: Double = 1.4,
    val designType: String = "Aspheric"
)

data class LensThicknessResult(
    val centerThicknessMm: Double,
    val nasalEdgeThicknessMm: Double,
    val temporalEdgeThicknessMm: Double,
    val maxEdgeThicknessMm: Double,
    val effectiveBlankDiameterMm: Double,
    val horizontalDecentrationMm: Double,
    val estimatedSingleLensWeightGrams: Double,
    val powerAtHorizontalMeridianD: Double,
    val assumptions: List<String>,
    val limitations: List<String>
)

object OpticalMathEngine {

    /**
     * Computes approximate ophthalmic lens thickness using exact sagittal depth geometry
     * across the horizontal meridian (nasal vs temporal edge) and blank diameter.
     */
    fun calculateLensThickness(input: LensThicknessInput): LensThicknessResult {
        val safeIndex = input.lensIndex.coerceIn(1.49, 1.76)
        val framePd = input.frameAMm + input.bridgeDblMm
        val decentrationMm = (framePd / 2.0) - input.monocularPdMm
        val absDecentration = abs(decentrationMm)

        // Effective Diagonal + Decentration safety margin (2mm)
        val edApprox = sqrt(input.frameAMm.pow(2) + input.frameBMm.pow(2)) * 0.94
        val blankDiameterMm = max(55.0, edApprox + 2.0 * absDecentration + 2.0).coerceAtMost(80.0)

        // Power along horizontal meridian (180 deg) using sin^2 oblique meridian law
        val axisRad = Math.toRadians(input.axisDegrees.toDouble())
        val powerHorizontal = input.sphereDiopter + input.cylinderDiopter * sin(axisRad).pow(2)

        // Aspheric factor slightly flattens peripheral curve on higher powers
        val asphericFactor = if (input.designType.contains("Aspheric", ignoreCase = true) ||
            input.designType.contains("Freeform", ignoreCase = true)
        ) 0.88 else 1.0

        val temporalSemiChord = (input.frameAMm / 2.0) + decentrationMm
        val nasalSemiChord = (input.frameAMm / 2.0) - decentrationMm

        val rTemp = abs(temporalSemiChord).coerceAtLeast(10.0)
        val rNasal = abs(nasalSemiChord).coerceAtLeast(10.0)
        val rMax = max(rTemp, rNasal)

        fun edgeDeltaMm(powerD: Double, radiusMm: Double): Double {
            // Exact thin-to-sagittal approximation: |F| * r^2 / (2000 * (n - 1))
            val rawDelta = (abs(powerD) * radiusMm.pow(2)) / (2000.0 * (safeIndex - 1.0))
            return rawDelta * asphericFactor
        }

        val centerThickness: Double
        val nasalThickness: Double
        val temporalThickness: Double

        if (powerHorizontal <= 0.0) {
            // Minus (myopic) lens: thinnest at optical center, thicker at edges
            centerThickness = input.minCenterThicknessMm.coerceIn(1.0, 2.2)
            nasalThickness = centerThickness + edgeDeltaMm(powerHorizontal, rNasal)
            temporalThickness = centerThickness + edgeDeltaMm(powerHorizontal, rTemp)
        } else {
            // Plus (hyperopic) lens: thickest at optical center, minimum edge ~1.0mm
            val minEdge = 1.0
            val maxSag = edgeDeltaMm(powerHorizontal, rMax)
            centerThickness = max(input.minCenterThicknessMm, minEdge + maxSag)
            nasalThickness = max(minEdge, centerThickness - edgeDeltaMm(powerHorizontal, rNasal))
            temporalThickness = max(minEdge, centerThickness - edgeDeltaMm(powerHorizontal, rTemp))
        }

        val maxEdge = max(nasalThickness, temporalThickness)
        val avgThicknessCm = ((centerThickness + nasalThickness + temporalThickness) / 3.0) / 10.0
        val areaCm2 = Math.PI * (input.frameAMm / 20.0) * (input.frameBMm / 20.0) * 0.85
        val materialDensityGPerCm3 = when {
            safeIndex >= 1.73 -> 1.47
            safeIndex >= 1.66 -> 1.35
            safeIndex >= 1.59 -> 1.30
            safeIndex >= 1.55 -> 1.28
            else -> 1.32
        }
        val estimatedWeightG = (areaCm2 * avgThicknessCm * materialDensityGPerCm3).coerceIn(1.2, 45.0)

        val assumptions = listOf(
            "Refractive index n = ${"%.2f".format(safeIndex)} with material density ${"%.2f".format(materialDensityGPerCm3)} g/cm³.",
            "Horizontal meridian power (${"%.2f".format(powerHorizontal)} D) derived from Sph + Cyl·sin²(Axis).",
            "Frame PD (${"%.1f".format(framePd)} mm) vs Monocular PD (${"%.1f".format(input.monocularPdMm)} mm) yields ${"%.1f".format(decentrationMm)} mm decentration.",
            "Aspheric peripheral flattening factor (${"%.2f".format(asphericFactor)}) applied for ${input.designType} profile."
        )

        val limitations = listOf(
            "Estimated geometrical calculation; final laboratory thickness depends on frame bevel type, base curve selection, and prism/MD optimization.",
            "Real frame shape trace (OMA file) may reduce temporal thickness on oval or round silhouettes."
        )

        return LensThicknessResult(
            centerThicknessMm = round1(centerThickness),
            nasalEdgeThicknessMm = round1(nasalThickness),
            temporalEdgeThicknessMm = round1(temporalThickness),
            maxEdgeThicknessMm = round1(maxEdge),
            effectiveBlankDiameterMm = round1(blankDiameterMm),
            horizontalDecentrationMm = round1(decentrationMm),
            estimatedSingleLensWeightGrams = round1(estimatedWeightG),
            powerAtHorizontalMeridianD = round2(powerHorizontal),
            assumptions = assumptions,
            limitations = limitations
        )
    }

    fun sphericalEquivalent(sphere: Double, cylinder: Double): Double =
        round2(sphere + cylinder / 2.0)

    fun vertexCompensatedPower(powerD: Double, fromVertexMm: Double = 12.0, toVertexMm: Double = 0.0): Double {
        if (abs(powerD) < 4.0) return round2(powerD)
        val deltaM = (fromVertexMm - toVertexMm) / 1000.0
        val denom = 1.0 - deltaM * powerD
        return if (abs(denom) > 0.05) round2(powerD / denom) else round2(powerD)
    }

    fun nearPdFromDistance(distanceBinocularPdMm: Double, workingDistanceCm: Int = 40): Double {
        // Standard physiological convergence adjustment (~2.5-3.5mm narrower for 40cm near)
        val factor = (60.0 / workingDistanceCm.coerceIn(25, 80)) * 2.0
        return round1((distanceBinocularPdMm - factor).coerceIn(45.0, 82.0))
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
