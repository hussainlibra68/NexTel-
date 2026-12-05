package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProfessionalRole(val displayName: String) {
    PENDING("Pending Verification"),
    OPHTHALMOLOGIST("Ophthalmologist"),
    OPTOMETRIST("Optometrist"),
    SPECIALIST("Eye Specialist"),
    DISTRIBUTOR("Authorized Distributor"),
    LAB_TECH("Optical Lab / Dispensing"),
    ADMIN("Nexvue Administrator");

    companion object {
        fun fromRaw(raw: String?): ProfessionalRole =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AccountStatus(val displayName: String) {
    PENDING("Pending Admin Approval"),
    APPROVED("Verified & Active"),
    REJECTED("Application Declined"),
    SUSPENDED("Account Suspended");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class OrderStatus(val displayName: String) {
    PENDING("Pending"),
    PROCESSING("Processing"),
    COMPLETED("Completed"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class ProfessionalProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val fullName: String = "",
    val role: String = ProfessionalRole.PENDING.name,
    val status: String = AccountStatus.PENDING.name,
    val licenseNumber: String = "",
    val workplaceName: String = "",
    val workplaceCity: String = "",
    val distributorCode: String = "",
    val twoFactorEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: ProfessionalRole get() = ProfessionalRole.fromRaw(role)
    val parsedStatus: AccountStatus get() = AccountStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "email" to email,
        "fullName" to fullName,
        "role" to role,
        "status" to status,
        "licenseNumber" to licenseNumber.ifBlank { null },
        "workplaceName" to workplaceName,
        "workplaceCity" to workplaceCity.ifBlank { null },
        "distributorCode" to distributorCode.ifBlank { null },
        "twoFactorEnabled" to twoFactorEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class DistributorInviteCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val distributorName: String = "",
    val assignedRole: String = ProfessionalRole.OPTOMETRIST.name,
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "code" to code,
        "distributorName" to distributorName,
        "assignedRole" to assignedRole,
        "active" to active,
        "createdBy" to createdBy,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class NexvueProduct(
    @DocumentId val id: String = "",
    val sku: String = "",
    val name: String = "",
    val series: String = "",
    val description: String = "",
    val indices: List<String> = emptyList(),
    val material: String = "",
    val abbeValue: Double = 35.0,
    val designType: String = "",
    val coatings: String = "",
    val recommendedApplications: String = "",
    val fittingNotes: String = "",
    val verificationSource: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "sku" to sku,
        "name" to name,
        "series" to series,
        "description" to description,
        "indices" to indices,
        "material" to material,
        "abbeValue" to abbeValue,
        "designType" to designType,
        "coatings" to coatings,
        "recommendedApplications" to recommendedApplications,
        "fittingNotes" to fittingNotes,
        "verificationSource" to verificationSource,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PatientRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val patientCode: String = "",
    val fullName: String = "",
    val ageYears: Long = 30L,
    val consentSigned: Boolean = false,
    val odSphere: Double = 0.0,
    val odCylinder: Double = 0.0,
    val odAxis: Long = 0L,
    val odAdd: Double = 0.0,
    val osSphere: Double = 0.0,
    val osCylinder: Double = 0.0,
    val osAxis: Long = 0L,
    val osAdd: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "patientCode" to patientCode,
        "fullName" to fullName,
        "ageYears" to ageYears,
        "consentSigned" to consentSigned,
        "odSphere" to odSphere,
        "odCylinder" to odCylinder,
        "odAxis" to odAxis,
        "odAdd" to odAdd,
        "osSphere" to osSphere,
        "osCylinder" to osCylinder,
        "osAxis" to osAxis,
        "osAdd" to osAdd,
        "notes" to notes.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class EyeMeasurementRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val patientId: String = "",
    val patientCode: String = "",
    val measurementMode: String = "DISTANCE",
    val binocularIpdMm: Double = 63.0,
    val rightMonoIpdMm: Double = 31.5,
    val leftMonoIpdMm: Double = 31.5,
    val rightPupilDiameterMm: Double = 3.8,
    val leftPupilDiameterMm: Double = 3.8,
    val rightVisibleIrisMm: Double = 11.7,
    val leftVisibleIrisMm: Double = 11.7,
    val lightingLuxLevel: String = "PHOTOPIC",
    val focusSharpnessScore: Double = 0.0,
    val confidenceScore: Double = 0.0,
    val calibrationSource: String = "UNCALIBRATED_ESTIMATE",
    val verifiedByClinician: Boolean = false,
    val fittingHeightMm: Double = 18.0,
    val clinicalNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "patientId" to patientId,
        "patientCode" to patientCode,
        "measurementMode" to measurementMode,
        "binocularIpdMm" to binocularIpdMm,
        "rightMonoIpdMm" to rightMonoIpdMm,
        "leftMonoIpdMm" to leftMonoIpdMm,
        "rightPupilDiameterMm" to rightPupilDiameterMm,
        "leftPupilDiameterMm" to leftPupilDiameterMm,
        "rightVisibleIrisMm" to rightVisibleIrisMm,
        "leftVisibleIrisMm" to leftVisibleIrisMm,
        "lightingLuxLevel" to lightingLuxLevel,
        "focusSharpnessScore" to focusSharpnessScore,
        "confidenceScore" to confidenceScore,
        "calibrationSource" to calibrationSource,
        "verifiedByClinician" to verifiedByClinician,
        "fittingHeightMm" to fittingHeightMm,
        "clinicalNote" to clinicalNote.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class MyopiaProgressionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val patientId: String = "",
    val patientCode: String = "",
    val odSphericalEq: Double = 0.0,
    val osSphericalEq: Double = 0.0,
    val odAxialLengthMm: Double? = null,
    val osAxialLengthMm: Double? = null,
    val followUpMonths: Long = 6L,
    val clinicalNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "patientId" to patientId,
        "patientCode" to patientCode,
        "odSphericalEq" to odSphericalEq,
        "osSphericalEq" to osSphericalEq,
        "odAxialLengthMm" to odAxialLengthMm,
        "osAxialLengthMm" to osAxialLengthMm,
        "followUpMonths" to followUpMonths,
        "clinicalNote" to clinicalNote.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class LensOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clinicianName: String = "",
    val distributorId: String = "",
    val patientCode: String = "",
    val productSku: String = "",
    val productName: String = "",
    val selectedIndex: String = "1.56",
    val coating: String = "",
    val odRxSummary: String = "",
    val osRxSummary: String = "",
    val rightMonoPdMm: Double = 31.5,
    val leftMonoPdMm: Double = 31.5,
    val fittingHeightMm: Double = 18.0,
    val frameDimensions: String = "",
    val status: String = OrderStatus.PENDING.name,
    val trackingNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: OrderStatus get() = OrderStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "clinicianName" to clinicianName,
        "distributorId" to distributorId,
        "patientCode" to patientCode,
        "productSku" to productSku,
        "productName" to productName,
        "selectedIndex" to selectedIndex,
        "coating" to coating,
        "odRxSummary" to odRxSummary,
        "osRxSummary" to osRxSummary,
        "rightMonoPdMm" to rightMonoPdMm,
        "leftMonoPdMm" to leftMonoPdMm,
        "fittingHeightMm" to fittingHeightMm,
        "frameDimensions" to frameDimensions,
        "status" to OrderStatus.PENDING.name,
        "trackingNote" to trackingNote.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val resourceType: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object VerifiedNexvueCatalog {
    val officialProducts: List<NexvueProduct> = listOf(
        NexvueProduct(
            id = "nvx_uv_hd_prime",
            sku = "NVX-UVHD-156",
            name = "NexVue UV HD Prime",
            series = "Everyday Prime",
            description = "Flagship CW55 aspheric ophthalmic lens delivering UV400 (UVA & UVB) protection, crisp visual transparency, and durable daily scratch resistance.",
            indices = listOf("1.56"),
            material = "CW55 Optical Resin",
            abbeValue = 35.0,
            designType = "Aspheric Single Vision",
            coatings = "Hard Multi-Coating (HMC), Super Hydrophobic, Green Coating with EMI",
            recommendedApplications = "Everyday single-vision correction, moderate prescriptions requiring light weight and low surface reflection.",
            fittingNotes = "Verify monocular distance PD and optical center height on frame; compatible with standard full-rim and semi-rimless frames.",
            verificationSource = "Verified via nexvuelenses.uk official portfolio"
        ),
        NexvueProduct(
            id = "nvx_kids_jr",
            sku = "NVX-JR-KIDS",
            name = "NexVue UV HD Prime Jr. (Kids)",
            series = "Pediatric & Active",
            description = "Impact-resistant lightweight lenses engineered for active children and junior wearers, combining UV400 protection and reinforced scratch resistance.",
            indices = listOf("1.50", "1.56", "1.60"),
            material = "Impact-Resistant Optical Polymer",
            abbeValue = 40.0,
            designType = "Junior Aspheric",
            coatings = "Optilax Hard Coat + Super Hydrophobic + UV400",
            recommendedApplications = "Pediatric daily wear, school & outdoor sports requiring durability and UV filtration.",
            fittingNotes = "Measure pediatric monocular PD carefully and confirm bridge pad stability; use 1.60 index for higher prescriptions.",
            verificationSource = "Verified via nexvuelenses.uk Junior / Active Kids series"
        ),
        NexvueProduct(
            id = "nvx_vision_hd_blue",
            sku = "NVX-VHD-BLUE",
            name = "Vision HD Blue Defense (Gaming Plus)",
            series = "Digital & Gaming",
            description = "Digital screen protection lens utilizing Nex-Blue / Blue UV++ selective HEV blue-light filtration to enhance screen contrast and minimize digital visual fatigue.",
            indices = listOf("1.56", "1.60", "1.67"),
            material = "High-Clarity Blue-Filter Resin",
            abbeValue = 36.0,
            designType = "Digital Aspheric",
            coatings = "Optilax Blue Defense (Nex-Blue / Blue UV++), Anti-Reflective, Smudge & Water Repellent",
            recommendedApplications = "Esports, extended monitor work, software engineering, and multi-device digital environments.",
            fittingNotes = "Confirm near/intermediate working distance PD (typically 1.5-2.0mm narrower than distance PD) when ordering dedicated computer specs.",
            verificationSource = "Verified via nexvuelenses.uk Vision HD Blue Defense portfolio"
        ),
        NexvueProduct(
            id = "nvx_dual_vue_drive",
            sku = "NVX-DV-DRIVE",
            name = "Dual Vue Drive Plus",
            series = "5th-Gen Drive Series",
            description = "5th-generation driving lens optimized for wide peripheral fields of view, reducing dazzling headlight and streetlight glare while improving low-light contrast.",
            indices = listOf("1.50", "1.56", "1.60", "1.67", "1.74"),
            material = "Multi-Index Optical Resin (1.50 to 1.74)",
            abbeValue = 38.0,
            designType = "Aspheric / Freeform Drive",
            coatings = "Optilax Drive Anti-Glare, Day/Night Contrast Filter, UV400",
            recommendedApplications = "Night driving, wet-road glare reduction, highway commuting, and professional drivers.",
            fittingNotes = "Ensure accurate pupil height and mesopic pupil diameter documentation; high-index 1.67/1.74 recommended above +/-4.00D.",
            verificationSource = "Verified via nexvuelenses.uk Dual Vue Drive series"
        ),
        NexvueProduct(
            id = "nvx_tri_shield",
            sku = "NVX-TS-3IN1",
            name = "NexVue Tri-Shield 3-in-1",
            series = "Adaptive Photochromic",
            description = "Three-layer integrated lens combining rapid photochromic indoor-to-outdoor tinting (Grey or Brown), UV protection, and digital blue-light filtration.",
            indices = listOf("1.56", "1.60", "1.67"),
            material = "Photochromic Adaptive Matrix",
            abbeValue = 35.0,
            designType = "Aspheric / Digital Progressive Ready",
            coatings = "Tri-Shield Photochromic + Optilax Super Hydrophobic AR + Blue Defense",
            recommendedApplications = "All-day indoor/outdoor wearers needing seamless glare adaptation without switching spectacles.",
            fittingNotes = "Photochromic activation depends on UV exposure and ambient temperature; inform patients about in-car UV-shielded windshields.",
            verificationSource = "Verified via nexvuelenses.uk Tri-Shield portfolio"
        ),
        NexvueProduct(
            id = "nvx_dual_vue_gaming_drive",
            sku = "NVX-DV-GD",
            name = "Dual Vue Gaming + Drive (Custom RX)",
            series = "Dual-Environment RX",
            description = "Custom digitally surfaced Optilax prescription configuration combining selective HEV digital glare attenuation with low-reflection night-driving contrast optimization.",
            indices = listOf("1.56", "1.60", "1.67", "1.74"),
            material = "Digital Freeform RX Blank",
            abbeValue = 36.0,
            designType = "Digital Freeform Dual-Task",
            coatings = "Optilax Dual AR + Selective Blue & Headlight Glare Attenuation",
            recommendedApplications = "Hybrid professionals transitioning from prolonged screen sessions to evening driving.",
            fittingNotes = "Requires verified monocular PD, fitting height, and frame wrap/pantoscopic tilt data before lab surfacing.",
            verificationSource = "Nexvue Custom RX / Optilax clinical configuration"
        ),
        NexvueProduct(
            id = "nvx_myocare_advisory",
            sku = "NVX-MYO-REF",
            name = "MYOCARE / Myopia Control Reference",
            series = "Myopia Management Advisory",
            description = "Reference profile for clinical myopia-management tracking and custom optical dispensing. Note: MyoCare (C.A.R.E. technology) is an industry-recognized myopia-control design; verify distributor portfolio availability before ordering.",
            indices = listOf("1.59", "1.60", "1.67"),
            material = "Pediatric Impact / High-Index Design",
            abbeValue = 39.0,
            designType = "Peripheral Defocus / Clinical Control Reference",
            coatings = "Hard Anti-Reflective + UV400 Protection",
            recommendedApplications = "Licensed optometrist/ophthalmologist longitudinal myopia progression monitoring and follow-up documentation.",
            fittingNotes = "This module records progression metrics only and does not independently diagnose or treat myopia. Verify frame centration at every 6-month visit.",
            verificationSource = "Clinical Advisory Reference (verify regional distributor SKU availability)"
        )
    )
}
