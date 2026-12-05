package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.NexvueProduct
import com.example.model.VerifiedNexvueCatalog
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NexvueAiService"

data class LensRecommendationOutput(
    val primaryProductName: String,
    val primarySku: String,
    val recommendedIndex: String,
    val recommendedCoating: String,
    val alternativeProductName: String,
    val clinicalRationale: String,
    val fittingAdvisory: String,
    val verificationDisclaimer: String
)

data class LensDefectAnnotation(
    val category: String,
    val severity: String,
    val xNorm: Float,
    val yNorm: Float,
    val radiusNorm: Float,
    val description: String,
    val confidencePercent: Int
)

data class LensInspectionResult(
    val overallCondition: String,
    val imageQualityAdequate: Boolean,
    val defects: List<LensDefectAnnotation>,
    val summary: String,
    val opticalLabLimitationNotice: String
)

data class EyeVisionVerificationResult(
    val imageQualityPass: Boolean,
    val pupilClarityNote: String,
    val limbusNote: String,
    val cornealReflexSymmetry: String,
    val estimatedReliabilityPercent: Int,
    val clinicianGuidance: String
)

class NexvueAiService {

    private val verifiedPortfolioSummary: String by lazy {
        VerifiedNexvueCatalog.officialProducts.joinToString("\n") { p ->
            "- ${p.name} (SKU: ${p.sku}, Series: ${p.series}): Indices=${p.indices.joinToString("/")}, Material=${p.material}, Abbe=${p.abbeValue}, Design=${p.designType}, Coatings=${p.coatings}, Source=${p.verificationSource}"
        }
    }

