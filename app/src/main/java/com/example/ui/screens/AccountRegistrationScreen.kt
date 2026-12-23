package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DefaultOperationalUnits
import com.example.data.RegistrationRequest
import com.example.data.RegistrationRequestStatus
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UiState
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy

private val JobTitlePresets = listOf(
    "Anggota SATPAM",
    "Danru",
    "Petugas Parkir",
    "Supir Ambulans",
    "Karu"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountRegistrationScreen(
    userEmail: String,
    userName: String,
    ownRequestState: UiState<RegistrationRequest?>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onSubmitRegistration: (fullName: String, jobTitle: String, unitId: String, unitName: String) -> Unit,
    onSignOut: () -> Unit
) {
    val presetUnits = remember { DefaultOperationalUnits.defaults() }
    val existingRequest = (ownRequestState as? UiState.Success)?.data

    var isEditingForm by rememberSaveable { mutableStateOf(false) }
    var fullNameInput by rememberSaveable { mutableStateOf(userName) }
    var jobTitleInput by rememberSaveable { mutableStateOf("") }
    var selectedUnitId by rememberSaveable { mutableStateOf(DefaultOperationalUnits.UNIT_SATPAM) }
    var hasInitializedFromRequest by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(existingRequest) {
        if (existingRequest != null && !hasInitializedFromRequest) {
            fullNameInput = existingRequest.fullName.ifBlank { userName }
            jobTitleInput = existingRequest.jobTitle
            selectedUnitId = existingRequest.requestedUnitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM }
            hasInitializedFromRequest = true
        }
    }

    fun resolveUnitName(unitId: String): String {
        if (unitId == UNIT_ALL_ACCESS) return "SEMUA UNIT"
        return presetUnits.firstOrNull { it.id == unitId }?.name
            ?: unitId.removePrefix("unit_").uppercase().ifBlank { "SATPAM" }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .testTag("account_registration_card")
            ) {
                when (ownRequestState) {
                    is UiState.Loading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Memeriksa status pendaftaran akun Google...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is UiState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = FireCrimson,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Gagal Memuat Status Pendaftaran",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = ownRequestState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onSignOut,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Keluar / Ganti Akun Google")
                            }
                        }
                    }

                    is UiState.Success -> {
                        val request = ownRequestState.data
                        val status = request?.parsedStatus
                        val shouldShowForm = request == null ||
                            status == RegistrationRequestStatus.APPROVED ||
                            isEditingForm

                        if (!shouldShowForm && status == RegistrationRequestStatus.PENDING) {
                            // --- WAITING FOR ADMIN CONFIRMATION ---
                            PendingReviewContent(
                                request = request,
                                onEditData = {
                                    fullNameInput = request.fullName
                                    jobTitleInput = request.jobTitle
                                    selectedUnitId = request.requestedUnitId
                                    isEditingForm = true
                                },
                                onSignOut = onSignOut
                            )
                        } else if (!shouldShowForm && status == RegistrationRequestStatus.REJECTED) {
                            // --- REJECTED BY ADMIN ---
                            RejectedRegistrationContent(
                                request = request,
                                onReapply = {
                                    fullNameInput = request.fullName.ifBlank { userName }
                                    jobTitleInput = request.jobTitle
                                    selectedUnitId = request.requestedUnitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM }
                                    isEditingForm = true
                                },
                                onSignOut = onSignOut
                            )
                        } else {
                            // --- REGISTRATION FORM ---
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(SecurityNavy.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Badge,
                                            contentDescription = null,
                                            tint = SecurityNavy,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pendaftaran Akun Petugas",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Akun Google Anda belum terdaftar. Lengkapi data berikut untuk tinjauan Admin.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                HorizontalDivider()

                                // Email Google (Read-only verified from Google Sign-In)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MedicalTeal.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, MedicalTeal.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Email,
                                            contentDescription = null,
                                            tint = MedicalTeal,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Email Google Terverifikasi",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MedicalTeal,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = userEmail,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Terverifikasi",
                                            tint = MedicalTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Nama Lengkap
                                OutlinedTextField(
                                    value = fullNameInput,
                                    onValueChange = { fullNameInput = it },
                                    label = { Text("Nama Lengkap *") },
                                    placeholder = { Text("Masukkan nama lengkap sesuai KTA/identitas") },
                                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("registration_name_input")
                                )

                                // Jabatan
                                OutlinedTextField(
                                    value = jobTitleInput,
                                    onValueChange = { jobTitleInput = it },
                                    label = { Text("Jabatan *") },
                                    placeholder = { Text("cth: Anggota SATPAM, Danru, Petugas Parkir") },
                                    leadingIcon = { Icon(Icons.Filled.VerifiedUser, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("registration_job_input")
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    JobTitlePresets.forEach { preset ->
                                        FilterChip(
                                            selected = jobTitleInput.equals(preset, ignoreCase = true),
                                            onClick = { jobTitleInput = preset },
                                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                // Unit Selection
                                Text(
                                    text = "Pilih Unit Operasional *",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    presetUnits.forEach { unit ->
                                        val (icon, _) = remember(unit.name) { unitVisualStyle(unit.name) }
                                        FilterChip(
                                            selected = selectedUnitId == unit.id,
                                            onClick = { selectedUnitId = unit.id },
                                            leadingIcon = {
                                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text(unit.name) },
                                            modifier = Modifier.testTag("registration_unit_chip_${unit.id}")
                                        )
                                    }
                                    FilterChip(
                                        selected = selectedUnitId == UNIT_ALL_ACCESS,
                                        onClick = { selectedUnitId = UNIT_ALL_ACCESS },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("SEMUA UNIT") },
                                        modifier = Modifier.testTag("registration_unit_chip_all")
                                    )
                                }

                                val canSubmit = fullNameInput.trim().length >= 2 &&
                                    jobTitleInput.trim().length >= 2 &&
                                    !isBusy

                                Button(
                                    onClick = {
                                        isEditingForm = false
                                        onSubmitRegistration(
                                            fullNameInput.trim(),
                                            jobTitleInput.trim(),
                                            selectedUnitId,
                                            resolveUnitName(selectedUnitId)
                                        )
                                    },
                                    enabled = canSubmit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("registration_submit_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Mengirim Pendaftaran...")
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Kirim Pendaftaran")
                                    }
                                }

                                if (isEditingForm && request?.parsedStatus == RegistrationRequestStatus.PENDING) {
                                    TextButton(
                                        onClick = { isEditingForm = false },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Kembali ke Status Tinjauan")
                                    }
                                }

                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("registration_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Keluar / Ganti Akun Google")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingReviewContent(
    request: RegistrationRequest,
    onEditData: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .testTag("registration_waiting_view"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(PatrolAmber.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.HourglassTop,
                contentDescription = null,
                tint = PatrolAmber,
                modifier = Modifier.size(38.dp)
            )
        }

        Text(
            text = "Mohon Menunggu,\nData Sedang Ditinjau",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PatrolAmber.copy(alpha = 0.14f)
        ) {
            Text(
                text = "Menunggu Konfirmasi Admin ($SUPER_ADMIN_EMAIL)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF92400E),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RegistrationSummaryRow("Email Google", request.email)
                RegistrationSummaryRow("Nama Lengkap", request.fullName)
                RegistrationSummaryRow("Jabatan", request.jobTitle)
                RegistrationSummaryRow("Unit Diminta", request.requestedUnitName)
            }
        }

        Text(
            text = "Data pendaftaran Anda telah tersimpan. Aplikasi akan terbuka otomatis segera setelah Admin Utama mengonfirmasi akun Google Anda.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        OutlinedButton(
            onClick = onEditData,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("registration_edit_pending_button")
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ubah Data Pendaftaran")
        }

        Button(
            onClick = onSignOut,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pending_sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Keluar / Ganti Akun Google")
        }
    }
}

@Composable
private fun RejectedRegistrationContent(
    request: RegistrationRequest,
    onReapply: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(FireCrimson.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = FireCrimson,
                modifier = Modifier.size(36.dp)
            )
        }

        Text(
            text = "Pendaftaran Perlu Diperbaiki",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        if (request.reviewNote.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = FireCrimson.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, FireCrimson.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Catatan Admin: ${request.reviewNote}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FireCrimson,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        Button(
            onClick = onReapply,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Perbaiki & Kirim Ulang Pendaftaran")
        }

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Keluar / Ganti Akun Google")
        }
    }
}

@Composable
private fun RegistrationSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value.ifBlank { "-" },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End
        )
    }
}
