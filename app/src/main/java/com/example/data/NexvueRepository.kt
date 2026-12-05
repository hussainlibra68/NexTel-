package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountStatus
import com.example.model.AuditLogEntry
import com.example.model.DistributorInviteCode
import com.example.model.EyeMeasurementRecord
import com.example.model.LensOrder
import com.example.model.MyopiaProgressionRecord
import com.example.model.NexvueProduct
import com.example.model.OrderStatus
import com.example.model.PatientRecord
import com.example.model.ProfessionalProfile
import com.example.model.ProfessionalRole
import com.example.model.VerifiedNexvueCatalog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexvueRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "hussainlibra68@gmail.com"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun unwrapFirestoreError(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val target = firestoreError ?: (error as? Exception)
        if (target != null && auth.currentUser != null) {
            handleFirestoreError(target, op, path)
        }
    }

    // --- PROFILE & ACCESS CONTROL ---

    fun observeProfile(userId: String): Flow<ProfessionalProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        ProfessionalProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.GET, "users/$userId")
                throw error
            }

    suspend fun registerOrUpdateProfile(
        fullName: String,
        workplaceName: String,
        workplaceCity: String,
        licenseNumber: String,
        distributorCode: String,
        twoFactorEnabled: Boolean,
        requestedExisting: ProfessionalProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val email = auth.currentUser?.email ?: ""
        val path = "users/$uid"
        return try {
            require(fullName.trim().length in 2..80) { "Full name must be 2 to 80 characters." }
            require(workplaceName.trim().length in 2..120) { "Workplace name must be 2 to 120 characters." }

            val docRef = db.collection("users").document(uid)
            if (requestedExisting == null) {
                val isAdminBoot = email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) &&
                    (auth.currentUser?.isEmailVerified == true)
                val initialRole = if (isAdminBoot) ProfessionalRole.ADMIN.name else ProfessionalRole.PENDING.name
                val initialStatus = if (isAdminBoot) AccountStatus.APPROVED.name else AccountStatus.PENDING.name

                val profile = ProfessionalProfile(
                    userId = uid,
                    email = email,
                    fullName = fullName.trim(),
                    role = initialRole,
                    status = initialStatus,
                    licenseNumber = licenseNumber.trim(),
                    workplaceName = workplaceName.trim(),
                    workplaceCity = workplaceCity.trim(),
                    distributorCode = distributorCode.trim(),
                    twoFactorEnabled = twoFactorEnabled
                )
                docRef.set(profile.toCreateMap()).await()
                logAuditEvent("REGISTER_PROFILE", "users", "Profile registered for $workplaceName")
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to fullName.trim(),
                    "workplaceName" to workplaceName.trim(),
                    "workplaceCity" to workplaceCity.trim(),
                    "licenseNumber" to licenseNumber.trim(),
                    "distributorCode" to distributorCode.trim(),
                    "twoFactorEnabled" to twoFactorEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
                logAuditEvent("UPDATE_PROFILE", "users", "Updated workplace/2FA settings")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyInviteCode(code: String): Result<DistributorInviteCode?> {
        val clean = code.trim().uppercase()
        if (clean.length < 4 || !clean.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.success(null)
        }
        return try {
            val snap = db.collection("inviteCodes").document(clean).get().await()
            val parsed = if (snap.exists()) {
                snap.toObject(DistributorInviteCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(parsed?.takeIf { it.active })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "inviteCodes/$clean")
            Result.failure(e)
        }
    }

    // --- ADMIN PORTAL OPERATIONS ---

    fun observeAllProfiles(): Flow<List<ProfessionalProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    ProfessionalProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "users")
                throw error
            }

    suspend fun updateProfileAccess(
        targetUid: String,
        newRole: ProfessionalRole,
        newStatus: AccountStatus
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            require(targetUid.isNotBlank()) { "Target user ID required." }
            db.collection("users").document(targetUid).update(
                mapOf(
                    "role" to newRole.name,
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAuditEvent("ADMIN_ACCESS_UPDATE", "users", "Set $targetUid to ${newRole.name} / ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeInviteCodes(): Flow<List<DistributorInviteCode>> =
        db.collection("inviteCodes")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    DistributorInviteCode::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "inviteCodes")
                throw error
            }

    suspend fun createInviteCode(
        code: String,
        distributorName: String,
        assignedRole: ProfessionalRole
    ): Result<Unit> {
        val cleanCode = code.trim().uppercase()
        val path = "inviteCodes/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.length in 4..40 && cleanCode.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invite code must be 4-40 alphanumeric/dash characters."
            }
            require(distributorName.trim().length in 2..120) { "Distributor name required." }
            val model = DistributorInviteCode(
                code = cleanCode,
                distributorName = distributorName.trim(),
                assignedRole = if (assignedRole == ProfessionalRole.ADMIN || assignedRole == ProfessionalRole.PENDING) {
                    ProfessionalRole.OPTOMETRIST.name
                } else {
                    assignedRole.name
                },
                active = true,
                createdBy = uid
            )
            db.collection("inviteCodes").document(cleanCode).set(model.toCreateMap()).await()
            logAuditEvent("CREATE_INVITE_CODE", "inviteCodes", "Issued $cleanCode for $distributorName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- PRODUCT CATALOGUE ---

    fun observeProducts(): Flow<List<NexvueProduct>> =
        db.collection("products")
            .snapshots()
            .map { snap ->
                val remote = snap.toObjects(
                    NexvueProduct::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (remote.isEmpty()) VerifiedNexvueCatalog.officialProducts else remote
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "products")
                emit(VerifiedNexvueCatalog.officialProducts)
            }

    suspend fun seedOfficialProductsIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            val existing = db.collection("products").limit(1).get().await()
            if (existing.isEmpty) {
                VerifiedNexvueCatalog.officialProducts.forEach { product ->
                    db.collection("products").document(product.id).set(product.toCreateMap()).await()
                }
                logAuditEvent("SEED_CATALOG", "products", "Initialized verified Nexvue portfolio")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }

    suspend fun upsertProduct(product: NexvueProduct): Result<Unit> {
        val docId = product.id.ifBlank { product.sku.lowercase().replace(Regex("[^a-z0-9_\\-]"), "_") }
        val path = "products/$docId"
        return try {
            requireUserId()
            db.collection("products").document(docId).set(product.toCreateMap()).await()
            logAuditEvent("UPSERT_PRODUCT", "products", "Updated SKU ${product.sku}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PATIENT MANAGEMENT ---

    fun observePatients(userId: String): Flow<List<PatientRecord>> =
        db.collection("users").document(userId).collection("patients")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    PatientRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "users/$userId/patients")
                throw error
            }

    suspend fun savePatient(userId: String, patient: PatientRecord): Result<String> {
        val path = "users/$userId/patients"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user patient write." }
            require(patient.fullName.trim().length in 2..80) { "Patient name must be 2-80 characters." }
            require(patient.patientCode.trim().length in 3..32) { "Patient ID code must be 3-32 characters." }
            require(patient.ageYears in 1L..120L) { "Age must be between 1 and 120." }

            val collection = db.collection("users").document(uid).collection("patients")
            if (patient.id.isBlank()) {
                val docRef = collection.document()
                val toWrite = patient.copy(userId = uid)
                docRef.set(toWrite.toCreateMap()).await()
                logAuditEvent("CREATE_PATIENT", "patients", "Created patient ${patient.patientCode}")
                Result.success(docRef.id)
            } else {
                val docRef = collection.document(patient.id)
                val updates = mapOf(
                    "patientCode" to patient.patientCode.trim(),
                    "fullName" to patient.fullName.trim(),
                    "ageYears" to patient.ageYears,
                    "consentSigned" to patient.consentSigned,
                    "odSphere" to patient.odSphere.coerceIn(-25.0, 25.0),
                    "odCylinder" to patient.odCylinder.coerceIn(-12.0, 12.0),
                    "odAxis" to patient.odAxis.coerceIn(0L, 180L),
                    "odAdd" to patient.odAdd.coerceIn(0.0, 6.0),
                    "osSphere" to patient.osSphere.coerceIn(-25.0, 25.0),
                    "osCylinder" to patient.osCylinder.coerceIn(-12.0, 12.0),
                    "osAxis" to patient.osAxis.coerceIn(0L, 180L),
                    "osAdd" to patient.osAdd.coerceIn(0.0, 6.0),
                    "notes" to patient.notes.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
                logAuditEvent("UPDATE_PATIENT", "patients", "Updated patient ${patient.patientCode}")
                Result.success(patient.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePatient(userId: String, patientId: String): Result<Unit> {
        val path = "users/$userId/patients/$patientId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user delete." }
            db.collection("users").document(uid).collection("patients").document(patientId).delete().await()
            logAuditEvent("DELETE_PATIENT", "patients", "Deleted patient $patientId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MEASUREMENTS ---

    fun observeMeasurements(userId: String): Flow<List<EyeMeasurementRecord>> =
        db.collection("users").document(userId).collection("measurements")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    EyeMeasurementRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "users/$userId/measurements")
                throw error
            }

    suspend fun saveMeasurement(userId: String, record: EyeMeasurementRecord): Result<String> {
        val path = "users/$userId/measurements"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user measurement write." }
            val docRef = db.collection("users").document(uid).collection("measurements").document()
            val bounded = record.copy(
                userId = uid,
                binocularIpdMm = record.binocularIpdMm.coerceIn(40.0, 90.0),
                rightMonoIpdMm = record.rightMonoIpdMm.coerceIn(20.0, 45.0),
                leftMonoIpdMm = record.leftMonoIpdMm.coerceIn(20.0, 45.0),
                rightPupilDiameterMm = record.rightPupilDiameterMm.coerceIn(1.5, 10.0),
                leftPupilDiameterMm = record.leftPupilDiameterMm.coerceIn(1.5, 10.0),
                rightVisibleIrisMm = record.rightVisibleIrisMm.coerceIn(8.0, 15.0),
                leftVisibleIrisMm = record.leftVisibleIrisMm.coerceIn(8.0, 15.0),
                focusSharpnessScore = record.focusSharpnessScore.coerceIn(0.0, 100.0),
                confidenceScore = record.confidenceScore.coerceIn(0.0, 100.0),
                fittingHeightMm = record.fittingHeightMm.coerceIn(0.0, 45.0)
            )
            docRef.set(bounded.toCreateMap()).await()
            logAuditEvent(
                "SAVE_MEASUREMENT",
                "measurements",
                "Saved ${bounded.measurementMode} IPD=${bounded.binocularIpdMm}mm (${bounded.calibrationSource})"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- MYOPIA PROGRESSION LOGS ---

    fun observeMyopiaLogs(userId: String): Flow<List<MyopiaProgressionRecord>> =
        db.collection("users").document(userId).collection("myopiaLogs")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    MyopiaProgressionRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "users/$userId/myopiaLogs")
                throw error
            }

    suspend fun addMyopiaLog(userId: String, log: MyopiaProgressionRecord): Result<Unit> {
        val path = "users/$userId/myopiaLogs"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("myopiaLogs").document()
            val bounded = log.copy(
                userId = uid,
                odSphericalEq = log.odSphericalEq.coerceIn(-25.0, 25.0),
                osSphericalEq = log.osSphericalEq.coerceIn(-25.0, 25.0),
                followUpMonths = log.followUpMonths.coerceIn(1L, 24L)
            )
            docRef.set(bounded.toCreateMap()).await()
            logAuditEvent("ADD_MYOPIA_LOG", "myopiaLogs", "Logged SE for ${log.patientCode}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- DIGITAL LENS ORDERS ---

    fun observeOrders(userId: String, role: ProfessionalRole): Flow<List<LensOrder>> {
        val query: Query = when (role) {
            ProfessionalRole.ADMIN -> db.collection("orders")
            ProfessionalRole.DISTRIBUTOR, ProfessionalRole.LAB_TECH ->
                db.collection("orders").whereEqualTo("distributorId", userId)
            else ->
                db.collection("orders").whereEqualTo("userId", userId)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(
                    LensOrder::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "orders")
                throw error
            }
    }

    suspend fun submitOrder(order: LensOrder): Result<String> {
        return try {
            val uid = requireUserId()
            val docRef = db.collection("orders").document()
            val bounded = order.copy(
                userId = uid,
                rightMonoPdMm = order.rightMonoPdMm.coerceIn(20.0, 45.0),
                leftMonoPdMm = order.leftMonoPdMm.coerceIn(20.0, 45.0),
                fittingHeightMm = order.fittingHeightMm.coerceIn(8.0, 40.0),
                status = OrderStatus.PENDING.name
            )
            docRef.set(bounded.toCreateMap()).await()
            logAuditEvent("SUBMIT_ORDER", "orders", "Order ${docRef.id} for ${order.productName}")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "orders")
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(orderId: String, status: OrderStatus, trackingNote: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to status.name,
                    "trackingNote" to trackingNote.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAuditEvent("UPDATE_ORDER_STATUS", "orders", "Order $orderId -> ${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- AUDIT LOGGING ---

    fun observeAuditLogs(userId: String, isAdmin: Boolean): Flow<List<AuditLogEntry>> {
        val query = if (isAdmin) {
            db.collection("auditLogs").limit(50)
        } else {
            db.collection("auditLogs").whereEqualTo("userId", userId).limit(30)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(
                    AuditLogEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapFirestoreError(error, OperationType.LIST, "auditLogs")
                emit(emptyList())
            }
    }

    private suspend fun logAuditEvent(action: String, resourceType: String, details: String) {
        val user = auth.currentUser ?: return
        try {
            val payload = mapOf(
                "userId" to user.uid,
                "actorEmail" to (user.email ?: "unknown"),
                "action" to action.take(80),
                "resourceType" to resourceType.take(60),
                "details" to details.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("auditLogs").document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Audit log failures should not block primary user flow
        }
    }
}