    // Search-grounded general optical intelligence model (gemini-4-hydrogen + Google Search tool)
    private val groundedAssistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(
                    """
                    You are NEXVUE OPTICAL INTELLIGENCE Assistant for verified ophthalmologists, optometrists, and optical labs.
                    Primary verified Nexvue portfolio knowledge:
                    $verifiedPortfolioSummary

                    Rules:
                    1. Distinguish educational optical physics and product facts from clinical medical advice. Never diagnose or prescribe autonomously.
                    2. Never invent Nexvue product specifications or indices outside verified portfolio data or grounded web search results (prioritize nexvuelenses.uk).
                    3. Clearly note when physical optical lab equipment (UV spectrometer, focimeter, refractometer) is required rather than visual estimation.
                    """.trimIndent()
                )
            }
        )
    }

    // Ultra-fast low-latency model (gemini-3.1-flash-lite) for quick fitting checks
    private val fastSummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-lite",
            systemInstruction = content {
                text("Provide concise, clinically precise 2-3 sentence optical dispensing briefs for licensed optometrists.")
            }
        )
    }

    // Deep clinical reasoning model (gemini-4-carbon with ThinkingLevel.HIGH, no maxOutputTokens)
    private val deepRecommendationModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "primaryProductName" to Schema.string("Recommended Nexvue product name"),
                "primarySku" to Schema.string("SKU of primary product"),
                "recommendedIndex" to Schema.string("Recommended refractive index string e.g. 1.60 or 1.67"),
                "recommendedCoating" to Schema.string("Recommended Nexvue/Optilax coating"),
                "alternativeProductName" to Schema.string("Secondary Nexvue option"),
                "clinicalRationale" to Schema.string("Detailed optical reasoning covering power, Abbe value, edge thickness, and usage"),
                "fittingAdvisory" to Schema.string("PD, fitting height, and frame verification notes"),
                "verificationDisclaimer" to Schema.string("Reminder that clinician verification is mandatory")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    private val deepInspectionModel by lazy {
        val defectSchema = Schema.obj(
            properties = mapOf(
                "category" to Schema.string("Scratch, Coating Irregularity, Contamination, Surface Pit, or Image Artifact"),
                "severity" to Schema.string("Low, Moderate, or High"),
                "xNorm" to Schema.double("Normalized X coordinate between 0.1 and 0.9"),
                "yNorm" to Schema.double("Normalized Y coordinate between 0.1 and 0.9"),
                "radiusNorm" to Schema.double("Normalized highlight radius between 0.04 and 0.18"),
                "description" to Schema.string("Specific visual observation"),
                "confidencePercent" to Schema.integer("Confidence 0 to 100")
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "overallCondition" to Schema.string("Clean Surface, Minor Surface Marks, Needs Cleaning/Re-inspection, or Reject/Resurface"),
                "imageQualityAdequate" to Schema.boolean("True if focus and lighting allow inspection"),
                "defects" to Schema.array(items = defectSchema, description = "Detected visual surface anomalies"),
                "summary" to Schema.string("Concise inspection report"),
                "opticalLabLimitationNotice" to Schema.string("Statement clarifying ordinary photos cannot measure UV400, refractive index, or lab coating transmission")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    private val deepEyeVisionModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "imageQualityPass" to Schema.boolean("True if eye boundaries are sufficiently sharp and lit"),
                "pupilClarityNote" to Schema.string("Assessment of pupil margin contrast"),
                "limbusNote" to Schema.string("Assessment of visible iris / limbus boundary clarity"),
                "cornealReflexSymmetry" to Schema.string("Observation of Purkinje/corneal light reflex alignment"),
                "estimatedReliabilityPercent" to Schema.integer("Reliability 0 to 100"),
                "clinicianGuidance" to Schema.string("Actionable next step for clinician")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    fun streamAssistantResponse(prompt: String, useDeepThinking: Boolean): Flow<String> {
        val model = if (useDeepThinking) {
            Firebase.ai.generativeModel(
                modelName = "gemini-4-carbon",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.HIGH
                    }
                },
                systemInstruction = content {
                    text(
                        """
                        You are NEXVUE OPTICAL INTELLIGENCE Deep Reasoning Consultant for eye-care professionals.
                        Verified portfolio:
                        $verifiedPortfolioSummary
                        Distinguish educational optical guidance from clinical diagnosis and never invent unverified Nexvue specifications.
                        """.trimIndent()
                    )
                }
            )
        } else {
            groundedAssistantModel
        }

        val accumulated = StringBuilder()
        return model.generateContentStream(prompt)
            .map { chunk ->
                val part = chunk.text.orEmpty()
                accumulated.append(part)
                accumulated.toString()
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.e(TAG, "Assistant stream failed", error)
                throw error
            }
    }

    suspend fun generateQuickFittingBrief(
        productName: String,
        index: String,
        odRx: String,
        osRx: String,
        pdSummary: String
    ): Result<String> {
        return try {
            val response = withTimeout(30_000L) {
                fastSummaryModel.generateContent(
                    "Summarize dispensing checkpoints for $productName (index $index), OD $odRx, OS $osRx, PD $pdSummary."
                )
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) Result.failure(IllegalStateException("Empty quick brief"))
            else Result.success(text)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Quick optical brief timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quick brief failed", e)
            Result.failure(e)
        }
    }

    suspend fun recommendNexvueLenses(
        odSphere: Double,
        odCylinder: Double,
        odAxis: Int,
        odAdd: Double,
        osSphere: Double,
        osCylinder: Double,
        osAxis: Int,
        osAdd: Double,
        frameDimensions: String,
        intendedUsage: String,
        preferredIndex: String,
        catalog: List<NexvueProduct>
    ): Result<LensRecommendationOutput> {
        val catalogText = catalog.joinToString("\n") { p ->
            "${p.sku} | ${p.name} | indices=${p.indices.joinToString(",")} | abbe=${p.abbeValue} | coatings=${p.coatings} | apps=${p.recommendedApplications}"
        }
        val prompt = """
            Analyze this ophthalmic prescription and recommend the best verified Nexvue lens product:
            OD: Sph $odSphere, Cyl $odCylinder, Axis $odAxis, Add $odAdd
            OS: Sph $osSphere, Cyl $osCylinder, Axis $osAxis, Add $osAdd
            Frame Dimensions (A-DBL-Temple): $frameDimensions
            Preferred Index: $preferredIndex
            Patient Usage Profile: $intendedUsage

            Verified Nexvue Catalog:
            $catalogText

            Select only from the verified catalog above. Account for high-index thickness benefits, Abbe value chromatic dispersion, glare/blue-light needs, and fitting tolerances.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                deepRecommendationModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Empty model response.")
            val json = JSONObject(raw)
            Result.success(
                LensRecommendationOutput(
                    primaryProductName = json.optString("primaryProductName", "NexVue UV HD Prime"),
                    primarySku = json.optString("primarySku", "NVX-UVHD-156"),
                    recommendedIndex = json.optString("recommendedIndex", preferredIndex),
                    recommendedCoating = json.optString("recommendedCoating", "HMC Super Hydrophobic"),
                    alternativeProductName = json.optString("alternativeProductName", "NexVue Tri-Shield 3-in-1"),
                    clinicalRationale = json.optString("clinicalRationale", ""),
                    fittingAdvisory = json.optString("fittingAdvisory", ""),
                    verificationDisclaimer = json.optString(
                        "verificationDisclaimer",
                        "Advisory only — requires licensed clinician verification prior to lab ordering."
                    )
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Recommendation timed out", e)
            Result.failure(Exception("Deep optical analysis timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Recommendation failed", e)
            Result.failure(e)
        }
    }

    suspend fun inspectLensImage(bitmap: Bitmap, inspectionContext: String): Result<LensInspectionResult> {
        val scaled = scaleBitmapForAi(bitmap, 1024)
        return try {
            val response = withTimeout(60_000L) {
                deepInspectionModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            """
                            Perform an optical lens surface visual inspection on this photograph.
                            Context: $inspectionContext
                            Identify only visible scratches, surface imperfections, coating irregularities, dust/smudge contamination, or photo specular artifacts.
                            IMPORTANT: Explicitly state in opticalLabLimitationNotice that ordinary photographs cannot verify UV400 protection, refractive index, blue-light transmission curve, or laboratory coating performance.
                            """.trimIndent()
                        )
                    }
                )
            }
            val raw = response.text ?: throw IllegalStateException("Empty inspection response.")
            val json = JSONObject(raw)
            val defectsArr = json.optJSONArray("defects")
            val defects = buildList {
                if (defectsArr != null) {
                    for (i in 0 until defectsArr.length()) {
                        val d = defectsArr.getJSONObject(i)
                        add(
                            LensDefectAnnotation(
                                category = d.optString("category", "Surface Observation"),
                                severity = d.optString("severity", "Low"),
                                xNorm = d.optDouble("xNorm", 0.5).toFloat().coerceIn(0.08f, 0.92f),
                                yNorm = d.optDouble("yNorm", 0.5).toFloat().coerceIn(0.08f, 0.92f),
                                radiusNorm = d.optDouble("radiusNorm", 0.08).toFloat().coerceIn(0.04f, 0.2f),
                                description = d.optString("description", ""),
                                confidencePercent = d.optInt("confidencePercent", 65).coerceIn(0, 100)
                            )
                        )
                    }
                }
            }
            Result.success(
                LensInspectionResult(
                    overallCondition = json.optString("overallCondition", "Inspection Complete"),
                    imageQualityAdequate = json.optBoolean("imageQualityAdequate", true),
                    defects = defects,
                    summary = json.optString("summary", ""),
                    opticalLabLimitationNotice = json.optString(
                        "opticalLabLimitationNotice",
                        "Optical photograph inspection cannot verify UV400 filtering, refractive index, or laboratory coating performance; dedicated optical bench instruments are required."
                    )
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Lens inspection timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Lens inspection failed", e)
            Result.failure(e)
        }
    }

    suspend fun verifyEyeCaptureWithAi(
        bitmap: Bitmap,
        cvSummary: String
    ): Result<EyeVisionVerificationResult> {
        val scaled = scaleBitmapForAi(bitmap, 960)
        return try {
            val response = withTimeout(60_000L) {
                deepEyeVisionModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            """
                            Evaluate this ocular capture for optical measurement suitability alongside the on-device CV metrics:
                            $cvSummary
                            Check pupil boundary contrast, visible iris limbus visibility (explicitly distinct from true anatomical corneal diameter), corneal reflex alignment, and capture artifacts.
                            Never fabricate clinical measurements; assess quality and reliability only.
                            """.trimIndent()
                        )
                    }
                )
            }
            val raw = response.text ?: throw IllegalStateException("Empty eye verification response.")
            val json = JSONObject(raw)
            Result.success(
                EyeVisionVerificationResult(
                    imageQualityPass = json.optBoolean("imageQualityPass", false),
                    pupilClarityNote = json.optString("pupilClarityNote", ""),
                    limbusNote = json.optString("limbusNote", ""),
                    cornealReflexSymmetry = json.optString("cornealReflexSymmetry", ""),
                    estimatedReliabilityPercent = json.optInt("estimatedReliabilityPercent", 60).coerceIn(0, 100),
                    clinicianGuidance = json.optString("clinicianGuidance", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Eye capture AI verification timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Eye verification failed", e)
            Result.failure(e)
        }
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
