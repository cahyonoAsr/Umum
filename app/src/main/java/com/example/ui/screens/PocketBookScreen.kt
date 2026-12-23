package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.DefaultHospitalSeedData
import com.example.data.DefaultOperationalUnits
import com.example.data.OperationalUnit
import com.example.data.PocketBookSection
import com.example.data.RichBlockType
import com.example.data.SectionCategory
import com.example.data.UiState
import com.example.ui.responsive.AdaptiveContainer
import com.example.ui.responsive.adaptiveGridItems
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy

@Composable
fun PocketBookScreen(
    sectionsState: UiState<List<PocketBookSection>>,
    unitsState: UiState<List<OperationalUnit>>,
    canModifyData: Boolean,
    hasAllUnitsAccess: Boolean,
    assignedUnitId: String,
    isBusy: Boolean,
    listState: LazyListState = rememberLazyListState(),
    topOverlayPadding: Dp = 12.dp,
    onSelectSection: (String) -> Unit,
    onSeedInitialData: (unitId: String, unitName: String) -> Unit,
    onAddSection: (String, String, SectionCategory, Long, String) -> Unit,
    onEditSectionMeta: (PocketBookSection, String, String, SectionCategory, Long, String) -> Unit,
    onDeleteSection: (PocketBookSection) -> Unit,
    onAddUnit: (name: String, description: String, rules: String, sortOrder: Long) -> Unit,
    onUpdateUnit: (unitId: String, name: String, description: String, rules: String, sortOrder: Long) -> Unit,
    onDeleteUnit: (OperationalUnit) -> Unit
) {
    val units = remember(unitsState, hasAllUnitsAccess, assignedUnitId) {
        val loaded = (unitsState as? UiState.Success)?.data.orEmpty()
        if (hasAllUnitsAccess) {
            loaded.takeIf { it.isNotEmpty() } ?: DefaultOperationalUnits.defaults()
        } else {
            val targetId = assignedUnitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM }
            loaded.filter { it.id == targetId }.takeIf { it.isNotEmpty() }
                ?: DefaultOperationalUnits.defaults().filter { it.id == targetId }.takeIf { it.isNotEmpty() }
                ?: listOf(
                    OperationalUnit(
                        id = targetId,
                        name = targetId.removePrefix("unit_").uppercase(),
                        description = "Unit Operasional RS Mitra Plumbon Patrol"
                    )
                )
        }
    }

    var selectedUnitId by rememberSaveable {
        mutableStateOf(
            if (hasAllUnitsAccess) DefaultOperationalUnits.UNIT_SATPAM
            else assignedUnitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM }
        )
    }

    // Ensure selectedUnitId always stays locked to the user's assigned unit (or valid unit for admin)
    LaunchedEffect(units, hasAllUnitsAccess, assignedUnitId) {
        if (!hasAllUnitsAccess) {
            selectedUnitId = units.first().id
        } else if (units.none { it.id == selectedUnitId }) {
            selectedUnitId = units.first().id
        }
    }

    val activeUnit = remember(units, selectedUnitId) {
        units.firstOrNull { it.id == selectedUnitId } ?: units.first()
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<SectionCategory?>(null) }

    var showAddSectionDialog by remember { mutableStateOf(false) }
    var editingMetaSection by remember { mutableStateOf<PocketBookSection?>(null) }
    var deletingSection by remember { mutableStateOf<PocketBookSection?>(null) }

    var showUnitManagerDialog by remember { mutableStateOf(false) }
    var showAddUnitDialog by remember { mutableStateOf(false) }
    var editingUnit by remember { mutableStateOf<OperationalUnit?>(null) }
    var deletingUnit by remember { mutableStateOf<OperationalUnit?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (sectionsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Menyinkronkan Buku Saku Satpam...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = "Gagal Memuat Buku Saku",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = sectionsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                val allSections = sectionsState.data
                val sectionCountByUnit = remember(allSections) {
                    allSections.groupingBy { it.unitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM } }.eachCount()
                }
                val unitSections = remember(allSections, activeUnit.id) {
                    allSections.filter {
                        it.unitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM } == activeUnit.id
                    }
                }
                val filteredSections = remember(unitSections, searchQuery, selectedCategory) {
                    val q = searchQuery.trim().lowercase()
                    unitSections.filter { sec ->
                        val catMatch = selectedCategory == null || sec.parsedCategory == selectedCategory
                        val textMatch = q.isEmpty() ||
                            sec.title.lowercase().contains(q) ||
                            sec.subtitle.lowercase().contains(q) ||
                            sec.blocks.any { it.text.lowercase().contains(q) || it.caption.lowercase().contains(q) }
                        catMatch && textMatch
                    }
                }
                val hasStarterTemplates = remember(activeUnit.id) {
                    DefaultHospitalSeedData.defaultSectionsForUnit(activeUnit.id).isNotEmpty()
                }

                AdaptiveContainer { metrics ->
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = metrics.horizontalPadding,
                            end = metrics.horizontalPadding,
                            top = topOverlayPadding,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(metrics.cardSpacing)
                    ) {
                    // Hero Banner Card
                    item(key = "hero_banner", contentType = "hero") {
                        PocketBookHeroCard(
                            unitName = activeUnit.name,
                            sectionCount = unitSections.size
                        )
                    }

                    // UNIT SELECTOR OR LOCKED UNIT BANNER DIRECTLY ABOVE THE SEARCH BAR ("di atas tombol cari")
                    item(key = "unit_selector", contentType = "unit_selector") {
                        if (hasAllUnitsAccess) {
                            OperationalUnitSelectorBar(
                                units = units,
                                selectedUnitId = activeUnit.id,
                                sectionCountByUnit = sectionCountByUnit,
                                canModifyData = canModifyData,
                                onSelectUnit = { newUnitId ->
                                    selectedUnitId = newUnitId
                                    selectedCategory = null
                                },
                                onOpenUnitManager = { showUnitManagerDialog = true }
                            )
                        } else {
                            LockedSingleUnitBanner(
                                unit = activeUnit,
                                sectionCount = unitSections.size
                            )
                        }
                    }

                    // Search & Category Filters
                    item(key = "search_bar", contentType = "search_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Cari SOP / area di Unit ${activeUnit.name}...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pocket_book_search_input")
                            )

                            // Distinct Per-Unit Rules Banner
                            UnitRulesBannerCard(
                                unit = activeUnit,
                                canModifyData = canModifyData,
                                onEditUnit = { editingUnit = it }
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        label = { Text("Semua (${unitSections.size})") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = selectedCategory == SectionCategory.AREA_KHUSUS,
                                        onClick = { selectedCategory = SectionCategory.AREA_KHUSUS },
                                        label = { Text("Area Khusus") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = selectedCategory == SectionCategory.LANTAI,
                                        onClick = { selectedCategory = SectionCategory.LANTAI },
                                        label = { Text("Lantai Gedung") }
                                    )
                                }
                            }
                        }
                    }

                    // Empty State / Seed Prompt per Unit
                    if (unitSections.isEmpty()) {
                        item(key = "empty_state_${activeUnit.id}", contentType = "empty_state") {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = MedicalTeal,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = "SOP / Buku Saku Unit ${activeUnit.name} Belum Terisi",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (canModifyData) {
                                            if (hasStarterTemplates) {
                                                "Muat langsung template panduan khusus Unit ${activeUnit.name} atau tambah bagian SOP baru untuk unit ini."
                                            } else {
                                                "Tambahkan bagian SOP, teks bergaya Word, foto, maupun video khusus untuk Unit ${activeUnit.name}."
                                            }
                                        } else {
                                            "Menunggu Admin Utama (saputragadel@gmail.com) mengisi panduan SOP untuk Unit ${activeUnit.name}. Data akan muncul otomatis."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (canModifyData) {
                                        if (hasStarterTemplates) {
                                            Button(
                                                onClick = { onSeedInitialData(activeUnit.id, activeUnit.name) },
                                                enabled = !isBusy,
                                                modifier = Modifier.testTag("seed_pocket_book_button")
                                            ) {
                                                Text("Muat Template SOP Unit ${activeUnit.name}")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { showAddSectionDialog = true },
                                            enabled = !isBusy
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tambah Area / SOP Unit ${activeUnit.name}")
                                        }
                                    }
                                }
                            }
                        }
                    } else if (filteredSections.isEmpty()) {
                        item(key = "no_match", contentType = "no_match") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                            ) {
                                Text(
                                    text = "Tidak ada bagian di Unit ${activeUnit.name} yang cocok dengan pencarian \"$searchQuery\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        adaptiveGridItems(
                            items = filteredSections,
                            columns = metrics.gridColumns,
                            spacing = metrics.cardSpacing,
                            key = { it.id },
                            contentType = "section_card"
                        ) { section ->
                            PocketBookSectionCard(
                                section = section,
                                canModifyData = canModifyData,
                                onClick = { onSelectSection(section.id) },
                                onEdit = { editingMetaSection = section },
                                onDelete = { deletingSection = section }
                            )
                        }
                    }
                }
                }
            }
        }

        if (canModifyData) {
            FloatingActionButton(
                onClick = { showAddSectionDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_pocket_section_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah SOP / Area di Unit ${activeUnit.name}")
            }
        }
    }

    // --- SECTION CRUD DIALOGS ---

    if (showAddSectionDialog) {
        val nextOrder = (sectionsState as? UiState.Success)?.data
            ?.count { it.unitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM } == activeUnit.id }
            ?.toLong() ?: 0L
        SectionMetaDialog(
            dialogTitle = "Tambah Area / SOP (${activeUnit.name})",
            initialTitle = "",
            initialSubtitle = "",
            initialCategory = SectionCategory.LANTAI,
            initialSortOrder = nextOrder,
            initialUnitId = activeUnit.id,
            units = units,
            onDismiss = { showAddSectionDialog = false },
            onConfirm = { title, subtitle, category, order, unitId ->
                showAddSectionDialog = false
                onAddSection(title, subtitle, category, order, unitId)
            }
        )
    }

    editingMetaSection?.let { sec ->
        SectionMetaDialog(
            dialogTitle = "Edit Info Bagian",
            initialTitle = sec.title,
            initialSubtitle = sec.subtitle,
            initialCategory = sec.parsedCategory,
            initialSortOrder = sec.sortOrder,
            initialUnitId = sec.unitId.ifBlank { DefaultOperationalUnits.UNIT_SATPAM },
            units = units,
            onDismiss = { editingMetaSection = null },
            onConfirm = { title, subtitle, category, order, unitId ->
                editingMetaSection = null
                onEditSectionMeta(sec, title, subtitle, category, order, unitId)
            }
        )
    }

    deletingSection?.let { sec ->
        AlertDialog(
            onDismissRequest = { deletingSection = null },
            title = { Text("Hapus ${sec.title}?") },
            text = {
                Text("Seluruh teks, gambar, dan video di dalam \"${sec.title}\" akan dihapus untuk semua pengguna secara langsung.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingSection = null
                        onDeleteSection(sec)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSection = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // --- UNIT CRUD DIALOGS (SAPUTRAGADEL@GMAIL.COM / ALL-UNITS ADMIN ONLY) ---

    if (showUnitManagerDialog && canModifyData && hasAllUnitsAccess) {
        UnitManagerDialog(
            units = units,
            isBusy = isBusy,
            onDismiss = { showUnitManagerDialog = false },
            onAddClick = {
                showUnitManagerDialog = false
                showAddUnitDialog = true
            },
            onEditClick = { unit ->
                showUnitManagerDialog = false
                editingUnit = unit
            },
            onDeleteClick = { unit ->
                showUnitManagerDialog = false
                deletingUnit = unit
            }
        )
    }

    if (showAddUnitDialog && canModifyData && hasAllUnitsAccess) {
        UnitEditorDialog(
            dialogTitle = "Tambah Unit Operasional Baru",
            initialName = "",
            initialDescription = "",
            initialRules = "",
            initialSortOrder = units.size.toLong(),
            onDismiss = { showAddUnitDialog = false },
            onConfirm = { name, desc, rules, order ->
                showAddUnitDialog = false
                onAddUnit(name, desc, rules, order)
            }
        )
    }

    editingUnit?.let { unit ->
        if (canModifyData) {
            UnitEditorDialog(
                dialogTitle = "Edit Unit & Aturan ${unit.name}",
                initialName = unit.name,
                initialDescription = unit.description,
                initialRules = unit.rules,
                initialSortOrder = unit.sortOrder,
                onDismiss = { editingUnit = null },
                onConfirm = { name, desc, rules, order ->
                    editingUnit = null
                    onUpdateUnit(unit.id, name, desc, rules, order)
                }
            )
        }
    }

    deletingUnit?.let { unit ->
        if (canModifyData && hasAllUnitsAccess) {
            DeleteUnitConfirmDialog(
                unit = unit,
                onDismiss = { deletingUnit = null },
                onConfirm = {
                    deletingUnit = null
                    onDeleteUnit(unit)
                }
            )
        }
    }
}

@Composable
private fun PocketBookHeroCard(unitName: String, sectionCount: Int) {
    val context = LocalContext.current
    val bannerRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_hospital_patrol_banner_1796989261047)
            .crossfade(180)
            .build()
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = bannerRequest,
                contentDescription = stringResource(R.string.cd_hospital_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                SecurityNavy.copy(alpha = 0.92f),
                                SecurityNavy.copy(alpha = 0.60f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MedicalTeal.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = "BUKU SAKU • UNIT $unitName",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCCFBF1),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Column {
                    Text(
                        text = "RS Mitra Plumbon Patrol",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "$sectionCount SOP / area di Unit $unitName • Teks Word, Gambar & Video",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PocketBookSectionCard(
    section: PocketBookSection,
    canModifyData: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconAndAccent = remember(section.title, section.category) {
        val upper = section.title.uppercase()
        when {
            upper.contains("IGD") || upper.contains("AMBULAN") -> Icons.Filled.LocalHospital to FireCrimson
            upper.contains("LOBBY") || upper.contains("GERBANG") -> Icons.Filled.MeetingRoom to MedicalTeal
            upper.contains("ZENAZAH") || upper.contains("JENAZAH") -> Icons.Filled.Apartment to PatrolAmber
            section.parsedCategory == SectionCategory.LANTAI -> Icons.Filled.Layers to SecurityNavy
            else -> Icons.Filled.MenuBook to MedicalTeal
        }
    }
    val (textCount, imgCount, vidCount) = remember(section.blocks) {
        var t = 0
        var i = 0
        var v = 0
        for (b in section.blocks) {
            when (b.blockType) {
                RichBlockType.TEXT -> t++
                RichBlockType.IMAGE -> i++
                RichBlockType.VIDEO -> v++
            }
        }
        Triple(t, i, v)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("pocket_section_card_${section.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconAndAccent.second.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconAndAccent.first,
                    contentDescription = null,
                    tint = iconAndAccent.second,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (section.subtitle.isNotBlank()) {
                    Text(
                        text = section.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaBadge(Icons.Filled.TextSnippet, "$textCount Teks")
                    if (imgCount > 0) MediaBadge(Icons.Filled.Image, "$imgCount Foto")
                    if (vidCount > 0) MediaBadge(Icons.Filled.Videocam, "$vidCount Video")
                }
            }
            if (canModifyData) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.cd_edit),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MediaBadge(icon: ImageVector, label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SectionMetaDialog(
    dialogTitle: String,
    initialTitle: String,
    initialSubtitle: String,
    initialCategory: SectionCategory,
    initialSortOrder: Long,
    initialUnitId: String,
    units: List<OperationalUnit>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, SectionCategory, Long, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var subtitle by remember { mutableStateOf(initialSubtitle) }
    var category by remember { mutableStateOf(initialCategory) }
    var selectedUnitId by remember { mutableStateOf(initialUnitId) }
    var orderText by remember { mutableStateOf(initialSortOrder.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih Unit Pemilik SOP / Aturan:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(units, key = { it.id }) { unit ->
                        FilterChip(
                            selected = selectedUnitId == unit.id,
                            onClick = { selectedUnitId = unit.id },
                            label = { Text(unit.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Lantai / Area (cth: LANTAI 5, POS PARKIR)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Keterangan Singkat") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Urutan Tampil (Angka)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isNotEmpty()) {
                        onConfirm(
                            cleanTitle,
                            subtitle.trim(),
                            category,
                            orderText.toLongOrNull() ?: 0L,
                            selectedUnitId
                        )
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
