package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EyeMeasurementRecord
import com.example.model.PatientRecord
import com.example.model.ProfessionalProfile
import com.example.report.PdfReportGenerator
import com.example.ui.NexvueMainViewModel
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.ClinicalEmeraldContainer
import com.example.ui.theme.NexvueCyanAccent
import kotlinx.coroutines.launch

@Composable
fun PatientManagementScreen(
    viewModel: NexvueMainViewModel,
    profile: ProfessionalProfile,
    patients: List<PatientRecord>,
    measurements: List<EyeMeasurementRecord>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    val filtered = remember(patients, search) {
        if (search.isBlank()) patients
        else patients.filter {
            it.fullName.contains(search, ignoreCase = true) ||
                it.patientCode.contains(search, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("PATIENT MANAGEMENT", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
                    Text("Clinical Records & Rx", style = MaterialTheme.typography.headlineMedium)
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_patient_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Patient")
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Filter by Patient Name or ID Code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (feedback != null) {
            item {
                Text(feedback!!, style = MaterialTheme.typography.bodyMedium, color = ClinicalEmerald)
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        "No patient records found. Tap 'Add Patient' to create a consent-verified patient Rx record.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { patient ->
                val patientMeasurements = remember(measurements, patient) {
                    measurements.filter { it.patientId == patient.id || it.patientCode == patient.patientCode }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${patient.fullName} (${patient.ageYears} yrs)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("ID: ${patient.patientCode}", style = MaterialTheme.typography.labelMedium, color = NexvueCyanAccent)
                            }
                            if (patient.consentSigned) {
                                Surface(color = ClinicalEmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ClinicalEmerald, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Consent OK", style = MaterialTheme.typography.labelSmall, color = ClinicalEmerald)
                                    }
                                }
                            }
                        }

                        Text(
                            "OD: ${patient.odSphere} / ${patient.odCylinder} x ${patient.odAxis}° (Add ${patient.odAdd})\n" +
                                "OS: ${patient.osSphere} / ${patient.osCylinder} x ${patient.osAxis}° (Add ${patient.osAdd})",
                            style = MaterialTheme.typography.labelMedium
                        )

                        Text(
                            "Recorded Measurements: ${patientMeasurements.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        patientMeasurements.firstOrNull()?.let { latest ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    "Latest Scan: IPD ${latest.binocularIpdMm} mm (OD ${latest.rightMonoIpdMm} / OS ${latest.leftMonoIpdMm}) • Pupil ${latest.rightPupilDiameterMm}/${latest.leftPupilDiameterMm} mm • Conf ${latest.confidenceScore.toInt()}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val res = PdfReportGenerator.exportClinicalReportAndShare(
                                        context = context,
                                        clinician = profile,
                                        patient = patient,
                                        measurements = patientMeasurements
                                    )
                                    feedback = res.fold(
                                        onSuccess = { "Clinical PDF exported for ${patient.patientCode}." },
                                        onFailure = { "Export error: ${it.localizedMessage}" }
                                    )
                                },
                                modifier = Modifier.testTag("export_pdf_${patient.patientCode}")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export PDF Report")
                            }

                            IconButton(
                                onClick = {
                                    scope.launch {
                                        viewModel.deletePatient(patient.id)
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Patient", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPatientDialog(
            onDismiss = { showAddDialog = false },
            onSave = { patient ->
                scope.launch {
                    val res = viewModel.savePatient(patient)
                    res.onSuccess {
                        showAddDialog = false
                        feedback = "Patient ${patient.patientCode} saved."
                    }.onFailure { err ->
                        feedback = "Save error: ${err.localizedMessage}"
                    }
                }
            }
        )
    }
}

@Composable
private fun AddPatientDialog(
    onDismiss: () -> Unit,
    onSave: (PatientRecord) -> Unit
) {
    var patientCode by remember { mutableStateOf("NVX-PT-${(1000..9999).random()}") }
    var fullName by remember { mutableStateOf("") }
    var ageStr by remember { mutableStateOf("32") }
    var odSph by remember { mutableStateOf("-2.25") }
    var odCyl by remember { mutableStateOf("-0.75") }
    var odAxis by remember { mutableStateOf("180") }
    var osSph by remember { mutableStateOf("-2.00") }
    var osCyl by remember { mutableStateOf("-0.50") }
    var osAxis by remember { mutableStateOf("175") }
    var notes by remember { mutableStateOf("") }
    var consentSigned by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Patient Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(patientCode, { patientCode = it }, label = { Text("Patient ID Code") }, singleLine = true)
                OutlinedTextField(fullName, { fullName = it }, label = { Text("Patient Full Name") }, singleLine = true)
                OutlinedTextField(ageStr, { ageStr = it }, label = { Text("Age (Years)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(odSph, { odSph = it }, label = { Text("OD Sph") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(odCyl, { odCyl = it }, label = { Text("OD Cyl") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(odAxis, { odAxis = it }, label = { Text("OD Ax") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(osSph, { osSph = it }, label = { Text("OS Sph") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(osCyl, { osCyl = it }, label = { Text("OS Cyl") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(osAxis, { osAxis = it }, label = { Text("OS Ax") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Clinical Notes") })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = consentSigned, onCheckedChange = { consentSigned = it })
                    Text("Patient data privacy consent obtained", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        PatientRecord(
                            patientCode = patientCode.trim(),
                            fullName = fullName.trim(),
                            ageYears = (ageStr.toLongOrNull() ?: 30L).coerceIn(1L, 120L),
                            consentSigned = consentSigned,
                            odSphere = odSph.toDoubleOrNull() ?: 0.0,
                            odCylinder = odCyl.toDoubleOrNull() ?: 0.0,
                            odAxis = (odAxis.toLongOrNull() ?: 0L).coerceIn(0L, 180L),
                            osSphere = osSph.toDoubleOrNull() ?: 0.0,
                            osCylinder = osCyl.toDoubleOrNull() ?: 0.0,
                            osAxis = (osAxis.toLongOrNull() ?: 0L).coerceIn(0L, 180L),
                            notes = notes
                        )
                    )
                },
                enabled = fullName.trim().length >= 2 && patientCode.trim().length >= 3
            ) {
                Text("Save Patient")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
