package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AccountStatus
import com.example.model.AuditLogEntry
import com.example.model.DistributorInviteCode
import com.example.model.LensOrder
import com.example.model.OrderStatus
import com.example.model.ProfessionalProfile
import com.example.model.ProfessionalRole
import com.example.ui.NexvueMainViewModel
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.ClinicalCrimson
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.NexvueCyanAccent
import kotlinx.coroutines.launch

@Composable
fun AdminDistributorPortalScreen(
    viewModel: NexvueMainViewModel,
    currentProfile: ProfessionalProfile,
    allProfiles: List<ProfessionalProfile>,
    inviteCodes: List<DistributorInviteCode>,
    orders: List<LensOrder>,
    auditLogs: List<AuditLogEntry>
) {
    val scope = rememberCoroutineScope()
    val isAdmin = currentProfile.parsedRole == ProfessionalRole.ADMIN
    var newInviteCode by remember { mutableStateOf("NVX-DIST-${(100..999).random()}") }
    var newDistName by remember { mutableStateOf("") }
    var newAssignedRole by remember { mutableStateOf(ProfessionalRole.OPTOMETRIST) }
    var adminFeedback by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("ADMINISTRATION & DISTRIBUTOR CONSOLE", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
            Text(
                if (isAdmin) "Global Governance, Approvals & Audit" else "Authorized Distributor Fulfillment",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        if (adminFeedback != null) {
            item {
                Text(adminFeedback!!, color = ClinicalEmerald, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (isAdmin) {
            // Seed Official Catalog Button
            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sync Verified Nexvue Catalog", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Initialize official Nexvue SKUs in Firestore /products.", style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = viewModel.seedCatalog()
                                    adminFeedback = res.fold(
                                        onSuccess = { "Verified Nexvue catalog synced to Firestore." },
                                        onFailure = { "Catalog sync failed: ${it.localizedMessage}" }
                                    )
                                }
                            }
                        ) {
                            Text("Sync")
                        }
                    }
                }
            }

            // Distributor Invitation Codes
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Issue Distributor Invitation Code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(newInviteCode, { newInviteCode = it }, label = { Text("Invite Code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(newDistName, { newDistName = it }, label = { Text("Distributor / Practice Group Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(ProfessionalRole.OPTOMETRIST, ProfessionalRole.OPHTHALMOLOGIST, ProfessionalRole.DISTRIBUTOR).forEach { r ->
                                FilterChip(
                                    selected = newAssignedRole == r,
                                    onClick = { newAssignedRole = r },
                                    label = { Text(r.displayName.take(14)) }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = viewModel.createInviteCode(newInviteCode, newDistName, newAssignedRole)
                                    adminFeedback = res.fold(
                                        onSuccess = { "Invite code $newInviteCode issued." },
                                        onFailure = { "Error: ${it.localizedMessage}" }
                                    )
                                }
                            },
                            enabled = newInviteCode.length >= 4 && newDistName.length >= 2,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create Invite Code")
                        }

                        if (inviteCodes.isNotEmpty()) {
                            Text("Active Invite Codes (${inviteCodes.size}):", style = MaterialTheme.typography.labelLarge)
                            inviteCodes.take(5).forEach { c ->
                                Text("• ${c.code} — ${c.distributorName} (${c.assignedRole})", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Professional Accounts Management
            item {
                Text("Professional Account Approvals (${allProfiles.size})", style = MaterialTheme.typography.titleLarge)
            }

            items(allProfiles, key = { it.userId }) { user ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${user.email} • ${user.workplaceName}", style = MaterialTheme.typography.bodyMedium)
                                Text("License: ${user.licenseNumber.ifBlank { "None" }} • Invite: ${user.distributorCode.ifBlank { "None" }}", style = MaterialTheme.typography.labelSmall)
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "${user.parsedRole.name}\n${user.parsedStatus.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (user.parsedStatus) {
                                        AccountStatus.APPROVED -> ClinicalEmerald
                                        AccountStatus.PENDING -> ClinicalAmber
                                        else -> ClinicalCrimson
                                    },
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        if (user.userId != currentProfile.userId) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            viewModel.updateAccountAccess(user.userId, ProfessionalRole.OPTOMETRIST, AccountStatus.APPROVED)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Approve Clinician")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.updateAccountAccess(user.userId, ProfessionalRole.DISTRIBUTOR, AccountStatus.APPROVED)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Approve Dist")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.updateAccountAccess(user.userId, user.parsedRole, AccountStatus.SUSPENDED)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Suspend")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.updateAccountAccess(user.userId, user.parsedRole, AccountStatus.REJECTED)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reject")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Order Fulfillment Queue
        item {
            Text("Order Fulfillment Queue (${orders.size})", style = MaterialTheme.typography.titleLarge)
        }

        items(orders.take(10), key = { it.id }) { order ->
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${order.productName} (${order.selectedIndex}) • ${order.parsedStatus.displayName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Clinician: ${order.clinicianName} • Patient: ${order.patientCode}", style = MaterialTheme.typography.bodyMedium)
                    val next = when (order.parsedStatus) {
                        OrderStatus.PENDING -> OrderStatus.PROCESSING
                        OrderStatus.PROCESSING -> OrderStatus.COMPLETED
                        OrderStatus.COMPLETED -> OrderStatus.DELIVERED
                        else -> null
                    }
                    if (next != null) {
                        Button(
                            onClick = {
                                scope.launch {
                                    viewModel.updateOrderStatus(order.id, next, "Processed via Admin/Distributor Console")
                                }
                            }
                        ) {
                            Text("Mark ${next.displayName}")
                        }
                    }
                }
            }
        }

        // Security & Compliance Audit Logs
        item {
            Text("Security & Clinical Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleLarge)
        }

        items(auditLogs.take(15)) { log ->
            Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${log.action} • ${log.resourceType}", style = MaterialTheme.typography.labelLarge)
                        Text(log.details, style = MaterialTheme.typography.bodyMedium)
                        Text(log.actorEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
