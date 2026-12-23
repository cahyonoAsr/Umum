package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import com.example.ai.OfflinePhotoTextExtractor
import com.example.data.DefaultOperationalUnits
import com.example.data.DocumentCategory
import com.example.data.IncidentTemplate
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveType
import com.example.data.SecurityDocumentCategories
import com.example.data.UiState
import com.example.ui.responsive.AdaptiveContainer
import com.example.ui.responsive.adaptiveGridItems
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy
import com.example.util.ArchiveFileManager
import com.example.util.MediaHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class ArchiveDateFilterMode {
    ALL,
    TODAY,
    THIS_MONTH,
    CUSTOM_DATE
}

@Composable
fun SecurityArchiveScreen(
    archivesState: UiState<List<SecurityArchive>>,
    incidentTemplatesState: UiState<List<IncidentTemplate>> = UiState.Success(emptyList()),
    documentCategoriesState: UiState<List<DocumentCategory>> = UiState.Success(emptyList()),
    canModifyData: Boolean,
    canCreateIncidentReports: Boolean = true,
    hasSecurityDocumentAccess: Boolean = true,
    mediaUploadUnitId: String = DefaultOperationalUnits.UNIT_SATPAM,
    defaultOfficerName: String,
    isBusy: Boolean,
    listState: LazyListState = rememberLazyListState(),
    topOverlayPadding: Dp = 12.dp,
    onAddArchive: (SecurityArchive) -> Unit,
    onUpdateArchive: (archive: SecurityArchive, previousAttachmentUrl: String) -> Unit,
    onDeleteArchive: (SecurityArchive) -> Unit,
    onMarkRead: (SecurityArchive, Boolean) -> Unit = { _, _ -> },
    onConfirmReport: (SecurityArchive) -> Unit = {},
    onOpenIncidentNotifications: () -> Unit = {},
    onAddIncidentTemplate: (IncidentTemplate) -> Unit = {},
    onUpdateIncidentTemplate: (IncidentTemplate) -> Unit = {},
    onDeleteIncidentTemplate: (IncidentTemplate) -> Unit = {},
    onAddDocumentCategory: (name: String, sortOrder: Long) -> Unit = { _, _ -> },
    onUpdateDocumentCategory: (category: DocumentCategory, newName: String, newSortOrder: Long) -> Unit = { _, _, _ -> },
    onDeleteDocumentCategory: (DocumentCategory) -> Unit = {},
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTypeName by rememberSaveable { mutableStateOf(SecurityArchiveType.INCIDENT_REPORT.name) }
    val selectedType = remember(selectedTypeName) { SecurityArchiveType.fromRaw(selectedTypeName) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dateFilterModeName by rememberSaveable { mutableStateOf(ArchiveDateFilterMode.ALL.name) }
    val dateFilterMode = remember(dateFilterModeName) {
        ArchiveDateFilterMode.entries.firstOrNull { it.name == dateFilterModeName } ?: ArchiveDateFilterMode.ALL
    }
    var customFilterDate by rememberSaveable { mutableStateOf(ArchiveFileManager.todayIsoDate()) }
    var selectedDocCategory by rememberSaveable { mutableStateOf("") }

    var showFilterDatePicker by remember { mutableStateOf(false) }
    var showTemplateManagerDialog by rememberSaveable { mutableStateOf(false) }
    var showCategoryManagerDialog by rememberSaveable { mutableStateOf(false) }
    var viewingArchiveId by remember { mutableStateOf<String?>(null) }
    var editingArchive by remember { mutableStateOf<SecurityArchive?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deletingArchive by remember { mutableStateOf<SecurityArchive?>(null) }
    var downloadingArchiveId by remember { mutableStateOf<String?>(null) }
    var fullScreenPhotoArchive by remember { mutableStateOf<SecurityArchive?>(null) }

    // Offline AI OCR inside Security Archive photo viewer
    val offlineTextExtractor = remember { OfflinePhotoTextExtractor() }
    var ocrDialogState by remember { mutableStateOf<AiExtractUiState>(AiExtractUiState.Idle) }
    var ocrJob by remember { mutableStateOf<Job?>(null) }

    val allTemplates = remember(incidentTemplatesState) {
        (incidentTemplatesState as? UiState.Success)?.data.orEmpty()
    }
    val activeTemplates = remember(allTemplates) {
        allTemplates.filter { it.active }
    }

    val loadedDocCategories = remember(documentCategoriesState) {
        (documentCategoriesState as? UiState.Success)?.data.orEmpty()
    }
    val editorDocCategories = remember(loadedDocCategories) {
        val liveNames = loadedDocCategories.map { it.name.trim() }.filter { it.isNotBlank() }.distinct()
        liveNames.ifEmpty { SecurityDocumentCategories.presets }
    }

    val allArchives = remember(archivesState) {
        (archivesState as? UiState.Success)?.data.orEmpty()
    }
    val filterDocCategories = remember(editorDocCategories, allArchives) {
        val fromDocs = allArchives
            .filter { it.parsedType == SecurityArchiveType.SECURITY_DOCUMENT }
            .map { it.documentSubCategory.trim() }
            .filter { it.isNotBlank() }
        (editorDocCategories + fromDocs).distinctBy { it.lowercase() }
    }
    val viewingArchive = remember(viewingArchiveId, allArchives) {
        val id = viewingArchiveId ?: return@remember null
        allArchives.firstOrNull { it.id == id }
    }

    val incidentReports = remember(allArchives) {
        allArchives.filter { it.parsedType == SecurityArchiveType.INCIDENT_REPORT }
    }
    val incidentCount = incidentReports.size
    val unreadIncidentCount = remember(incidentReports) {
        incidentReports.count { !it.readByAdmin }
    }
    val unconfirmedIncidentCount = remember(incidentReports) {
        incidentReports.count { !it.adminConfirmed }
    }
    val documentCount = remember(allArchives) {
        allArchives.count { it.parsedType == SecurityArchiveType.SECURITY_DOCUMENT }
    }
    val canUploadInCurrentTab = remember(selectedType, canModifyData, canCreateIncidentReports) {
        (selectedType == SecurityArchiveType.INCIDENT_REPORT && canCreateIncidentReports) ||
            (selectedType == SecurityArchiveType.SECURITY_DOCUMENT && canModifyData)
    }
    val todayIso = remember { ArchiveFileManager.todayIsoDate() }
    val monthPrefix = remember { ArchiveFileManager.currentMonthPrefix() }
    val todayCount = remember(allArchives, todayIso) {
        allArchives.count { it.eventDate == todayIso }
    }

    val filteredArchives = remember(
        allArchives, selectedType, searchQuery, dateFilterMode, customFilterDate, selectedDocCategory, todayIso, monthPrefix
    ) {
        val q = searchQuery.trim().lowercase()
        allArchives.filter { item ->
            if (item.parsedType != selectedType) return@filter false
            val matchesDate = when (dateFilterMode) {
                ArchiveDateFilterMode.ALL -> true
                ArchiveDateFilterMode.TODAY -> item.eventDate == todayIso
                ArchiveDateFilterMode.THIS_MONTH -> item.eventDate.startsWith(monthPrefix)
                ArchiveDateFilterMode.CUSTOM_DATE -> item.eventDate == customFilterDate
            }
            if (!matchesDate) return@filter false
            if (selectedType == SecurityArchiveType.SECURITY_DOCUMENT && selectedDocCategory.isNotBlank()) {
                if (!item.documentSubCategory.equals(selectedDocCategory, ignoreCase = true)) return@filter false
            }
            if (q.isNotEmpty()) {
                item.title.lowercase().contains(q) ||
                    item.location.lowercase().contains(q) ||
                    item.documentNumber.lowercase().contains(q) ||
                    item.documentSubCategory.lowercase().contains(q) ||
                    item.officerName.lowercase().contains(q) ||
                    item.plainDescription.lowercase().contains(q) ||
                    item.eventDate.contains(q)
            } else {
                true
            }
        }
    }

    val groupedByDate = remember(filteredArchives) {
        filteredArchives.groupBy { it.eventDate.ifBlank { "Tanpa Tanggal" } }
            .entries
            .sortedByDescending { it.key }
    }

    fun triggerDownload(archive: SecurityArchive) {
        if (downloadingArchiveId != null) return
        downloadingArchiveId = archive.id
        scope.launch {
            try {
                val res = if (archive.hasAttachment) {
                    val name = archive.attachmentFileName.ifBlank {
                        "${archive.eventDate}_${archive.title.take(32)}"
                    }
                    ArchiveFileManager.downloadAttachmentToDevice(
                        context = context,
                        mediaUrl = archive.attachmentUrl,
                        fileName = name,
                        mimeType = archive.attachmentMimeType
                    )
                } else {
                    ArchiveFileManager.downloadTextReportToDevice(
                        context = context,
                        fileName = "${archive.eventDate}_${archive.title.take(36)}.txt",
                        content = archive.toPlainTextReport()
                    )
                }
                res.onSuccess { savedPath ->
                    onNotify("Berhasil diunduh ke $savedPath")
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "Gagal mengunduh arsip.")
                }
            } finally {
                downloadingArchiveId = null
            }
        }
    }

    fun triggerOpenExternal(archive: SecurityArchive) {
        scope.launch {
            val res = ArchiveFileManager.openAttachmentExternally(
                context = context,
                mediaUrl = archive.attachmentUrl,
                fileName = archive.attachmentFileName.ifBlank { "${archive.eventDate}_arsip" },
                mimeType = archive.attachmentMimeType
            )
            res.onFailure { err ->
                onNotify(err.localizedMessage ?: "Tidak dapat membuka file.")
            }
        }
    }

    fun triggerShareWhatsApp(archive: SecurityArchive) {
        ArchiveFileManager.shareTextToWhatsApp(
            context = context,
            text = archive.toWhatsAppIncidentMessage()
        ).onFailure { err ->
            onNotify(err.localizedMessage ?: "Gagal membagikan laporan ke WhatsApp.")
        }
    }

    fun runArchivePhotoOcr(archive: SecurityArchive, rotationDegrees: Int) {
        ocrJob?.cancel()
        ocrDialogState = AiExtractUiState.Loading("AI Offline sedang membaca teks dari foto arsip...")
        ocrJob = scope.launch {
            val bitmap = MediaHelper.loadBitmapForAiFromMediaUrl(
                context = context,
                mediaUrl = archive.attachmentUrl,
                rotationDegrees = rotationDegrees
            ).getOrElse { err ->
                ocrDialogState = AiExtractUiState.Error(err.localizedMessage ?: "Gagal memuat foto arsip.")
                return@launch
            }
            try {
                offlineTextExtractor.extractStructuredDocumentOffline(
                    bitmap = bitmap,
                    sectionContextTitle = archive.title
                ).onSuccess { doc ->
                    ocrDialogState = AiExtractUiState.Success(document = doc)
                }.onFailure { err ->
                    ocrDialogState = AiExtractUiState.Error(
                        err.localizedMessage ?: "Tidak ada teks terbaca pada foto ini."
                    )
                }
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AdaptiveContainer { metrics ->
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = topOverlayPadding,
                    bottom = if (canUploadInCurrentTab) 96.dp else 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(metrics.cardSpacing),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("security_archive_list")
            ) {
            // 1. Hero Header Card
            item(key = "archive_hero") {
                SecurityArchiveHeroBanner(
                    incidentCount = incidentCount,
                    documentCount = documentCount,
                    todayCount = todayCount
                )
            }

            if (canModifyData && (unreadIncidentCount > 0 || unconfirmedIncidentCount > 0)) {
                item(key = "admin_incident_notif_banner") {
                    IncidentNotificationBanner(
                        unreadCount = unreadIncidentCount,
                        unconfirmedCount = unconfirmedIncidentCount,
                        onOpenNotifications = onOpenIncidentNotifications
                    )
                }
            }

            // 2. Category Segment Switcher (Laporan Kejadian vs Dokumen Keamanan)
            item(key = "archive_segment_tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArchiveSegmentButton(
                        title = "Laporan Kejadian",
                        count = incidentCount,
                        icon = Icons.Filled.ReportProblem,
                        selected = selectedType == SecurityArchiveType.INCIDENT_REPORT,
                        onClick = { selectedTypeName = SecurityArchiveType.INCIDENT_REPORT.name },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("archive_tab_incident")
                    )
                    ArchiveSegmentButton(
                        title = "Dokumen Keamanan",
                        count = documentCount,
                        icon = Icons.Filled.FolderCopy,
                        selected = selectedType == SecurityArchiveType.SECURITY_DOCUMENT,
                        onClick = { selectedTypeName = SecurityArchiveType.SECURITY_DOCUMENT.name },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("archive_tab_document")
                    )
                }
            }

            if (selectedType == SecurityArchiveType.INCIDENT_REPORT && canModifyData) {
                item(key = "admin_manage_templates_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        onClick = { showTemplateManagerDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_incident_templates_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Article,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Templet Laporan Kejadian (${allTemplates.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${activeTemplates.size} aktif • Tambah & atur format laporan untuk pengguna",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SecurityNavy
                            ) {
                                Text(
                                    text = "Kelola",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            } else if (selectedType == SecurityArchiveType.INCIDENT_REPORT && activeTemplates.isNotEmpty()) {
                item(key = "user_templates_shortcut_card") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MedicalTeal.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MedicalTeal.copy(alpha = 0.3f)),
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_create_with_template_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Article,
                                contentDescription = null,
                                tint = MedicalTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Tersedia ${activeTemplates.size} templet laporan dari Admin — ketuk untuk buat laporan sesuai format",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MedicalTeal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else if (selectedType == SecurityArchiveType.SECURITY_DOCUMENT && canModifyData) {
                item(key = "admin_manage_doc_categories_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        onClick = { showCategoryManagerDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_document_categories_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Category,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kategori Dokumen (${editorDocCategories.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Khusus Admin • Tambah & edit kategori dokumen keamanan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SecurityNavy
                            ) {
                                Text(
                                    text = "Kelola",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Search Bar
            item(key = "archive_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (selectedType == SecurityArchiveType.INCIDENT_REPORT) {
                                "Cari laporan, lokasi, petugas, tanggal..."
                            } else {
                                "Cari judul dokumen, nomor, kategori..."
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("archive_search_input")
                )
            }

            // 4. Date Filter Chips (Berdasarkan Tanggal)
            item(key = "archive_date_filter") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = dateFilterMode == ArchiveDateFilterMode.ALL,
                            onClick = { dateFilterModeName = ArchiveDateFilterMode.ALL.name },
                            label = { Text("Semua Tanggal") },
                            modifier = Modifier.testTag("archive_filter_all")
                        )
                    }
                    item {
                        FilterChip(
                            selected = dateFilterMode == ArchiveDateFilterMode.TODAY,
                            onClick = { dateFilterModeName = ArchiveDateFilterMode.TODAY.name },
                            label = { Text("Hari Ini") },
                            modifier = Modifier.testTag("archive_filter_today")
                        )
                    }
                    item {
                        FilterChip(
                            selected = dateFilterMode == ArchiveDateFilterMode.THIS_MONTH,
                            onClick = { dateFilterModeName = ArchiveDateFilterMode.THIS_MONTH.name },
                            label = { Text("Bulan Ini") },
                            modifier = Modifier.testTag("archive_filter_month")
                        )
                    }
                    item {
                        FilterChip(
                            selected = dateFilterMode == ArchiveDateFilterMode.CUSTOM_DATE,
                            onClick = { showFilterDatePicker = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (dateFilterMode == ArchiveDateFilterMode.CUSTOM_DATE) {
                                        ArchiveFileManager.formatIndonesianDate(customFilterDate)
                                    } else {
                                        "Pilih Tanggal"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("archive_filter_pick_date")
                        )
                    }
                }
            }

            // 5. Document Sub-Category Chips (when viewing Dokumen Keamanan)
            if (selectedType == SecurityArchiveType.SECURITY_DOCUMENT) {
                item(key = "archive_doc_categories") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedDocCategory.isBlank(),
                                onClick = { selectedDocCategory = "" },
                                label = { Text("Semua Kategori") }
                            )
                        }
                        items(filterDocCategories) { category ->
                            FilterChip(
                                selected = selectedDocCategory.equals(category, ignoreCase = true),
                                onClick = {
                                    selectedDocCategory = if (selectedDocCategory.equals(category, ignoreCase = true)) "" else category
                                },
                                label = { Text(category) }
                            )
                        }
                    }
                }
            }

            // 6. Content State (Loading / Error / Empty / Grouped by Date)
            when (archivesState) {
                is UiState.Loading -> {
                    item(key = "archive_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "archive_error") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = archivesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    if (groupedByDate.isEmpty()) {
                        item(key = "archive_empty") {
                            SecurityArchiveEmptyState(
                                selectedType = selectedType,
                                hasActiveFilters = searchQuery.isNotBlank() || dateFilterMode != ArchiveDateFilterMode.ALL || selectedDocCategory.isNotBlank(),
                                canCreateInCurrentTab = canUploadInCurrentTab,
                                isSuperAdmin = canModifyData,
                                hasSecurityDocumentAccess = hasSecurityDocumentAccess,
                                onResetFilters = {
                                    searchQuery = ""
                                    dateFilterModeName = ArchiveDateFilterMode.ALL.name
                                    selectedDocCategory = ""
                                },
                                onCreateFirst = { showCreateDialog = true }
                            )
                        }
                    } else {
                        groupedByDate.forEach { (dateKey, itemsForDate) ->
                            item(key = "date_hdr_$dateKey") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = ArchiveFileManager.formatIndonesianLongDate(dateKey),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${itemsForDate.size} arsip",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            adaptiveGridItems(
                                items = itemsForDate,
                                columns = metrics.maxTwoColumnGrid,
                                spacing = metrics.cardSpacing,
                                key = { it.id },
                                contentType = "security_archive_card"
                            ) { archive ->
                                SecurityArchiveCard(
                                    archive = archive,
                                    canModifyData = canModifyData,
                                    isDownloading = downloadingArchiveId == archive.id,
                                    onView = { viewingArchiveId = archive.id },
                                    onDownload = { triggerDownload(archive) },
                                    onShareWhatsApp = { triggerShareWhatsApp(archive) },
                                    onEdit = { editingArchive = archive },
                                    onDelete = { deletingArchive = archive }
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // FAB for creating incident report / uploading document
        if (canUploadInCurrentTab) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = {
                    Text(
                        when {
                            selectedType == SecurityArchiveType.INCIDENT_REPORT && canModifyData -> "Buat Laporan"
                            selectedType == SecurityArchiveType.INCIDENT_REPORT -> "Kirim Laporan"
                            else -> "Upload Dokumen"
                        }
                    )
                },
                containerColor = SecurityNavy,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("archive_add_fab")
            )
        }
    }

    // Filter DatePicker
    if (showFilterDatePicker) {
        ArchiveDatePickerModal(
            initialIsoDate = customFilterDate,
            onDismiss = { showFilterDatePicker = false },
            onDateSelected = { picked ->
                customFilterDate = picked
                dateFilterModeName = ArchiveDateFilterMode.CUSTOM_DATE.name
                showFilterDatePicker = false
            }
        )
    }

    // Detail Dialog (Lihat)
    if (viewingArchive != null) {
        SecurityArchiveDetailDialog(
            archive = viewingArchive,
            canModifyData = canModifyData,
            isSuperAdmin = canModifyData,
            isDownloading = downloadingArchiveId == viewingArchive.id,
            onDismiss = { viewingArchiveId = null },
            onDownload = { triggerDownload(viewingArchive) },
            onOpenExternal = { triggerOpenExternal(viewingArchive) },
            onOpenPhotoViewer = { fullScreenPhotoArchive = viewingArchive },
            onEdit = {
                val target = viewingArchive
                viewingArchiveId = null
                editingArchive = target
            },
            onDelete = {
                val target = viewingArchive
                viewingArchiveId = null
                deletingArchive = target
            },
            onShareWhatsApp = if (canModifyData && viewingArchive.parsedType == SecurityArchiveType.INCIDENT_REPORT) {
                { triggerShareWhatsApp(viewingArchive) }
            } else null,
            onMarkRead = { isRead -> onMarkRead(viewingArchive, isRead) },
            onConfirmReport = { onConfirmReport(viewingArchive) },
            onNotify = onNotify
        )
    }

    // Create / Edit Dialog
    if (showCreateDialog || editingArchive != null) {
        SecurityArchiveEditorDialog(
            initialArchive = editingArchive,
            defaultType = editingArchive?.parsedType
                ?: if (canModifyData) selectedType else SecurityArchiveType.INCIDENT_REPORT,
            defaultOfficerName = defaultOfficerName,
            canCreateSecurityDocuments = canModifyData,
            mediaUploadUnitId = mediaUploadUnitId,
            incidentTemplates = activeTemplates,
            documentCategories = editorDocCategories,
            onManageDocumentCategories = if (canModifyData) {
                { showCategoryManagerDialog = true }
            } else null,
            onDismiss = {
                showCreateDialog = false
                editingArchive = null
            },
            onSave = { resultArchive, previousAttachmentUrl ->
                if (editingArchive != null) {
                    onUpdateArchive(resultArchive, previousAttachmentUrl)
                } else {
                    onAddArchive(resultArchive)
                }
                showCreateDialog = false
                editingArchive = null
            }
        )
    }

    if (canModifyData && showTemplateManagerDialog) {
        IncidentTemplateManagerDialog(
            templatesState = incidentTemplatesState,
            isBusy = isBusy,
            onDismiss = { showTemplateManagerDialog = false },
            onAddTemplate = onAddIncidentTemplate,
            onUpdateTemplate = onUpdateIncidentTemplate,
            onDeleteTemplate = onDeleteIncidentTemplate
        )
    }

    if (canModifyData && showCategoryManagerDialog) {
        DocumentCategoryManagerDialog(
            categoriesState = documentCategoriesState,
            isBusy = isBusy,
            onDismiss = { showCategoryManagerDialog = false },
            onAddCategory = onAddDocumentCategory,
            onUpdateCategory = onUpdateDocumentCategory,
            onDeleteCategory = onDeleteDocumentCategory
        )
    }

    // Delete Confirmation Dialog
    if (deletingArchive != null) {
        val target = deletingArchive!!
        AlertDialog(
            onDismissRequest = { if (!isBusy) deletingArchive = null },
            title = { Text("Hapus Arsip Keamanan?") },
            text = {
                Text(
                    "Arsip \"${target.title}\" (${ArchiveFileManager.formatIndonesianDate(target.eventDate)}) beserta lampirannya akan dihapus permanen dari semua perangkat."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteArchive(target)
                        deletingArchive = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("archive_confirm_delete_button")
                ) {
                    Text("Hapus Permanen")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingArchive = null }) { Text("Batal") }
            }
        )
    }

    // Full-screen Photo Viewer with 5x Zoom, Rotate Save & Offline AI OCR
    if (fullScreenPhotoArchive != null) {
        val photoTarget = fullScreenPhotoArchive!!
        FullScreenPhotoViewerDialog(
            mediaUrl = photoTarget.attachmentUrl,
            caption = "${photoTarget.title} • ${ArchiveFileManager.formatIndonesianDate(photoTarget.eventDate)}",
            initialRotationDegrees = photoTarget.attachmentRotationDegrees,
            canSaveRotation = canModifyData,
            onSaveRotation = { newDeg ->
                onUpdateArchive(
                    photoTarget.copy(attachmentRotationDegrees = newDeg),
                    photoTarget.attachmentUrl
                )
                fullScreenPhotoArchive = photoTarget.copy(attachmentRotationDegrees = newDeg)
            },
            onDismiss = { fullScreenPhotoArchive = null },
            onExtractTextWithAi = { rotDeg ->
                runArchivePhotoOcr(photoTarget, rotDeg)
            }
        )
    }

    // Offline AI Text Reader Result Dialog
    AiExtractTextDialog(
        state = ocrDialogState,
        canModifyData = false,
        onDismiss = {
            ocrJob?.cancel()
            ocrDialogState = AiExtractUiState.Idle
        },
        onRetry = {
            fullScreenPhotoArchive?.let { runArchivePhotoOcr(it, it.attachmentRotationDegrees) }
        },
        onInsertIntoPocketBook = { _, _ -> }
    )
}

@Composable
private fun SecurityArchiveHeroBanner(
    incidentCount: Int,
    documentCount: Int,
    todayCount: Int
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(SecurityNavy, Color(0xFF1E3A5F), MedicalTeal)
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderCopy,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Arsip Unit Keamanan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Laporan Kejadian per Tanggal & Dokumen Keamanan RSMPP",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.86f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroStatPill(label = "Kejadian", value = incidentCount.toString(), modifier = Modifier.weight(1f))
                    HeroStatPill(label = "Dokumen", value = documentCount.toString(), modifier = Modifier.weight(1f))
                    HeroStatPill(label = "Hari Ini", value = todayCount.toString(), modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun ArchiveSegmentButton(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) SecurityNavy else MaterialTheme.colorScheme.surfaceVariant,
        label = "archive_segment_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "archive_segment_fg"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$title ($count)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecurityArchiveCard(
    archive: SecurityArchive,
    canModifyData: Boolean,
    isDownloading: Boolean,
    onView: () -> Unit,
    onDownload: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = archiveStatusColor(archive.parsedStatus)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onView)
            .testTag("archive_card_${archive.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top badges
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = archive.parsedStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (archive.parsedType == SecurityArchiveType.INCIDENT_REPORT) {
                    val readColor = if (archive.readByAdmin) MedicalTeal else FireCrimson
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = readColor.copy(alpha = 0.13f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (archive.readByAdmin) Icons.Filled.MarkEmailRead else Icons.Filled.MarkEmailUnread,
                                contentDescription = null,
                                tint = readColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (archive.readByAdmin) "Sudah Dibaca" else "Belum Dibaca",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = readColor
                            )
                        }
                    }

                    val confirmColor = if (archive.adminConfirmed) Color(0xFF15803D) else PatrolAmber
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = confirmColor.copy(alpha = 0.13f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (archive.adminConfirmed) Icons.Filled.DoneAll else Icons.Filled.ReportProblem,
                                contentDescription = null,
                                tint = confirmColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (archive.adminConfirmed) "Terkonfirmasi" else "Menunggu Konfirmasi",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = confirmColor
                            )
                        }
                    }
                }

                if (archive.documentSubCategory.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = archive.documentSubCategory,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else if (archive.eventTime.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${archive.eventTime} WIB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (archive.documentNumber.isNotBlank()) {
                    Text(
                        text = archive.documentNumber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Title + Thumbnail row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = archive.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (archive.location.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = archive.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (archive.officerName.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = archive.officerName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (canModifyData && (archive.reporterEmail.isNotBlank() || archive.reporterUnitName.isNotBlank())) {
                        val reporterText = listOfNotNull(
                            archive.reporterUnitName.takeIf { it.isNotBlank() }?.let { "Unit $it" },
                            archive.reporterEmail.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            text = "Pelapor: $reporterText",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (archive.plainDescription.isNotBlank()) {
                        Text(
                            text = archive.plainDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (archive.isImageAttachment) {
                    SyncedImageView(
                        mediaUrl = archive.attachmentUrl,
                        contentDescription = archive.title,
                        contentScale = ContentScale.Crop,
                        highResolution = false,
                        rotationDegrees = archive.attachmentRotationDegrees,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }

            // Attachment badge
            if (archive.hasAttachment) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (archive.isImageAttachment) Icons.Filled.PhotoLibrary else Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = archive.attachmentFileName.ifBlank { "Lampiran terpasang" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val sizeStr = ArchiveFileManager.formatFileSize(archive.attachmentByteSize)
                        if (sizeStr.isNotBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sizeStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Direct Action Row: Lihat & Download (for all registered users)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onView,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lihat", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                    onClick = onDownload,
                    enabled = !isDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Download", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Admin Action Row: Share WhatsApp (for Laporan Kejadian), Edit & Hapus
            if (canModifyData) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (archive.parsedType == SecurityArchiveType.INCIDENT_REPORT) {
                        Button(
                            onClick = onShareWhatsApp,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF16A34A),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("archive_share_wa_${archive.id}")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Share WA",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("archive_edit_${archive.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("archive_delete_${archive.id}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityArchiveEmptyState(
    selectedType: SecurityArchiveType,
    hasActiveFilters: Boolean,
    canCreateInCurrentTab: Boolean,
    isSuperAdmin: Boolean,
    hasSecurityDocumentAccess: Boolean,
    onResetFilters: () -> Unit,
    onCreateFirst: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (selectedType == SecurityArchiveType.INCIDENT_REPORT) {
                    Icons.Filled.ReportProblem
                } else {
                    Icons.Filled.AttachFile
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = when {
                    hasActiveFilters -> "Tidak ada arsip pada filter ini"
                    selectedType == SecurityArchiveType.INCIDENT_REPORT -> "Belum ada Laporan Kejadian Anda"
                    !hasSecurityDocumentAccess -> "Dokumen Keamanan Khusus Unit Keamanan"
                    else -> "Belum ada Arsip Dokumen Keamanan"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    hasActiveFilters -> "Coba ubah filter tanggal atau kata kunci pencarian."
                    selectedType == SecurityArchiveType.INCIDENT_REPORT && isSuperAdmin ->
                        "Semua laporan kejadian dari seluruh akun akan tampil di sini beserta status dibaca & konfirmasinya."
                    selectedType == SecurityArchiveType.INCIDENT_REPORT ->
                        "Laporan kejadian Anda terisolasi privat: hanya Anda dan Admin Utama ($SUPER_ADMIN_EMAIL) yang dapat melihat laporan Anda."
                    !hasSecurityDocumentAccess ->
                        "Dokumen Keamanan khusus Unit Keamanan. Anda dapat mengirim dan memantau Laporan Kejadian Anda pada tab Laporan Kejadian."
                    isSuperAdmin ->
                        "Upload dokumen keamanan (Foto asli, PDF, Word, Excel) & kelola kategori dokumen agar seluruh akun dapat melihat dan mengunduh."
                    else -> "Semua akun terdaftar dapat melihat & mengunduh dokumen di sini. Upload dan edit kategori hanya dapat dilakukan oleh Admin ($SUPER_ADMIN_EMAIL)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasActiveFilters) {
                OutlinedButton(onClick = onResetFilters) {
                    Text("Tampilkan Semua Tanggal")
                }
            } else if (canCreateInCurrentTab) {
                Button(
                    onClick = onCreateFirst,
                    colors = ButtonDefaults.buttonColors(containerColor = SecurityNavy)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            selectedType == SecurityArchiveType.INCIDENT_REPORT && isSuperAdmin -> "Buat Laporan Pertama"
                            selectedType == SecurityArchiveType.INCIDENT_REPORT -> "Kirim Laporan Kejadian"
                            else -> "Upload Dokumen Pertama"
                        }
                    )
                }
            }
        }
    }
}
