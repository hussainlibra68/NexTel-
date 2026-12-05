package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.NexvueAiService
import com.example.core.configureAppCheck
import com.example.data.CalibrationDataStore
import com.example.data.NexvueRepository
import com.example.model.AccountStatus
import com.example.model.VerifiedNexvueCatalog
import com.example.ui.NexvueMainViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.NexvueSplashScreen
import com.example.ui.auth.ProfessionalVerificationGateScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AdminDistributorPortalScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AppRoute
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EyeMeasurementStudioScreen
import com.example.ui.screens.LensInspectionScreen
import com.example.ui.screens.OpticalIntelligenceScreen
import com.example.ui.screens.OrderManagementScreen
import com.example.ui.screens.PatientManagementScreen
import com.example.ui.screens.ProductCatalogueScreen
import com.example.ui.theme.NexvueTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NexvueTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NexvueAppRoot()
                }
            }
        }
    }
}

@Composable
fun NexvueAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        NexvueSplashScreen(
            onInitializeServices = {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        isGuestMode = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onUnauthenticated = {},
                    scope = scope
                )
            },
            onSplashFinished = { showSplash = false }
        )
    } else if (currentUser == null && !isGuestMode) {
        AuthScreen(
            onAuthSuccess = {
                isGuestMode = false
                currentUser = Firebase.auth.currentUser
            },
            onGuestSignIn = {
                isGuestMode = true
            }
        )
    } else {
        val uid = if (isGuestMode) "guest_preview" else currentUser!!.uid
        val email = if (isGuestMode) "guest@nexvue.preview" else (currentUser!!.email ?: "")
        key(uid, isGuestMode) {
            AuthenticatedNexvueShell(
                currentUserId = uid,
                currentUserEmail = email,
                isGuestMode = isGuestMode,
                onSignOut = {
                    if (isGuestMode) {
                        isGuestMode = false
                    } else {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = { currentUser = null }
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedNexvueShell(
    currentUserId: String,
    currentUserEmail: String,
    isGuestMode: Boolean,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember(currentUserId) { NexvueRepository(context) }

    val viewModel: NexvueMainViewModel = viewModel(
        key = "$currentUserId:$isGuestMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                NexvueMainViewModel(
                    repository = NexvueRepository(db),
                    calibrationStore = CalibrationDataStore(app),
                    aiService = NexvueAiService(),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    isGuestMode = isGuestMode
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            ProfessionalVerificationGateScreen(
                userEmail = currentUserEmail,
                existingProfile = null,
                repository = repository,
                onSignOut = onSignOut
            )
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null || profile.parsedStatus != AccountStatus.APPROVED) {
                ProfessionalVerificationGateScreen(
                    userEmail = currentUserEmail,
                    existingProfile = profile,
                    repository = repository,
                    onSignOut = onSignOut
                )
            } else {
                ApprovedClinicalWorkspace(
                    viewModel = viewModel,
                    profile = profile,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun ApprovedClinicalWorkspace(
    viewModel: NexvueMainViewModel,
    profile: com.example.model.ProfessionalProfile,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoute.DASHBOARD.route

    val calibration by viewModel.calibrationState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val patientsState by viewModel.patientsState.collectAsStateWithLifecycle()
    val measurementsState by viewModel.measurementsState.collectAsStateWithLifecycle()
    val myopiaLogsState by viewModel.myopiaLogsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val allProfilesState by viewModel.allProfilesAdminState.collectAsStateWithLifecycle()
    val inviteCodesState by viewModel.inviteCodesAdminState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()

    val recommendationState by viewModel.recommendationState.collectAsStateWithLifecycle()
    val quickBriefState by viewModel.quickBriefState.collectAsStateWithLifecycle()
    val lensInspectionState by viewModel.lensInspectionState.collectAsStateWithLifecycle()
    val eyeAiState by viewModel.eyeAiVerificationState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreamingState by viewModel.chatStreamingState.collectAsStateWithLifecycle()

    val draftSku by viewModel.draftOrderProductSku.collectAsStateWithLifecycle()
    val draftRightPd by viewModel.draftOrderRightPd.collectAsStateWithLifecycle()
    val draftLeftPd by viewModel.draftOrderLeftPd.collectAsStateWithLifecycle()
    val draftFitHeight by viewModel.draftOrderFittingHeight.collectAsStateWithLifecycle()
    val draftFrameDims by viewModel.draftOrderFrameDims.collectAsStateWithLifecycle()

    var intelligenceInitialTab by remember { mutableIntStateOf(0) }

    val products = (productsState as? UiState.Success)?.data ?: VerifiedNexvueCatalog.officialProducts
    val patients = (patientsState as? UiState.Success)?.data ?: emptyList()
    val measurements = (measurementsState as? UiState.Success)?.data ?: emptyList()
    val myopiaLogs = (myopiaLogsState as? UiState.Success)?.data ?: emptyList()
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
    val allProfiles = (allProfilesState as? UiState.Success)?.data ?: emptyList()
    val inviteCodes = (inviteCodesState as? UiState.Success)?.data ?: emptyList()
    val auditLogs = (auditLogsState as? UiState.Success)?.data ?: emptyList()

    val navItems = listOf(
        Triple(AppRoute.DASHBOARD, "Home", Pair(Icons.Filled.Dashboard, Icons.Outlined.Dashboard)),
        Triple(AppRoute.EYE_STUDIO, "Eye Studio", Pair(Icons.Filled.CenterFocusStrong, Icons.Outlined.CenterFocusStrong)),
        Triple(AppRoute.INTELLIGENCE, "Optical AI", Pair(Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)),
        Triple(AppRoute.PATIENTS, "Patients", Pair(Icons.Filled.Group, Icons.Outlined.Group)),
        Triple(AppRoute.ASSISTANT, "Assistant", Pair(Icons.Filled.Psychology, Icons.Outlined.Psychology))
    )

    val navigateTo: (AppRoute) -> Unit = { target ->
        navController.navigate(target.route) {
            popUpTo(AppRoute.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            navItems.forEach { (route, label, icons) ->
                                val selected = currentRoute == route.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(route) },
                                    icon = {
                                        Icon(
                                            if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { (route, label, icons) ->
                            val selected = currentRoute == route.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(route) },
                                icon = {
                                    Icon(
                                        if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoute.DASHBOARD.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoute.DASHBOARD.route) {
                        DashboardScreen(
                            profile = profile,
                            calibration = calibration,
                            patients = patients,
                            measurements = measurements,
                            orders = orders,
                            onNavigate = navigateTo,
                            onOpenThicknessTab = {
                                intelligenceInitialTab = 1
                                navigateTo(AppRoute.INTELLIGENCE)
                            },
                            onOpenFittingTab = {
                                intelligenceInitialTab = 2
                                navigateTo(AppRoute.INTELLIGENCE)
                            },
                            onSignOut = onSignOut
                        )
                    }
                    composable(AppRoute.EYE_STUDIO.route) {
                        EyeMeasurementStudioScreen(
                            viewModel = viewModel,
                            calibration = calibration,
                            patients = patients,
                            eyeAiState = eyeAiState,
                            onSendToDigitalFitting = { rPd, lPd, fitH ->
                                viewModel.setOrderPrefill(
                                    rightPd = rPd,
                                    leftPd = lPd,
                                    fittingHeight = fitH
                                )
                                intelligenceInitialTab = 2
                                navigateTo(AppRoute.INTELLIGENCE)
                            }
                        )
                    }
                    composable(AppRoute.INTELLIGENCE.route) {
                        OpticalIntelligenceScreen(
                            viewModel = viewModel,
                            initialTab = intelligenceInitialTab,
                            patients = patients,
                            myopiaLogs = myopiaLogs,
                            recommendationState = recommendationState,
                            quickBriefState = quickBriefState,
                            initialRightPd = draftRightPd,
                            initialLeftPd = draftLeftPd,
                            initialFittingHeight = draftFitHeight,
                            onCreateOrderFromFitting = { sku, rPd, lPd, fitH, frameDims ->
                                viewModel.setOrderPrefill(sku, rPd, lPd, fitH, frameDims)
                                navigateTo(AppRoute.ORDERS)
                            }
                        )
                    }
                    composable(AppRoute.INSPECTION.route) {
                        LensInspectionScreen(
                            viewModel = viewModel,
                            inspectionState = lensInspectionState
                        )
                    }
                    composable(AppRoute.CATALOG.route) {
                        ProductCatalogueScreen(
                            products = products,
                            onOrderProduct = { product ->
                                viewModel.setOrderPrefill(productSku = product.sku)
                                navigateTo(AppRoute.ORDERS)
                            }
                        )
                    }
                    composable(AppRoute.PATIENTS.route) {
                        PatientManagementScreen(
                            viewModel = viewModel,
                            profile = profile,
                            patients = patients,
                            measurements = measurements
                        )
                    }
                    composable(AppRoute.ORDERS.route) {
                        OrderManagementScreen(
                            viewModel = viewModel,
                            profile = profile,
                            products = products,
                            patients = patients,
                            orders = orders,
                            draftSku = draftSku,
                            draftRightPd = draftRightPd,
                            draftLeftPd = draftLeftPd,
                            draftFittingHeight = draftFitHeight,
                            draftFrameDims = draftFrameDims
                        )
                    }
                    composable(AppRoute.ASSISTANT.route) {
                        AiAssistantScreen(
                            viewModel = viewModel,
                            messages = chatMessages,
                            streamingState = chatStreamingState
                        )
                    }
                    composable(AppRoute.ADMIN_PORTAL.route) {
                        AdminDistributorPortalScreen(
                            viewModel = viewModel,
                            currentProfile = profile,
                            allProfiles = allProfiles,
                            inviteCodes = inviteCodes,
                            orders = orders,
                            auditLogs = auditLogs
                        )
                    }
                }
            }
        }
    }
}
