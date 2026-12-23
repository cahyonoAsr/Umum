package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.IncidentTemplate
import com.example.data.RichBulletStyle
import com.example.data.SecurityArchiveStatus
import com.example.data.UiState
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.SecurityNavy
import com.example.util.MediaHelper

private data class QuickBodySkeleton(
    val label: String,
    val body: String
)

private val AdminTemplateBodySkeletons = listOf(
    QuickBodySkeleton(
        label = "Format Standar Kejadian",
        body = "1. Situasi Awal:\n\n2. Kronologi Lengkap:\n\n3. Pihak / Pasien / Tamu Terlibat:\n\n4. Tindakan Pengamanan SATPAM:\n\n5. Hasil & Tindak Lanjut:"
    ),
    QuickBodySkeleton(
        label = "Format Kehilangan",
        body = "1. Identitas Pelapor / Pemilik Barang:\n- Nama:\n- No. HP:\n\n2. Rincian Barang Hilang:\n\n3. Perkiraan Waktu & Lokasi Terakhir:\n\n4. Hasil Pemeriksaan CCTV & Penyisiran Area:\n\n5. Status Akhir:"
    ),
    QuickBodySkeleton(
        label = "Format Parkir / Kendaraan",
        body = "1. Jenis & Nomor Polisi Kendaraan:\n\n2. Area / Slot Parkir:\n\n3. Kronologi Kejadian:\n\n4. Identitas Pengemudi / Pemilik:\n\n5. Penanganan di Lapangan:"
    ),
    QuickBodySkeleton(
        label = "Format Darurat / Keamanan IGD",
        body = "1. Jenis Gangguan / Kondisi Darurat:\n\n2. Lokasi Ruangan / Zona:\n\n3. Kronologi Singkat:\n\n4. Koordinasi (Dokter Jaga / Perawat / Danru / Kepolisian):\n\n5. Kondisi Terakhir Area:"
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncidentTemplateManagerDialog(
    templatesState: UiState<List<IncidentTemplate>>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddTemplate: (IncidentTemplate) -> Unit,
    onUpdateTemplate: (IncidentTemplate) -> Unit,
    onDeleteTemplate: (IncidentTemplate) -> Unit
) {
    var editingTemplate by remember { mutableStateOf<IncidentTemplate?>(null) }
    var showCreateEditor by remember { mutableStateOf(false) }
    var deletingTemplate by remember { mutableStateOf<IncidentTemplate?>(null) }

    val templates = (templatesState as? UiState.Success)?.data.orEmpty()

    BackHandler {
        if (deletingTemplate != null) {
            deletingTemplate = null
        } else if (showCreateEditor || editingTemplate != null) {
            showCreateEditor = false
            editingTemplate = null
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("incident_template_manager_dialog")
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Surface(
                    color = SecurityNavy,
                    contentColor = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("template_manager_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Templet Laporan Kejadian",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Format resmi untuk semua pelapor RSMPP",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { showCreateEditor = true },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MedicalTeal,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("template_manager_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        item(key = "tpl_mgr_info") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Setiap templet berstatus Aktif langsung tampil di form Kirim Laporan Kejadian milik seluruh akun terdaftar agar pelapor mengisi judul, lokasi, status, dan kronologi sesuai standar Admin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        when (templatesState) {
                            is UiState.Loading -> {
                                item(key = "tpl_mgr_loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }

                            is UiState.Error -> {
                                item(key = "tpl_mgr_error") {
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = templatesState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            }

                            is UiState.Success -> {
                                if (templates.isEmpty()) {
                                    item(key = "tpl_mgr_empty") {
                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Article,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(44.dp)
                                                )
                                                Text(
                                                    text = "Belum Ada Templet Laporan",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Buat templet laporan kejadian (mis. Kehilangan, Insiden Parkir, Gangguan IGD) agar pengguna tinggal memilih dan melengkapi laporan sesuai format Anda.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Button(
                                                    onClick = { showCreateEditor = true },
                                                    colors = ButtonDefaults.buttonColors(containerColor = SecurityNavy),
                                                    modifier = Modifier.testTag("template_manager_empty_create")
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Buat Templet Pertama")
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    items(templates, key = { it.id }) { tpl ->
                                        val statusColor = archiveStatusColor(tpl.parsedDefaultStatus)
                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("incident_template_card_${tpl.id}")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = tpl.templateName,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (tpl.category.isNotBlank()) {
                                                            Text(
                                                                text = "Kategori: ${tpl.category}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Switch(
                                                        checked = tpl.active,
                                                        onCheckedChange = { checked ->
                                                            onUpdateTemplate(tpl.copy(active = checked))
                                                        },
                                                        enabled = !isBusy
                                                    )
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (tpl.active) MedicalTeal.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                                                    ) {
                                                        Text(
                                                            text = if (tpl.active) "Aktif untuk Pengguna" else "Nonaktif (Disembunyikan)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (tpl.active) MedicalTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = statusColor.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = "Status: ${tpl.parsedDefaultStatus.label}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = statusColor,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }

                                                if (tpl.defaultTitle.isNotBlank() || tpl.defaultLocation.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            if (tpl.defaultTitle.isNotBlank()) {
                                                                Text(
                                                                    text = "Saran Judul: ${tpl.defaultTitle}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Medium
                                                                )
                                                            }
                                                            if (tpl.defaultLocation.isNotBlank()) {
                                                                Text(
                                                                    text = "Saran Lokasi: ${tpl.defaultLocation}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                Text(
                                                    text = tpl.plainBodyTemplate,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                                    maxLines = 4,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                HorizontalDivider()

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { editingTemplate = tpl },
                                                        enabled = !isBusy,
                                                        modifier = Modifier.testTag("template_edit_btn_${tpl.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Edit Templet")
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    IconButton(
                                                        onClick = { deletingTemplate = tpl },
                                                        enabled = !isBusy,
                                                        modifier = Modifier.testTag("template_delete_btn_${tpl.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Delete,
                                                            contentDescription = "Hapus templet",
                                                            tint = MaterialTheme.colorScheme.error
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
            }
        }
    }

    if (showCreateEditor || editingTemplate != null) {
        IncidentTemplateEditorDialog(
            initialTemplate = editingTemplate,
            defaultSortOrder = templates.size.toLong(),
            isBusy = isBusy,
            onDismiss = {
                showCreateEditor = false
                editingTemplate = null
            },
            onSave = { result ->
                if (editingTemplate != null) {
                    onUpdateTemplate(result)
                } else {
                    onAddTemplate(result)
                }
                showCreateEditor = false
                editingTemplate = null
            }
        )
    }

    if (deletingTemplate != null) {
        val target = deletingTemplate!!
        AlertDialog(
            onDismissRequest = { if (!isBusy) deletingTemplate = null },
            title = { Text("Hapus Templet Laporan?") },
            text = {
                Text("Templet \"${target.templateName}\" akan dihapus dan tidak lagi muncul pada pilihan form laporan kejadian pengguna.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTemplate(target)
                        deletingTemplate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("template_confirm_delete_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTemplate = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncidentTemplateEditorDialog(
    initialTemplate: IncidentTemplate?,
    defaultSortOrder: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (IncidentTemplate) -> Unit
) {
    val isEditing = initialTemplate != null
    var templateName by remember { mutableStateOf(initialTemplate?.templateName.orEmpty()) }
    var category by remember { mutableStateOf(initialTemplate?.category.orEmpty()) }
    var defaultTitle by remember { mutableStateOf(initialTemplate?.defaultTitle.orEmpty()) }
    var defaultLocation by remember { mutableStateOf(initialTemplate?.defaultLocation.orEmpty()) }
    var defaultStatus by remember {
        mutableStateOf(initialTemplate?.parsedDefaultStatus ?: SecurityArchiveStatus.SELESAI)
    }
    var bodyTemplate by remember { mutableStateOf(initialTemplate?.bodyTemplate.orEmpty()) }
    var sortOrder by remember { mutableLongStateOf(initialTemplate?.sortOrder ?: defaultSortOrder.coerceIn(0L, 1000L)) }
    var active by remember { mutableStateOf(initialTemplate?.active ?: true) }
    var showWordEditor by remember { mutableStateOf(false) }

    val canSave = !isBusy && templateName.trim().isNotEmpty() &&
        ArchiveWordDescriptionCodec.stripMetadata(bodyTemplate).trim().isNotEmpty()

    BackHandler(enabled = !isBusy) {
        onDismiss()
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("incident_template_editor_dialog")
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Surface(
                    color = SecurityNavy,
                    contentColor = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (!isBusy) onDismiss() },
                            enabled = !isBusy
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                        Text(
                            text = if (isEditing) "Edit Templet Laporan" else "Buat Templet Laporan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val updated = (initialTemplate ?: IncidentTemplate()).copy(
                                    templateName = templateName.trim().take(100),
                                    category = category.trim().take(60),
                                    defaultTitle = defaultTitle.trim().take(140),
                                    defaultLocation = defaultLocation.trim().take(120),
                                    defaultStatus = defaultStatus.name,
                                    bodyTemplate = bodyTemplate.trim().take(6000),
                                    sortOrder = sortOrder.coerceIn(0L, 1000L),
                                    active = active
                                )
                                onSave(updated)
                            },
                            enabled = canSave,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MedicalTeal,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("template_editor_save_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Simpan")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = templateName,
                            onValueChange = { templateName = it.take(100) },
                            label = { Text("Nama Templet * (mis. Laporan Kehilangan)") },
                            singleLine = true,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("template_editor_name_input")
                        )

                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it.take(60) },
                            label = { Text("Kategori (Opsional, mis. Keamanan / Parkir)") },
                            singleLine = true,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = defaultTitle,
                            onValueChange = { defaultTitle = it.take(140) },
                            label = { Text("Saran Judul Otomatis Saat Dipilih (Opsional)") },
                            placeholder = { Text("Contoh: Laporan Kehilangan Barang di RSMPP") },
                            singleLine = true,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("template_editor_default_title_input")
                        )

                        OutlinedTextField(
                            value = defaultLocation,
                            onValueChange = { defaultLocation = it.take(120) },
                            label = { Text("Saran Lokasi Otomatis (Opsional)") },
                            placeholder = { Text("Contoh: Area Parkir / Lobby / IGD") },
                            singleLine = true,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Status Bawaan Laporan",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                SecurityArchiveStatus.SELESAI,
                                SecurityArchiveStatus.TINDAK_LANJUT,
                                SecurityArchiveStatus.DARURAT
                            ).forEach { st ->
                                FilterChip(
                                    selected = defaultStatus == st,
                                    onClick = { defaultStatus = st },
                                    label = { Text(st.label) }
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
                                        text = "Aktifkan Templet untuk Pengguna",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Tampil di daftar pilihan saat pengguna menulis laporan.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = active,
                                    onCheckedChange = { active = it },
                                    enabled = !isBusy
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Urutan Tampil Templet",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { if (sortOrder > 0L) sortOrder -= 1L },
                                        enabled = !isBusy && sortOrder > 0L
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Kurangi urutan")
                                    }
                                    Text(
                                        text = (sortOrder + 1L).toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    IconButton(
                                        onClick = { if (sortOrder < 1000L) sortOrder += 1L },
                                        enabled = !isBusy && sortOrder < 1000L
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Tambah urutan")
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Kerangka Cepat (Opsional, klik untuk mulai mengisi):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AdminTemplateBodySkeletons.forEach { sk ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val currentParsed = ArchiveWordDescriptionCodec.parse(bodyTemplate)
                                        bodyTemplate = ArchiveWordDescriptionCodec.encode(
                                            currentParsed.copy(text = sk.body),
                                            maxTotalChars = 6000
                                        )
                                    },
                                    label = { Text(sk.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        val parsedBodyState = remember(bodyTemplate) {
                            ArchiveWordDescriptionCodec.parse(bodyTemplate)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (parsedBodyState.highlightHex.isNotBlank()) {
                                MediaHelper.parseHexColorOrDefault(parsedBodyState.highlightHex, MaterialTheme.colorScheme.surface)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy) { showWordEditor = true }
                                .testTag("template_editor_body_input")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EditNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Format Isi Templet (Mode Word) *",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Fullscreen,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Edit Word",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                if (parsedBodyState.text.isBlank()) {
                                    Text(
                                        text = "Ketuk di sini untuk menyusun isi format templet laporan (font, warna, rata teks, poin/nomor) yang wajib diisi pengguna...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val prefix = when (parsedBodyState.bulletStyle) {
                                        RichBulletStyle.BULLET -> "• "
                                        RichBulletStyle.NUMBERED -> "1. "
                                        else -> ""
                                    }
                                    Text(
                                        text = prefix + parsedBodyState.text,
                                        fontFamily = parsedBodyState.fontFamily.composeFamily,
                                        fontSize = parsedBodyState.fontSizeSp.toInt().sp,
                                        fontWeight = if (parsedBodyState.bold) FontWeight.Bold else FontWeight.Normal,
                                        fontStyle = if (parsedBodyState.italic) FontStyle.Italic else FontStyle.Normal,
                                        textDecoration = if (parsedBodyState.underlined) TextDecoration.Underline else TextDecoration.None,
                                        textAlign = parsedBodyState.alignment.composeAlign,
                                        color = if (parsedBodyState.isDefaultStyle) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MediaHelper.parseHexColorOrDefault(parsedBodyState.textColorHex, MaterialTheme.colorScheme.onSurface)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    if (showWordEditor) {
        FullScreenWordTextEditor(
            editorTitle = "Mode Word — Format Templet Laporan",
            placeholderText = "Susun poin-poin isian laporan yang Anda inginkan untuk diisi oleh petugas/pengguna...",
            initialState = ArchiveWordDescriptionCodec.parse(bodyTemplate),
            allowEmptySave = false,
            showIncidentTemplateButton = true,
            showParagraphStyleControls = true,
            saveButtonLabel = "Terapkan",
            onDismiss = { showWordEditor = false },
            onSave = { edited ->
                bodyTemplate = ArchiveWordDescriptionCodec.encode(edited, maxTotalChars = 6000)
                showWordEditor = false
            }
        )
    }
}
