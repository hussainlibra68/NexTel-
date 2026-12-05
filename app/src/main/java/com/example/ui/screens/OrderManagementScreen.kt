package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.LensOrder
import com.example.model.NexvueProduct
import com.example.model.OrderStatus
import com.example.model.PatientRecord
import com.example.model.ProfessionalProfile
import com.example.model.ProfessionalRole
import com.example.ui.NexvueMainViewModel
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.ClinicalAmberContainer
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.ClinicalEmeraldContainer
import com.example.ui.theme.NexvueCyanAccent
import kotlinx.coroutines.launch

@Composable
fun OrderManagementScreen(
    viewModel: NexvueMainViewModel,
    profile: ProfessionalProfile,
    products: List<NexvueProduct>,
    patients: List<PatientRecord>,
    orders: List<LensOrder>,
    draftSku: String,
    draftRightPd: Double,
    draftLeftPd: Double,
    draftFittingHeight: Double,
    draftFrameDims: String
) {
    val scope = rememberCoroutineScope()
    var selectedProduct by remember(products, draftSku) {
        mutableStateOf(products.firstOrNull { it.sku == draftSku } ?: products.first())
    }
    var selectedIndex by remember(selectedProduct) {
        mutableStateOf(selectedProduct.indices.firstOrNull() ?: "1.56")
    }
    var patientCode by remember(patients) {
        mutableStateOf(patients.firstOrNull()?.patientCode ?: "NVX-PT-101")
    }
    var odRx by remember(patients) {
        val p = patients.firstOrNull()
        mutableStateOf(
            if (p != null) "${p.odSphere} / ${p.odCylinder} x ${p.odAxis}°" else "-2.25 / -0.75 x 180°"
        )
    }
    var osRx by remember(patients) {
        val p = patients.firstOrNull()
        mutableStateOf(
            if (p != null) "${p.osSphere} / ${p.osCylinder} x ${p.osAxis}°" else "-2.00 / -0.50 x 175°"
        )
    }
    var distributorId by remember { mutableStateOf(profile.distributorCode.ifBlank { "nexvue_uk_hub" }) }
    var frameDims by remember(draftFrameDims) { mutableStateOf(draftFrameDims) }
    var rightPdStr by remember(draftRightPd) { mutableStateOf(draftRightPd.toString()) }
    var leftPdStr by remember(draftLeftPd) { mutableStateOf(draftLeftPd.toString()) }
    var fitHeightStr by remember(draftFittingHeight) { mutableStateOf(draftFittingHeight.toString()) }
    var orderNote by remember { mutableStateOf("") }
    var submitFeedback by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("DIGITAL LENS ORDERING", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
            Text("Nexvue Lab Order & Tracking", style = MaterialTheme.typography.headlineMedium)
        }

        // Order Builder Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Select Nexvue Lens & Index", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(products, key = { it.sku }) { p ->
                            FilterChip(
                                selected = selectedProduct.sku == p.sku,
                                onClick = {
                                    selectedProduct = p
                                    selectedIndex = p.indices.firstOrNull() ?: "1.56"
                                },
                                label = { Text(p.name.removePrefix("NexVue ")) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectedProduct.indices) { idx ->
                            FilterChip(
                                selected = selectedIndex == idx,
                                onClick = { selectedIndex = idx },
                                label = { Text("Index $idx") }
                            )
                        }
                    }

                    Text("2. Prescription & Fitting Parameters", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(patientCode, { patientCode = it }, label = { Text("Patient Reference Code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(odRx, { odRx = it }, label = { Text("OD Rx") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(osRx, { osRx = it }, label = { Text("OS Rx") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(rightPdStr, { rightPdStr = it }, label = { Text("OD PD mm") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(leftPdStr, { leftPdStr = it }, label = { Text("OS PD mm") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(fitHeightStr, { fitHeightStr = it }, label = { Text("Fit Ht mm") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(frameDims, { frameDims = it }, label = { Text("Frame Boxing Dimensions") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(distributorId, { distributorId = it }, label = { Text("Authorized Distributor ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(orderNote, { orderNote = it }, label = { Text("Lab Surfacing Note (Optional)") }, modifier = Modifier.fillMaxWidth())

                    if (submitFeedback != null) {
                        Text(submitFeedback!!, style = MaterialTheme.typography.bodyMedium, color = ClinicalEmerald)
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val order = LensOrder(
                                    clinicianName = profile.fullName.ifBlank { profile.email }.take(80),
                                    distributorId = distributorId.trim().ifBlank { "nexvue_uk_hub" },
                                    patientCode = patientCode.trim().ifBlank { "NVX-PT-001" },
                                    productSku = selectedProduct.sku,
                                    productName = selectedProduct.name,
                                    selectedIndex = selectedIndex,
                                    coating = selectedProduct.coatings,
                                    odRxSummary = odRx.trim().ifBlank { "0.00 DS" },
                                    osRxSummary = osRx.trim().ifBlank { "0.00 DS" },
                                    rightMonoPdMm = rightPdStr.toDoubleOrNull() ?: 31.5,
                                    leftMonoPdMm = leftPdStr.toDoubleOrNull() ?: 31.5,
                                    fittingHeightMm = fitHeightStr.toDoubleOrNull() ?: 18.5,
                                    frameDimensions = frameDims.trim().ifBlank { "52-18-140" },
                                    trackingNote = orderNote.trim().ifBlank { "Submitted to distributor queue" }
                                )
                                val res = viewModel.submitOrder(order)
                                submitFeedback = res.fold(
                                    onSuccess = { id -> "Order $id transmitted to Nexvue order pipeline." },
                                    onFailure = { err -> "Order failed: ${err.localizedMessage}" }
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_lens_order_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Submit Digital Lens Order")
                    }
                }
            }
        }

        item {
            Text("Live Order Tracking", style = MaterialTheme.typography.titleLarge)
        }

        if (orders.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalShipping, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("No digital lens orders submitted yet.")
                    }
                }
            }
        } else {
            items(orders, key = { it.id }) { order ->
                val statusColor = when (order.parsedStatus) {
                    OrderStatus.COMPLETED, OrderStatus.DELIVERED -> ClinicalEmerald
                    OrderStatus.PROCESSING -> NexvueCyanAccent
                    else -> ClinicalAmber
                }
                val statusBg = when (order.parsedStatus) {
                    OrderStatus.COMPLETED, OrderStatus.DELIVERED -> ClinicalEmeraldContainer
                    else -> ClinicalAmberContainer
                }

                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${order.productName} (${order.selectedIndex})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Surface(color = statusBg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    order.parsedStatus.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text("Patient ${order.patientCode} • Frame ${order.frameDimensions} • PD ${order.rightMonoPdMm}/${order.leftMonoPdMm} mm", style = MaterialTheme.typography.labelMedium)
                        Text("OD: ${order.odRxSummary} | OS: ${order.osRxSummary}", style = MaterialTheme.typography.bodyMedium)
                        if (order.trackingNote.isNotBlank()) {
                            Text("Tracking: ${order.trackingNote}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        // Distributor / Admin progression buttons
                        if (profile.parsedRole == ProfessionalRole.ADMIN || profile.parsedRole == ProfessionalRole.DISTRIBUTOR) {
                            val nextStatus = when (order.parsedStatus) {
                                OrderStatus.PENDING -> OrderStatus.PROCESSING
                                OrderStatus.PROCESSING -> OrderStatus.COMPLETED
                                OrderStatus.COMPLETED -> OrderStatus.DELIVERED
                                else -> null
                            }
                            if (nextStatus != null) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.updateOrderStatus(order.id, nextStatus, "Updated to ${nextStatus.displayName}")
                                        }
                                    }
                                ) {
                                    Text("Advance to ${nextStatus.displayName}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
