package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.NexvueRepository
import com.example.model.AccountStatus
import com.example.model.DistributorInviteCode
import com.example.model.ProfessionalProfile
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.ClinicalAmberContainer
import com.example.ui.theme.ClinicalCrimson
import com.example.ui.theme.ClinicalCrimsonContainer
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.ClinicalEmeraldContainer
import com.example.ui.theme.ClinicalWhite
import com.example.ui.theme.NexvueCyanAccent
import com.example.ui.theme.NexvueDeepNavy
import com.example.ui.theme.NexvueLuminousCyan
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context as? Activity
                ?: throw IllegalStateException("Activity context required for Credential Manager sign-in.")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Google Sign-In failed.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onGuestSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        androidx.compose.ui.graphics.Color(0xFF020F24),
                        NexvueDeepNavy,
                        androidx.compose.ui.graphics.Color(0xFF072F64),
                        androidx.compose.ui.graphics.Color(0xFF03142E)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = androidx.compose.ui.graphics.Color(0xFF010B1C),
                border = androidx.compose.foundation.BorderStroke(1.dp, NexvueLuminousCyan.copy(alpha = 0.30f)),
                shadowElevation = 14.dp,
                modifier = Modifier.size(164.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nexvue_logo),
                    contentDescription = "NEXVUE Ophthalmic Lenses Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(30.dp))
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "OPTICAL INTELLIGENCE PLATFORM",
                style = MaterialTheme.typography.labelMedium,
                color = NexvueLuminousCyan
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Eye CV Studio", "Lens AI", "Lab Orders").forEach { tag ->
                    Surface(
                        color = ClinicalWhite.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(999.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            NexvueLuminousCyan.copy(alpha = 0.25f)
                        )
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = ClinicalWhite.copy(alpha = 0.9f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(22.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    NexvueLuminousCyan.copy(alpha = 0.22f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                colors = CardDefaults.cardColors(containerColor = ClinicalWhite)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = NexvueDeepNavy.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Restricted Professional Access",
                                    tint = NexvueDeepNavy,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Verified Professional Portal",
                                style = MaterialTheme.typography.titleLarge,
                                color = NexvueDeepNavy
                            )
                            Text(
                                text = "nexvuelenses.uk • Authorized Access",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexvueCyanAccent
                            )
                        }
                    }

                    Text(
                        text = "Exclusively for verified ophthalmologists, optometrists, eye specialists, optical labs, and authorized Nexvue distributors.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = androidx.compose.ui.graphics.Color(0xFF475569)
                    )

                    Surface(
                        color = androidx.compose.ui.graphics.Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = NexvueCyanAccent
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Google Workspace Identity + Admin Approval & Invite-Code Gating",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NexvueDeepNavy
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = ClinicalCrimsonContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ClinicalCrimson,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexvueDeepNavy,
                            contentColor = ClinicalWhite
                        )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ClinicalWhite,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Sign in with Google", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = onGuestSignIn,
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guest_sign_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            NexvueDeepNavy.copy(alpha = 0.25f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = NexvueDeepNavy
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Continue as Guest", style = MaterialTheme.typography.labelLarge)
                    }

                    Text(
                        text = "Guest mode opens the full clinical UI locally for review without cloud sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = androidx.compose.ui.graphics.Color(0xFF64748B)
                    )
                }
            }
        }
    }
}

