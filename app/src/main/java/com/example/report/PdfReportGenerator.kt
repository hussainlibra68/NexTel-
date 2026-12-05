package com.example.report

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.EyeMeasurementRecord
import com.example.model.NexvueProduct
import com.example.model.PatientRecord
import com.example.model.ProfessionalProfile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    fun exportClinicalReportAndShare(
        context: Context,
        clinician: ProfessionalProfile?,
        patient: PatientRecord,
        measurements: List<EyeMeasurementRecord>
    ): Result<Unit> {
        return try {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val headerPaint = Paint().apply {
                color = Color.rgb(6, 40, 84)
                style = Paint.Style.FILL
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = Paint().apply {
                color = Color.rgb(34, 211, 238)
                textSize = 11f
            }
            val sectionPaint = Paint().apply {
                color = Color.rgb(6, 40, 84)
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11f
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(71, 85, 105)
                textSize = 9.5f
            }

            // Header bar
            canvas.drawRect(0f, 0f, 595f, 92f, headerPaint)
            canvas.drawText("NEXVUE OPTICAL INTELLIGENCE", 36f, 40f, titlePaint)
            canvas.drawText("Clinical Measurement & Prescription Summary Report", 36f, 62f, subtitlePaint)

            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            var y = 122f

            canvas.drawText("Practice & Clinician Verification", 36f, y, sectionPaint)
            y += 18f
            canvas.drawText(
                "Clinician: ${clinician?.fullName ?: "Verified Professional"} (${clinician?.parsedRole?.displayName ?: "Clinician"})",
                36f, y, bodyPaint
            )
            y += 16f
            canvas.drawText(
                "Workplace: ${clinician?.workplaceName ?: "Authorized Clinic"} • License: ${clinician?.licenseNumber?.ifBlank { "On File" } ?: "On File"}",
                36f, y, bodyPaint
            )
            y += 16f
            canvas.drawText("Generated: $dateStr", 36f, y, mutedPaint)

            y += 28f
            canvas.drawText("Patient Profile & Consent", 36f, y, sectionPaint)
            y += 18f
            canvas.drawText(
                "Patient ID: ${patient.patientCode} • Name: ${patient.fullName} • Age: ${patient.ageYears} yrs",
                36f, y, bodyPaint
            )
            y += 16f
            canvas.drawText(
                "Consent Attestation: ${if (patient.consentSigned) "Signed & Verified" else "Pending Consent"}",
                36f, y, bodyPaint
            )

            y += 28f
            canvas.drawText("Refraction Prescription (Rx)", 36f, y, sectionPaint)
            y += 18f
            canvas.drawText(
                "OD (Right): Sph ${fmtD(patient.odSphere)}  Cyl ${fmtD(patient.odCylinder)}  Axis ${patient.odAxis}°  Add ${fmtD(patient.odAdd)}",
                36f, y, bodyPaint
            )
            y += 16f
            canvas.drawText(
                "OS (Left):  Sph ${fmtD(patient.osSphere)}  Cyl ${fmtD(patient.osCylinder)}  Axis ${patient.osAxis}°  Add ${fmtD(patient.osAdd)}",
                36f, y, bodyPaint
            )

            y += 28f
            canvas.drawText("Camera-Assisted Eye Measurement History", 36f, y, sectionPaint)
            y += 18f
            if (measurements.isEmpty()) {
                canvas.drawText("No eye measurements recorded for this patient yet.", 36f, y, mutedPaint)
                y += 18f
            } else {
                measurements.take(5).forEachIndexed { idx, m ->
                    canvas.drawText(
                        "${idx + 1}. [${m.measurementMode}] Binocular IPD: ${m.binocularIpdMm} mm (OD ${m.rightMonoIpdMm} / OS ${m.leftMonoIpdMm} mm)",
                        36f, y, bodyPaint
                    )
                    y += 15f
                    canvas.drawText(
                        "   Pupil: OD ${m.rightPupilDiameterMm} / OS ${m.leftPupilDiameterMm} mm (${m.lightingLuxLevel}) • Visible Iris: ${m.rightVisibleIrisMm}/${m.leftVisibleIrisMm} mm",
                        36f, y, mutedPaint
                    )
                    y += 14f
                    canvas.drawText(
                        "   Confidence: ${m.confidenceScore.toInt()}% • Calibration: ${m.calibrationSource} • Verified: ${if (m.verifiedByClinician) "Yes" else "Unverified"}",
                        36f, y, mutedPaint
                    )
                    y += 20f
                }
            }

            y = 770f
            canvas.drawText(
                "CLINICAL NOTICE: Smartphone optical measurements are assistive estimates requiring clinician verification prior to dispensing.",
                36f, y, mutedPaint
            )
            canvas.drawText(
                "Visible iris diameter (HVID) is distinct from true anatomical corneal white-to-white diameter.",
                36f, y + 14f, mutedPaint
            )

            doc.finishPage(page)

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val pdfFile = File(reportsDir, "nexvue_report_${patient.patientCode.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf")
            FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
            doc.close()

            sharePdfFile(context, pdfFile, "Nexvue Clinical Report - ${patient.patientCode}")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportProductSpecPdfAndShare(context: Context, product: NexvueProduct): Result<Unit> {
        return try {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val headerPaint = Paint().apply { color = Color.rgb(6, 40, 84) }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply { color = Color.rgb(34, 211, 238); textSize = 11f }
            val labelPaint = Paint().apply {
                color = Color.rgb(6, 40, 84)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 11f }

            canvas.drawRect(0f, 0f, 595f, 92f, headerPaint)
            canvas.drawText("NEXVUE OPHTHALMIC LENSES", 36f, 40f, titlePaint)
            canvas.drawText("Official Technical Product Specification • ${product.sku}", 36f, 62f, subPaint)

            var y = 126f
            canvas.drawText(product.name, 36f, y, labelPaint)
            y += 18f
            canvas.drawText("Series: ${product.series} | Design: ${product.designType}", 36f, y, bodyPaint)
            y += 18f
            canvas.drawText("Indices: ${product.indices.joinToString(", ")} | Abbe: ${product.abbeValue} | Material: ${product.material}", 36f, y, bodyPaint)
            y += 28f

            canvas.drawText("Description", 36f, y, labelPaint)
            y += 18f
            y = drawWrappedText(canvas, product.description, 36f, y, 520f, bodyPaint) + 14f

            canvas.drawText("Coatings & Surface Treatments", 36f, y, labelPaint)
            y += 18f
            y = drawWrappedText(canvas, product.coatings, 36f, y, 520f, bodyPaint) + 14f

            canvas.drawText("Recommended Clinical Applications", 36f, y, labelPaint)
            y += 18f
            y = drawWrappedText(canvas, product.recommendedApplications, 36f, y, 520f, bodyPaint) + 14f

            canvas.drawText("Fitting & Dispensing Notes", 36f, y, labelPaint)
            y += 18f
            y = drawWrappedText(canvas, product.fittingNotes, 36f, y, 520f, bodyPaint) + 18f

            canvas.drawText("Verification Source: ${product.verificationSource}", 36f, y, bodyPaint)

            doc.finishPage(page)

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val pdfFile = File(reportsDir, "nexvue_spec_${product.sku}.pdf")
            FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
            doc.close()

            sharePdfFile(context, pdfFile, "${product.name} Technical Datasheet")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sharePdfFile(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint
    ): Float {
        var y = startY
        val words = text.split(" ")
        var line = StringBuilder()
        for (w in words) {
            val test = if (line.isEmpty()) w else "$line $w"
            if (paint.measureText(test) > maxWidth) {
                canvas.drawText(line.toString(), x, y, paint)
                y += 16f
                line = StringBuilder(w)
            } else {
                line = StringBuilder(test)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), x, y, paint)
            y += 16f
        }
        return y
    }

    private fun fmtD(v: Double): String =
        if (v >= 0) "+${"%.2f".format(v)}" else "%.2f".format(v)
}
