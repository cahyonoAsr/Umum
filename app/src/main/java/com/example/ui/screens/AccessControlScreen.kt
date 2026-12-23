package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AuthorizedController
import com.example.data.DefaultOperationalUnits
import com.example.data.OperationalUnit
import com.example.data.RegistrationRequest
import com.example.data.RegistrationRequestStatus
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UiState
import com.example.ui.responsive.AdaptiveContainer
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccessControlScreen(
    controllersState: UiState<List<AuthorizedController>>,
    registrationRequestsState: UiState<List<RegistrationRequest>> = UiState.Success(emptyList()),
    units: List<OperationalUnit>,
    isBusy: Boolean,
    listState: LazyListState = rememberLazyListState(),
    topOverlayPadding: Dp = 12.dp,
    onGrantAccess: (email: String, name: String, unitId: String, unitLabel: String, canEdit: Boolean) -> Unit,
    onUpdateUnit: (controller: AuthorizedController, unitId: String, unitLabel: String) -> Unit,
    onToggleAccess: (AuthorizedController, Boolean) -> Unit,
    onRevokeAccess: (AuthorizedController) -> Unit,
    onApproveRegistration: (RegistrationRequest, finalUnitId: String, finalUnitName: String, canEdit: Boolean) -> Unit = { _, _, _, _ -> },
    onRejectRegistration: (RegistrationRequest, reason: String) -> Unit = { _, _ -> }
) {
    val availableUnits = remember(units) {
        units.ifEmpty { DefaultOperationalUnits.defaults() }
    }
    var emailInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var selectedUnitId by remember { mutableStateOf(availableUnits.first().id) }
    var grantCanEdit by remember { mutableStateOf(false) }

    var editingUnitTarget by remember { mutableStateOf<AuthorizedController?>(null) }
    var revokingTarget by remember { mutableStateOf<AuthorizedController?>(null) }
    var rejectingRequestTarget by remember { mutableStateOf<RegistrationRequest?>(null) }

    val pendingRequests = remember(registrationRequestsState) {
        (registrationRequestsState as? UiState.Success)?.data
            ?.filter { it.parsedStatus == RegistrationRequestStatus.PENDING }
            .orEmpty()
    }

    LaunchedEffect(availableUnits) {
        if (selectedUnitId != UNIT_ALL_ACCESS && availableUnits.none { it.id == selectedUnitId }) {
            selectedUnitId = availableUnits.first().id
        }
    }

    fun resolveUnitLabel(unitId: String): String {
        if (unitId == UNIT_ALL_ACCESS) return "SEMUA UNIT"
        return availableUnits.firstOrNull { it.id == unitId }?.name
            ?: DefaultOperationalUnits.defaults().firstOrNull { it.id == unitId }?.name
            ?: unitId.removePrefix("unit_").uppercase()
    }

    AdaptiveContainer { metrics ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = topOverlayPadding,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(metrics.cardSpacing)
        ) {
        // Super Admin Exclusive Header Card
        item(key = "super_admin_banner", contentType = "super_admin_banner") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SecurityNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MedicalTeal.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = Color(0xFF5EEAD4),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Izin Akses Google & Unit",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Eksklusif: $SUPER_ADMIN_EMAIL",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF5EEAD4)
                            )
                        }
                    }
                    Text(
                        text = "Daftarkan akun Google petugas beserta Unit-nya (SATPAM, PARKIR, SUPIR, dll.). Setiap akun Google hanya bisa melihat aturan & SOP unitnya sendiri dan tidak bisa melihat aturan unit lain.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        if (pendingRequests.isNotEmpty()) {
            item(key = "pending_registrations_header", contentType = "pending_header") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PatrolAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, PatrolAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = null,
                            tint = PatrolAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Permintaan Pendaftaran Menunggu Konfirmasi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                            Text(
                                text = "${pendingRequests.size} akun Google baru menunggu persetujuan Anda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(
                items = pendingRequests,
                key = { "reg_${it.id}" },
                contentType = { "registration_request_card" }
            ) { req ->
                var chosenUnitId by remember(req.id, req.requestedUnitId) {
                    mutableStateOf(
                        req.requestedUnitId.takeIf { id ->
                            id == UNIT_ALL_ACCESS || availableUnits.any { it.id == id }
                        } ?: availableUnits.first().id
                    )
                }
                var grantEdit by remember(req.id) { mutableStateOf(false) }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, PatrolAmber.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .testTag("pending_registration_card_${req.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(PatrolAmber.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonAdd,
                                    contentDescription = null,
                                    tint = PatrolAmber
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = req.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = req.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Jabatan: ${req.jobTitle} • Unit diminta: ${req.requestedUnitName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "Unit Akses yang Diberikan:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            availableUnits.forEach { unit ->
                                FilterChip(
                                    selected = chosenUnitId == unit.id,
                                    onClick = { chosenUnitId = unit.id },
                                    label = { Text(unit.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            FilterChip(
                                selected = chosenUnitId == UNIT_ALL_ACCESS,
                                onClick = { chosenUnitId = UNIT_ALL_ACCESS },
                                label = { Text("SEMUA UNIT", style = MaterialTheme.typography.labelSmall) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (grantEdit) "Izinkan Edit Data SOP/Zona" else "Mode Lihat & Kirim Laporan Kejadian",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = grantEdit,
                                onCheckedChange = { grantEdit = it }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { rejectingRequestTarget = req },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = FireCrimson),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reject_registration_${req.id}")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tolak")
                            }

                            Button(
                                onClick = {
                                    onApproveRegistration(
                                        req,
                                        chosenUnitId,
                                        resolveUnitLabel(chosenUnitId),
                                        grantEdit
                                    )
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("approve_registration_${req.id}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Konfirmasi")
                            }
                        }
                    }
                }
            }
        }

        // Grant Access Form Card (Account + Unit + Optional Remote Edit)
        item(key = "grant_form", contentType = "grant_form") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Daftarkan Akun Google & Pilih Unit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Alamat Email Google (cth: petugas.parkir@gmail.com)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_email_input")
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Nama Petugas / Jabatan (cth: Budi - Parkir Shift 1)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_name_input")
                    )

                    Text(
                        text = "Pilih Unit Akses (Hanya melihat SOP unit terpilih):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableUnits, key = { it.id }) { unit ->
                            val (icon, _) = remember(unit.name) { unitVisualStyle(unit.name) }
                            FilterChip(
                                selected = selectedUnitId == unit.id,
                                onClick = { selectedUnitId = unit.id },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(unit.name) },
                                modifier = Modifier.testTag("grant_unit_chip_${unit.id}")
                            )
                        }
                        item(key = "unit_all_chip") {
                            FilterChip(
                                selected = selectedUnitId == UNIT_ALL_ACCESS,
                                onClick = { selectedUnitId = UNIT_ALL_ACCESS },
                                leadingIcon = {
                                    Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("SEMUA UNIT") },
                                modifier = Modifier.testTag("grant_unit_chip_all")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Izinkan Edit / Kontrol Jarak Jauh",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (grantCanEdit) {
                                        "Akun ini dapat menambah, mengubah & menghapus data."
                                    } else {
                                        "Mode Lihat Saja: hanya membaca SOP & aturan unitnya."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = grantCanEdit,
                                onCheckedChange = { grantCanEdit = it },
                                modifier = Modifier.testTag("grant_can_edit_switch")
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cleanEmail = emailInput.trim().lowercase()
                            val cleanName = nameInput.trim()
                            if (cleanEmail.contains("@")) {
                                onGrantAccess(
                                    cleanEmail,
                                    cleanName,
                                    selectedUnitId,
                                    resolveUnitLabel(selectedUnitId),
                                    grantCanEdit
                                )
                                emailInput = ""
                                nameInput = ""
                                grantCanEdit = false
                            }
                        },
                        enabled = emailInput.trim().contains("@") && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_access_submit_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Daftarkan Akun ke Unit ${resolveUnitLabel(selectedUnitId)}")
                    }
                }
            }
        }

        // List Header
        item(key = "list_header", contentType = "list_header") {
            Text(
                text = "Daftar Akun Google Terdaftar & Unitnya",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        when (controllersState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = controllersState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val list = controllersState.data
                if (list.isEmpty()) {
                    item(key = "no_controllers", contentType = "empty_controllers") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = MedicalTeal,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Belum Ada Akun Petugas Terdaftar",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tambahkan email Google petugas beserta unitnya (SATPAM, PARKIR, atau SUPIR) agar mereka bisa login dan melihat SOP unitnya masing-masing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = list,
                        key = { it.id },
                        contentType = { "controller_card" }
                    ) { controller ->
                        val unitLabel = resolveUnitLabel(controller.unitId)
                        val (unitIcon, unitAccent) = remember(unitLabel) { unitVisualStyle(unitLabel) }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(unitAccent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (controller.canEdit) Icons.Filled.VerifiedUser else unitIcon,
                                            contentDescription = null,
                                            tint = unitAccent
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = controller.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = controller.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { revokingTarget = controller }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Cabut izin",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = unitAccent.copy(alpha = 0.14f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = unitIcon,
                                                    contentDescription = null,
                                                    tint = unitAccent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (controller.unitId == UNIT_ALL_ACCESS) {
                                                        "SEMUA UNIT"
                                                    } else {
                                                        "UNIT $unitLabel"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = unitAccent
                                                )
                                            }
                                        }

                                        TextButton(
                                            onClick = { editingUnitTarget = controller },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("change_unit_${controller.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.SwapHoriz,
                                                contentDescription = "Ganti Unit",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Ganti Unit", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (controller.canEdit) "Edit: AKTIF" else "Lihat Saja",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (controller.canEdit) MedicalTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Switch(
                                            checked = controller.canEdit,
                                            onCheckedChange = { checked -> onToggleAccess(controller, checked) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    editingUnitTarget?.let { target ->
        var pickedUnitId by remember(target.id) { mutableStateOf(target.unitId) }
        AlertDialog(
            onDismissRequest = { editingUnitTarget = null },
            title = { Text("Ubah Unit untuk ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pilih unit akses untuk ${target.email}. Akun ini hanya akan melihat SOP & aturan dari unit terpilih.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    availableUnits.forEach { unit ->
                        FilterChip(
                            selected = pickedUnitId == unit.id,
                            onClick = { pickedUnitId = unit.id },
                            label = { Text("UNIT ${unit.name}") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FilterChip(
                        selected = pickedUnitId == UNIT_ALL_ACCESS,
                        onClick = { pickedUnitId = UNIT_ALL_ACCESS },
                        label = { Text("SEMUA UNIT (Pengawas / Admin)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editingUnitTarget = null
                        onUpdateUnit(target, pickedUnitId, resolveUnitLabel(pickedUnitId))
                    }
                ) {
                    Text("Simpan Unit")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingUnitTarget = null }) {
                    Text("Batal")
                }
            }
        )
    }

    revokingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { revokingTarget = null },
            title = { Text("Cabut Izin Akses?") },
            text = {
                Text(
                    "Akun ${target.email} akan dicabut dari daftar unit sehingga tidak lagi dapat mengakses SOP & aturan RSMPP hingga didaftarkan kembali."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        revokingTarget = null
                        onRevokeAccess(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Cabut Izin") }
            },
            dismissButton = {
                TextButton(onClick = { revokingTarget = null }) { Text("Batal") }
            }
        )
    }

    rejectingRequestTarget?.let { target ->
        var rejectReason by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectingRequestTarget = null },
            title = { Text("Tolak Pendaftaran ${target.fullName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Akun ${target.email} akan menerima pemberitahuan penolakan dan diminta memperbaiki datanya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it.take(300) },
                        label = { Text("Catatan / Alasan Penolakan (Opsional)") },
                        placeholder = { Text("cth: Silakan pilih unit yang sesuai tugas Anda.") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        rejectingRequestTarget = null
                        onRejectRegistration(
                            target,
                            rejectReason.trim().ifBlank { "Data belum sesuai verifikasi Admin." }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Tolak Pendaftaran")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingRequestTarget = null }) {
                    Text("Batal")
                }
            }
        )
    }
}