@Composable
fun ProfessionalVerificationGateScreen(
    userEmail: String,
    existingProfile: ProfessionalProfile?,
    repository: NexvueRepository,
    onSignOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var fullName by remember(existingProfile) { mutableStateOf(existingProfile?.fullName ?: "") }
    var workplaceName by remember(existingProfile) { mutableStateOf(existingProfile?.workplaceName ?: "") }
    var workplaceCity by remember(existingProfile) { mutableStateOf(existingProfile?.workplaceCity ?: "") }
    var licenseNumber by remember(existingProfile) { mutableStateOf(existingProfile?.licenseNumber ?: "") }
    var distributorCode by remember(existingProfile) { mutableStateOf(existingProfile?.distributorCode ?: "") }
    var twoFactorEnabled by remember(existingProfile) { mutableStateOf(existingProfile?.twoFactorEnabled ?: false) }

    var inviteVerification by remember { mutableStateOf<DistributorInviteCode?>(null) }
    var inviteMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val status = existingProfile?.parsedStatus

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 580.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NEXVUE CREDENTIALING",
                        style = MaterialTheme.typography.labelMedium,
                        color = NexvueCyanAccent
                    )
                    Text(
                        text = if (existingProfile == null) "Professional Registration" else "Verification Status",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("gate_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }

            Spacer(Modifier.height(16.dp))

            if (existingProfile != null && status != AccountStatus.APPROVED) {
                val (bg, fg, icon, title, subtitle) = when (status) {
                    AccountStatus.SUSPENDED -> StatusBannerData(
                        ClinicalCrimsonContainer,
                        ClinicalCrimson,
                        Icons.Default.GppBad,
                        "Account Suspended",
                        "Your access has been suspended by a Nexvue administrator. Clinical modules and ordering are disabled."
                    )
                    AccountStatus.REJECTED -> StatusBannerData(
                        ClinicalCrimsonContainer,
                        ClinicalCrimson,
                        Icons.Default.GppBad,
                        "Verification Declined",
                        "Your credential submission was declined. Update your license or distributor invitation code below if needed."
                    )
                    else -> StatusBannerData(
                        ClinicalAmberContainer,
                        ClinicalAmber,
                        Icons.Default.HourglassTop,
                        "Pending Administrator Approval",
                        "Your credentials are registered for $userEmail. A Nexvue administrator must verify your workplace and approve access before clinical features unlock."
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = bg),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = fg, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = fg)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Verified Email: $userEmail",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name & Title (e.g. Dr. Elena Reed)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_full_name")
                    )

                    OutlinedTextField(
                        value = workplaceName,
                        onValueChange = { workplaceName = it },
                        label = { Text("Clinic / Hospital / Optical Practice Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_workplace")
                    )

                    OutlinedTextField(
                        value = workplaceCity,
                        onValueChange = { workplaceCity = it },
                        label = { Text("City & Country (e.g. Poole, UK)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = licenseNumber,
                        onValueChange = { licenseNumber = it },
                        label = { Text("Optical License / GOC / Registration ID") },
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = distributorCode,
                            onValueChange = {
                                distributorCode = it
                                inviteVerification = null
                                inviteMessage = null
                            },
                            label = { Text("Distributor Invitation Code (Optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = repository.verifyInviteCode(distributorCode)
                                    res.onSuccess { found ->
                                        inviteVerification = found
                                        inviteMessage = if (found != null) {
                                            "Verified code for ${found.distributorName} (${found.assignedRole})"
                                        } else {
                                            "Invitation code not found or inactive."
                                        }
                                    }.onFailure { err ->
                                        inviteMessage = err.localizedMessage ?: "Verification check failed."
                                    }
                                }
                            },
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("Verify")
                        }
                    }

                    if (inviteMessage != null) {
                        Surface(
                            color = if (inviteVerification != null) ClinicalEmeraldContainer else ClinicalAmberContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (inviteVerification != null) Icons.Default.CheckCircle else Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = if (inviteVerification != null) ClinicalEmerald else ClinicalAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = inviteMessage!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (inviteVerification != null) ClinicalEmerald else ClinicalAmber
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Two-Factor Verification Preference", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Require second-step confirmation before exporting clinical PDFs or submitting lab orders.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = twoFactorEnabled,
                            onCheckedChange = { twoFactorEnabled = it }
                        )
                    }

                    if (feedbackMessage != null) {
                        Surface(
                            color = if (isError) ClinicalCrimsonContainer else ClinicalEmeraldContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = feedbackMessage!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isError) ClinicalCrimson else ClinicalEmerald,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            isSubmitting = true
                            feedbackMessage = null
                            scope.launch {
                                val res = repository.registerOrUpdateProfile(
                                    fullName = fullName,
                                    workplaceName = workplaceName,
                                    workplaceCity = workplaceCity,
                                    licenseNumber = licenseNumber,
                                    distributorCode = distributorCode,
                                    twoFactorEnabled = twoFactorEnabled,
                                    requestedExisting = existingProfile
                                )
                                isSubmitting = false
                                res.onSuccess {
                                    isError = false
                                    feedbackMessage = "Credentials submitted securely. Awaiting administrator verification."
                                }.onFailure { err ->
                                    isError = true
                                    feedbackMessage = err.localizedMessage ?: "Failed to save credentials."
                                }
                            }
                        },
                        enabled = !isSubmitting && fullName.trim().length >= 2 && workplaceName.trim().length >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_credentials_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = ClinicalWhite, strokeWidth = 2.dp)
                        } else {
                            Text(
                                if (existingProfile == null) "Submit Credentials for Approval"
                                else "Update Verification Profile"
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class StatusBannerData(
    val bg: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String
)
