package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.EyeVisionVerificationResult
import com.example.ai.LensInspectionResult
import com.example.ai.LensRecommendationOutput
import com.example.ai.NexvueAiService
import com.example.cv.EyeCaptureAnalysis
import com.example.cv.EyeCvAnalyzer
import com.example.data.CalibrationDataStore
import com.example.data.DeviceCalibrationState
import com.example.data.NexvueRepository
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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val text: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class ChatMessage(
    val isUser: Boolean,
    val text: String,
    val modeLabel: String = ""
)

class NexvueMainViewModel(
    private val repository: NexvueRepository,
    private val calibrationStore: CalibrationDataStore,
    private val aiService: NexvueAiService,
    val currentUserId: String,
    val currentUserEmail: String,
    val isGuestMode: Boolean = false
) : ViewModel() {

    private val TAG = "NexvueMainVM"

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _guestPatients = MutableStateFlow<List<PatientRecord>>(emptyList())
    private val _guestMeasurements = MutableStateFlow<List<EyeMeasurementRecord>>(emptyList())
    private val _guestMyopiaLogs = MutableStateFlow<List<MyopiaProgressionRecord>>(emptyList())
    private val _guestOrders = MutableStateFlow<List<LensOrder>>(emptyList())
    private val _guestProducts = MutableStateFlow<List<NexvueProduct>>(VerifiedNexvueCatalog.officialProducts)
    private val _guestInviteCodes = MutableStateFlow<List<DistributorInviteCode>>(emptyList())

    val profileState: StateFlow<UiState<ProfessionalProfile?>> =
        if (isGuestMode) {
            flowOf(
                ProfessionalProfile(
                    id = "guest_preview",
                    userId = "guest_preview",
                    email = "guest@nexvue.preview",
                    fullName = "Guest Reviewer",
                    role = ProfessionalRole.ADMIN.name,
                    status = AccountStatus.APPROVED.name,
                    licenseNumber = "PREVIEW-MODE",
                    workplaceName = "NexTel Preview Clinic",
                    workplaceCity = "Local Session",
                    twoFactorEnabled = false
                ) as ProfessionalProfile?
            ).toUiState("guest_profile")
        } else {
            repository.observeProfile(currentUserId).toUiState("profile")
        }

    val calibrationState: StateFlow<DeviceCalibrationState> =
        calibrationStore.calibrationFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DeviceCalibrationState()
        )

    val productsState: StateFlow<UiState<List<NexvueProduct>>> =
        if (isGuestMode) _guestProducts.toUiState("guest_products")
        else repository.observeProducts().toUiState("products")

    val patientsState: StateFlow<UiState<List<PatientRecord>>> =
        if (isGuestMode) _guestPatients.toUiState("guest_patients")
        else repository.observePatients(currentUserId).toUiState("patients")

    val measurementsState: StateFlow<UiState<List<EyeMeasurementRecord>>> =
        if (isGuestMode) _guestMeasurements.toUiState("guest_measurements")
        else repository.observeMeasurements(currentUserId).toUiState("measurements")

    val myopiaLogsState: StateFlow<UiState<List<MyopiaProgressionRecord>>> =
        if (isGuestMode) _guestMyopiaLogs.toUiState("guest_myopiaLogs")
        else repository.observeMyopiaLogs(currentUserId).toUiState("myopiaLogs")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val ordersState: StateFlow<UiState<List<LensOrder>>> =
        if (isGuestMode) {
            _guestOrders.toUiState("guest_orders")
        } else {
            profileState.flatMapLatest { pState ->
                val profile = (pState as? UiState.Success)?.data
                if (profile != null && profile.parsedStatus == AccountStatus.APPROVED) {
                    repository.observeOrders(currentUserId, profile.parsedRole)
                        .map<List<LensOrder>, UiState<List<LensOrder>>> { UiState.Success(it) }
                        .catch { error ->
                            val fe = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fe == null && error is CancellationException) throw error
                            emit(UiState.Error((fe ?: error).localizedMessage ?: "Failed to load orders"))
                        }
                } else {
                    flowOf(UiState.Success(emptyList()))
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allProfilesAdminState: StateFlow<UiState<List<ProfessionalProfile>>> =
        if (isGuestMode) {
            flowOf<UiState<List<ProfessionalProfile>>>(UiState.Success(emptyList()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        } else {
            profileState.flatMapLatest { pState ->
                val profile = (pState as? UiState.Success)?.data
                if (profile?.parsedRole == ProfessionalRole.ADMIN && profile.parsedStatus == AccountStatus.APPROVED) {
                    repository.observeAllProfiles()
                        .map<List<ProfessionalProfile>, UiState<List<ProfessionalProfile>>> { UiState.Success(it) }
                        .catch { e ->
                            if (e is CancellationException) throw e
                            emit(UiState.Error(e.localizedMessage ?: "Failed to load profiles"))
                        }
                } else {
                    flowOf(UiState.Success(emptyList()))
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val inviteCodesAdminState: StateFlow<UiState<List<DistributorInviteCode>>> =
        if (isGuestMode) {
            _guestInviteCodes.toUiState("guest_invites")
        } else {
            profileState.flatMapLatest { pState ->
                val profile = (pState as? UiState.Success)?.data
                if (profile?.parsedRole == ProfessionalRole.ADMIN && profile.parsedStatus == AccountStatus.APPROVED) {
                    repository.observeInviteCodes()
                        .map<List<DistributorInviteCode>, UiState<List<DistributorInviteCode>>> { UiState.Success(it) }
                        .catch { e ->
                            if (e is CancellationException) throw e
                            emit(UiState.Error(e.localizedMessage ?: "Failed to load invite codes"))
                        }
                } else {
                    flowOf(UiState.Success(emptyList()))
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> =
        if (isGuestMode) {
            flowOf<UiState<List<AuditLogEntry>>>(UiState.Success(emptyList()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        } else {
            profileState.flatMapLatest { pState ->
                val profile = (pState as? UiState.Success)?.data
                if (profile != null && profile.parsedStatus == AccountStatus.APPROVED) {
                    repository.observeAuditLogs(currentUserId, profile.parsedRole == ProfessionalRole.ADMIN)
                        .map<List<AuditLogEntry>, UiState<List<AuditLogEntry>>> { UiState.Success(it) }
                        .catch { e ->
                            if (e is CancellationException) throw e
                            emit(UiState.Success(emptyList()))
                        }
                } else {
                    flowOf(UiState.Success(emptyList()))
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    // --- AI & CV STATES ---

    private val _recommendationState = MutableStateFlow<AiTaskState<LensRecommendationOutput>>(AiTaskState.Idle)
    val recommendationState: StateFlow<AiTaskState<LensRecommendationOutput>> = _recommendationState.asStateFlow()

    private val _quickBriefState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val quickBriefState: StateFlow<AiTaskState<String>> = _quickBriefState.asStateFlow()

    private val _lensInspectionState = MutableStateFlow<AiTaskState<LensInspectionResult>>(AiTaskState.Idle)
    val lensInspectionState: StateFlow<AiTaskState<LensInspectionResult>> = _lensInspectionState.asStateFlow()

    private val _eyeAiVerificationState = MutableStateFlow<AiTaskState<EyeVisionVerificationResult>>(AiTaskState.Idle)
    val eyeAiVerificationState: StateFlow<AiTaskState<EyeVisionVerificationResult>> = _eyeAiVerificationState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                isUser = false,
                text = "Welcome to NEXVUE Optical Intelligence Assistant. Ask about Nexvue portfolio specifications (UV HD Prime, Dual Vue Drive, Tri-Shield, Vision HD Blue Defense), lens index selection, Abbe values, decentration math, or fitting protocols.",
                modeLabel = "Grounded • gemini-4-hydrogen"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatStreamingState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val chatStreamingState: StateFlow<AiTaskState<String>> = _chatStreamingState.asStateFlow()

    // Order Pre-fill handoff from Digital Fitting / Recommendation
    private val _draftOrderProductSku = MutableStateFlow("NVX-UVHD-156")
    val draftOrderProductSku: StateFlow<String> = _draftOrderProductSku.asStateFlow()

    private val _draftOrderRightPd = MutableStateFlow(31.5)
    val draftOrderRightPd: StateFlow<Double> = _draftOrderRightPd.asStateFlow()

    private val _draftOrderLeftPd = MutableStateFlow(31.5)
    val draftOrderLeftPd: StateFlow<Double> = _draftOrderLeftPd.asStateFlow()

    private val _draftOrderFittingHeight = MutableStateFlow(18.5)
    val draftOrderFittingHeight: StateFlow<Double> = _draftOrderFittingHeight.asStateFlow()

    private val _draftOrderFrameDims = MutableStateFlow("52-18-140")
    val draftOrderFrameDims: StateFlow<String> = _draftOrderFrameDims.asStateFlow()

    fun setOrderPrefill(
        productSku: String? = null,
        rightPd: Double? = null,
        leftPd: Double? = null,
        fittingHeight: Double? = null,
        frameDims: String? = null
    ) {
        if (productSku != null) _draftOrderProductSku.value = productSku
        if (rightPd != null) _draftOrderRightPd.value = rightPd
        if (leftPd != null) _draftOrderLeftPd.value = leftPd
        if (fittingHeight != null) _draftOrderFittingHeight.value = fittingHeight
        if (frameDims != null) _draftOrderFrameDims.value = frameDims
    }

    // --- CALIBRATION ---

    fun calibrateWithReferenceCard(cardPixelWidth: Double, workingDistanceCm: Int, externalMacro: Boolean) {
        viewModelScope.launch {
            if (cardPixelWidth > 20.0) {
                val mmPerPx = 85.6 / cardPixelWidth
                calibrationStore.saveReferenceCardCalibration(mmPerPx, workingDistanceCm, externalMacro)
            }
        }
    }

    fun toggleExternalMacro(enabled: Boolean) {
        viewModelScope.launch {
            calibrationStore.setExternalMacroAccessory(enabled)
        }
    }

    fun resetCalibration() {
        viewModelScope.launch {
            calibrationStore.resetCalibration()
        }
    }

    fun analyzeCapturedEyeBitmap(bitmap: Bitmap, repeatabilitySamplesMm: List<Double>): EyeCaptureAnalysis {
        val cal = calibrationState.value
        val telemetry = EyeCvAnalyzer.analyzeBitmap(bitmap, cal)
        val spread = if (repeatabilitySamplesMm.size >= 2) {
            (repeatabilitySamplesMm.max() - repeatabilitySamplesMm.min())
        } else 0.0
        val warnings = buildList {
            if (!cal.referenceCardCalibrated) {
                add("Uncalibrated smartphone estimate: run 85.6mm Reference Card Calibration for improved scale accuracy.")
            }
            if (telemetry.focusSharpnessScore < 40f) {
                add("Suboptimal optical sharpness (${telemetry.focusSharpnessScore.toInt()}%): manual verification required.")
            }
            if (spread > 1.5) {
                add("Inter-frame repeatability variance ${"%.1f".format(spread)} mm exceeds 1.5 mm tolerance.")
            }
            add("Visible iris diameter (HVID) is an external landmark estimate and differs from anatomical corneal diameter.")
        }
        val calSource = when {
            cal.referenceCardCalibrated -> "CARD_REF_85_6MM"
            cal.externalMacroAccessory -> "DEVICE_PROFILE"
            else -> "UNCALIBRATED_ESTIMATE"
        }
        return EyeCaptureAnalysis(
            bitmap = bitmap,
            telemetry = telemetry,
            repeatabilitySpreadMm = spread,
            calibrationSource = calSource,
            warnings = warnings
        )
    }

    fun verifyEyeCaptureWithAi(bitmap: Bitmap, cvSummary: String) {
        viewModelScope.launch {
            _eyeAiVerificationState.value = AiTaskState.Loading
            val res = aiService.verifyEyeCaptureWithAi(bitmap, cvSummary)
            res.onSuccess { _eyeAiVerificationState.value = AiTaskState.Success(it) }
                .onFailure { _eyeAiVerificationState.value = AiTaskState.Error(it.localizedMessage ?: "AI eye check failed") }
        }
    }

    fun resetEyeAiVerification() {
        _eyeAiVerificationState.value = AiTaskState.Idle
    }

    // --- OPTICAL INTELLIGENCE ---

    fun runLensRecommendation(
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
        preferredIndex: String
    ) {
        viewModelScope.launch {
            _recommendationState.value = AiTaskState.Loading
            val catalog = (productsState.value as? UiState.Success)?.data ?: VerifiedNexvueCatalog.officialProducts
            val res = aiService.recommendNexvueLenses(
                odSphere, odCylinder, odAxis, odAdd,
                osSphere, osCylinder, osAxis, osAdd,
                frameDimensions, intendedUsage, preferredIndex, catalog
            )
            res.onSuccess { _recommendationState.value = AiTaskState.Success(it) }
                .onFailure { _recommendationState.value = AiTaskState.Error(it.localizedMessage ?: "Recommendation failed") }
        }
    }

    fun fetchQuickFittingBrief(productName: String, index: String, odRx: String, osRx: String, pdSummary: String) {
        viewModelScope.launch {
            _quickBriefState.value = AiTaskState.Loading
            val res = aiService.generateQuickFittingBrief(productName, index, odRx, osRx, pdSummary)
            res.onSuccess { _quickBriefState.value = AiTaskState.Success(it) }
                .onFailure { _quickBriefState.value = AiTaskState.Error(it.localizedMessage ?: "Quick brief failed") }
        }
    }

    // --- LENS INSPECTION ---

    fun inspectLensBitmap(bitmap: Bitmap, contextNote: String) {
        viewModelScope.launch {
            _lensInspectionState.value = AiTaskState.Loading
            val res = aiService.inspectLensImage(bitmap, contextNote)
            res.onSuccess { _lensInspectionState.value = AiTaskState.Success(it) }
                .onFailure { _lensInspectionState.value = AiTaskState.Error(it.localizedMessage ?: "Lens inspection failed") }
        }
    }

    // --- AI ASSISTANT CHAT ---

    fun sendAssistantQuery(query: String, useDeepThinking: Boolean) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val modeLabel = if (useDeepThinking) "Deep Thinking • gemini-4-carbon" else "Search Grounded • gemini-4-hydrogen"
        _chatMessages.value = _chatMessages.value + ChatMessage(isUser = true, text = clean, modeLabel = modeLabel)

        viewModelScope.launch {
            _chatStreamingState.value = AiTaskState.Loading
            try {
                var latestText = ""
                aiService.streamAssistantResponse(clean, useDeepThinking).collect { accumulated ->
                    latestText = accumulated
                    _chatStreamingState.value = AiTaskState.Streaming(accumulated)
                }
                if (latestText.isNotBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        isUser = false,
                        text = latestText,
                        modeLabel = modeLabel
                    )
                    _chatStreamingState.value = AiTaskState.Idle
                } else {
                    _chatStreamingState.value = AiTaskState.Error("Assistant returned an empty response.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _chatStreamingState.value = AiTaskState.Error(e.localizedMessage ?: "AI Assistant error")
            }
        }
    }

    // --- REPOSITORY MUTATIONS ---

    suspend fun savePatient(patient: PatientRecord): Result<String> {
        if (isGuestMode) {
            val id = patient.id.ifBlank { "guest_pt_${System.currentTimeMillis()}" }
            val saved = patient.copy(id = id, userId = currentUserId)
            _guestPatients.value = listOf(saved) + _guestPatients.value.filterNot { it.id == id }
            return Result.success(id)
        }
        return repository.savePatient(currentUserId, patient)
    }

    suspend fun deletePatient(patientId: String): Result<Unit> {
        if (isGuestMode) {
            _guestPatients.value = _guestPatients.value.filterNot { it.id == patientId }
            return Result.success(Unit)
        }
        return repository.deletePatient(currentUserId, patientId)
    }

    suspend fun saveMeasurement(record: EyeMeasurementRecord): Result<String> {
        if (isGuestMode) {
            val id = "guest_meas_${System.currentTimeMillis()}"
            _guestMeasurements.value = listOf(record.copy(id = id, userId = currentUserId)) + _guestMeasurements.value
            return Result.success(id)
        }
        return repository.saveMeasurement(currentUserId, record)
    }

    suspend fun addMyopiaLog(log: MyopiaProgressionRecord): Result<Unit> {
        if (isGuestMode) {
            val id = "guest_myo_${System.currentTimeMillis()}"
            _guestMyopiaLogs.value = listOf(log.copy(id = id, userId = currentUserId)) + _guestMyopiaLogs.value
            return Result.success(Unit)
        }
        return repository.addMyopiaLog(currentUserId, log)
    }

    suspend fun submitOrder(order: LensOrder): Result<String> {
        if (isGuestMode) {
            val id = "GUEST-${(1000..9999).random()}"
            _guestOrders.value = listOf(order.copy(id = id, userId = currentUserId, status = OrderStatus.PENDING.name)) + _guestOrders.value
            return Result.success(id)
        }
        return repository.submitOrder(order)
    }

    suspend fun updateOrderStatus(orderId: String, status: OrderStatus, note: String): Result<Unit> {
        if (isGuestMode) {
            _guestOrders.value = _guestOrders.value.map {
                if (it.id == orderId) it.copy(status = status.name, trackingNote = note) else it
            }
            return Result.success(Unit)
        }
        return repository.updateOrderStatus(orderId, status, note)
    }

    suspend fun updateAccountAccess(targetUid: String, role: ProfessionalRole, status: AccountStatus): Result<Unit> {
        if (isGuestMode) return Result.failure(IllegalStateException("Sign in with Google Admin account to manage cloud users."))
        return repository.updateProfileAccess(targetUid, role, status)
    }

    suspend fun createInviteCode(code: String, distributorName: String, role: ProfessionalRole): Result<Unit> {
        if (isGuestMode) {
            val entry = DistributorInviteCode(
                id = code.trim().uppercase(),
                code = code.trim().uppercase(),
                distributorName = distributorName.trim(),
                assignedRole = role.name,
                active = true,
                createdBy = currentUserId
            )
            _guestInviteCodes.value = listOf(entry) + _guestInviteCodes.value
            return Result.success(Unit)
        }
        return repository.createInviteCode(code, distributorName, role)
    }

    suspend fun seedCatalog(): Result<Unit> {
        if (isGuestMode) return Result.success(Unit)
        return repository.seedOfficialProductsIfEmpty()
    }

    suspend fun upsertProduct(product: NexvueProduct): Result<Unit> {
        if (isGuestMode) {
            val id = product.id.ifBlank { product.sku }
            _guestProducts.value = listOf(product.copy(id = id)) + _guestProducts.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
        return repository.upsertProduct(product)
    }
}
