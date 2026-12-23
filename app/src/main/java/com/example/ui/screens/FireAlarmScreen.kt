package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FireExtinguisher
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import com.example.data.FireSafetyInventorySummary
import com.example.data.UiState
import com.example.ui.responsive.AdaptiveContainer
import com.example.ui.responsive.adaptiveGridItems
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.FireCrimsonDark
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy
import com.example.util.FireAlarmAlertImageGenerator
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FireAlarmScreen(
    floorsState: UiState<List<FireAlarmFloor>>,
    canModifyData: Boolean,
    isBusy: Boolean,
    listState: LazyListState = rememberLazyListState(),
    topOverlayPadding: Dp = 12.dp,
    onSeedInitialData: () -> Unit,
    onAddFloor: (Long, String, String, List<FireAlarmZone>) -> Unit,
    onUpdateFloor: (FireAlarmFloor, Long, String, String, List<FireAlarmZone>, String) -> Unit,
    onDeleteFloor: (FireAlarmFloor) -> Unit,
    onNotify: (String) -> Unit = {},
    onShareAlertPhotoToWhatsApp: ((FireAlarmFloor, FireAlarmZone) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSharingAlertPhoto by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedAlertFloorId by remember { mutableStateOf<String?>(null) }
    var selectedAlertZoneId by remember { mutableStateOf<String?>(null) }
    var expandedFloorIds by remember { mutableStateOf(setOf<String>()) }

    var showAddFloorDialog by remember { mutableStateOf(false) }
    var editingFloor by remember { mutableStateOf<FireAlarmFloor?>(null) }
    var deletingFloor by remember { mutableStateOf<FireAlarmFloor?>(null) }
    var addingZoneForFloor by remember { mutableStateOf<FireAlarmFloor?>(null) }
    var editingZonePair by remember { mutableStateOf<Pair<FireAlarmFloor, FireAlarmZone>?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (floorsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = FireCrimson)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Memuat peta Zona Fire Alarm...")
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
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = floorsState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val floors = floorsState.data
                val inventorySummary = remember(floors) { FireSafetyInventorySummary.fromFloors(floors) }
                val totalZones = inventorySummary.zoneCount
                val alertFloor = remember(floors, selectedAlertFloorId) {
                    floors.firstOrNull { it.id == selectedAlertFloorId } ?: floors.firstOrNull()
                }
                val alertZone = remember(alertFloor, selectedAlertZoneId) {
                    alertFloor?.zones?.firstOrNull { it.zoneId == selectedAlertZoneId }
                }

                val filteredFloors = remember(floors, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) floors
                    else floors.filter { f ->
                        f.floorName.lowercase().contains(q) ||
                            f.description.lowercase().contains(q) ||
                            f.zones.any { z ->
                                z.zoneLabel.lowercase().contains(q) ||
                                    "zona ${z.zoneNumber}".contains(q) ||
                                    z.notes.lowercase().contains(q) ||
                                    z.rooms.any { r -> r.lowercase().contains(q) } ||
                                    ("apar".contains(q) && z.safeAparCount > 0L) ||
                                    (("hidran".contains(q) || "hydrant".contains(q)) && z.safeHydrantCount > 0L) ||
                                    ("evakuasi".contains(q) && z.safeEvacuationRouteCount > 0L)
                            }
                    }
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
                    // Hero Fire Safety Blueprint Banner
                    item(key = "fire_hero", contentType = "fire_hero") {
                        FireAlarmHeroBanner(
                            floorCount = floors.size,
                            totalZones = totalZones
                        )
                    }

                    // Overall Building & Per-Floor APAR / Hidran / Jalur Evakuasi Summary
                    if (floors.isNotEmpty()) {
                        item(key = "fire_safety_summary", contentType = "fire_safety_summary") {
                            FireSafetyOverallSummaryCard(
                                summary = inventorySummary,
                                floors = floors
                            )
                        }
                    }

                    val shareZonePhoto: (FireAlarmFloor, FireAlarmZone) -> Unit = { floor, zone ->
                        if (onShareAlertPhotoToWhatsApp != null) {
                            onShareAlertPhotoToWhatsApp(floor, zone)
                        } else if (!isSharingAlertPhoto) {
                            scope.launch {
                                isSharingAlertPhoto = true
                                try {
                                    FireAlarmAlertImageGenerator
                                        .shareAlertPhotoToWhatsApp(context, floor, zone)
                                        .onFailure { err ->
                                            onNotify(
                                                err.localizedMessage
                                                    ?: "Gagal mengirim foto alarm ke WhatsApp."
                                            )
                                        }
                                } finally {
                                    isSharingAlertPhoto = false
                                }
                            }
                        }
                    }

                    // Instant Emergency Alarm Locator Panel
                    if (floors.isNotEmpty()) {
                        item(key = "quick_locator", contentType = "quick_locator") {
                            QuickAlarmLocatorCard(
                                floors = floors,
                                selectedFloor = alertFloor,
                                selectedZone = alertZone,
                                isSharingPhoto = isSharingAlertPhoto,
                                onSelectFloor = { floor ->
                                    selectedAlertFloorId = floor.id
                                    selectedAlertZoneId = null
                                },
                                onSelectZone = { zone ->
                                    selectedAlertZoneId = if (selectedAlertZoneId == zone.zoneId) null else zone.zoneId
                                },
                                onSharePhotoToWhatsApp = shareZonePhoto
                            )
                        }
                    }

                    // Search Bar
                    item(key = "fire_search", contentType = "fire_search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari ruangan (cth: ICU, Farmasi, OK, Zona 4)...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fire_alarm_search_input")
                        )
                    }

                    if (floors.isEmpty()) {
                        item(key = "fire_empty", contentType = "fire_empty") {
                            Card(
                                shape = RoundedCornerShape(20.dp),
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
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = FireCrimson,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = "Data Zona Fire Alarm Belum Terisi",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (canModifyData) {
                                            "Muat langsung template Lantai 1–4 (masing-masing Zona 1–5 beserta daftar ruangan) atau tambah lantai baru."
                                        } else {
                                            "Menunggu Admin Utama (saputragadel@gmail.com) mengatur peta zona fire alarm. Perubahan akan tampil otomatis."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (canModifyData) {
                                        Button(
                                            onClick = onSeedInitialData,
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = FireCrimson),
                                            modifier = Modifier.testTag("seed_fire_alarm_button")
                                        ) {
                                            Text("Muat Template Lantai 1–4 (Zona 1–5)")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        adaptiveGridItems(
                            items = filteredFloors,
                            columns = metrics.maxTwoColumnGrid,
                            spacing = metrics.cardSpacing,
                            key = { it.id },
                            contentType = "fire_floor_card"
                        ) { floor ->
                            val isExpanded = searchQuery.isNotBlank() ||
                                expandedFloorIds.contains(floor.id)

                            FireFloorCard(
                                floor = floor,
                                searchQuery = searchQuery,
                                expanded = isExpanded,
                                canModifyData = canModifyData,
                                isSharingPhoto = isSharingAlertPhoto,
                                onToggleExpand = {
                                    expandedFloorIds = if (expandedFloorIds.contains(floor.id)) {
                                        expandedFloorIds - floor.id
                                    } else {
                                        expandedFloorIds + floor.id
                                    }
                                },
                                onEditFloor = { editingFloor = floor },
                                onDeleteFloor = { deletingFloor = floor },
                                onAddZone = { addingZoneForFloor = floor },
                                onEditZone = { zone -> editingZonePair = floor to zone },
                                onShareZonePhoto = { zone -> shareZonePhoto(floor, zone) },
                                onDeleteZone = { zone ->
                                    val updatedZones = floor.zones.filterNot { it.zoneId == zone.zoneId }
                                    onUpdateFloor(
                                        floor,
                                        floor.floorNumber,
                                        floor.floorName,
                                        floor.description,
                                        updatedZones,
                                        "${zone.zoneLabel} pada ${floor.floorName} dihapus."
                                    )
                                }
                            )
                        }
                    }
                }
                }
            }
        }

        if (canModifyData) {
            FloatingActionButton(
                onClick = { showAddFloorDialog = true },
                containerColor = FireCrimson,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_fire_floor_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Lantai Fire Alarm")
            }
        }
    }

    if (showAddFloorDialog) {
        val nextNum = ((floorsState as? UiState.Success)?.data?.maxOfOrNull { it.floorNumber } ?: 0L) + 1L
        FloorEditorDialog(
            dialogTitle = "Tambah Lantai Fire Alarm",
            initialNumber = nextNum,
            initialName = "LANTAI $nextNum",
            initialDescription = "",
            onDismiss = { showAddFloorDialog = false },
            onConfirm = { num, name, desc ->
                showAddFloorDialog = false
                val defaultStarterZones = (1L..5L).map { z ->
                    FireAlarmZone(
                        zoneId = "z_${UUID.randomUUID().toString().take(8)}",
                        zoneNumber = z,
                        zoneLabel = "ZONA $z",
                        rooms = listOf("Ruangan Zona $z"),
                        notes = ""
                    )
                }
                onAddFloor(num, name, desc, defaultStarterZones)
            }
        )
    }

    editingFloor?.let { floor ->
        FloorEditorDialog(
            dialogTitle = "Edit ${floor.floorName}",
            initialNumber = floor.floorNumber,
            initialName = floor.floorName,
            initialDescription = floor.description,
            onDismiss = { editingFloor = null },
            onConfirm = { num, name, desc ->
                editingFloor = null
                onUpdateFloor(floor, num, name, desc, floor.zones, "$name berhasil diperbarui.")
            }
        )
    }

    deletingFloor?.let { floor ->
        AlertDialog(
            onDismissRequest = { deletingFloor = null },
            title = { Text("Hapus ${floor.floorName}?") },
            text = { Text("Seluruh zona (${floor.zones.size} zona) dan ruangan pada ${floor.floorName} akan dihapus permanen untuk semua pengguna.") },
            confirmButton = {
                Button(
                    onClick = {
                        deletingFloor = null
                        onDeleteFloor(floor)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FireCrimson)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingFloor = null }) { Text("Batal") }
            }
        )
    }

    addingZoneForFloor?.let { floor ->
        val nextZoneNum = (floor.zones.maxOfOrNull { it.zoneNumber } ?: 0L) + 1L
        ZoneEditorDialog(
            dialogTitle = "Tambah Zona pada ${floor.floorName}",
            initialZone = FireAlarmZone(
                zoneId = "z_${UUID.randomUUID().toString().take(8)}",
                zoneNumber = nextZoneNum,
                zoneLabel = "ZONA $nextZoneNum",
                rooms = emptyList(),
                notes = ""
            ),
            onDismiss = { addingZoneForFloor = null },
            onSave = { newZone ->
                addingZoneForFloor = null
                val updated = (floor.zones + newZone).sortedBy { it.zoneNumber }
                onUpdateFloor(
                    floor,
                    floor.floorNumber,
                    floor.floorName,
                    floor.description,
                    updated,
                    "${newZone.zoneLabel} ditambahkan ke ${floor.floorName}."
                )
            }
        )
    }

    editingZonePair?.let { (floor, zone) ->
        ZoneEditorDialog(
            dialogTitle = "Edit ${zone.zoneLabel} • ${floor.floorName}",
            initialZone = zone,
            onDismiss = { editingZonePair = null },
            onSave = { updatedZone ->
                editingZonePair = null
                val updated = floor.zones.map { if (it.zoneId == zone.zoneId) updatedZone else it }
                    .sortedBy { it.zoneNumber }
                onUpdateFloor(
                    floor,
                    floor.floorNumber,
                    floor.floorName,
                    floor.description,
                    updated,
                    "${updatedZone.zoneLabel} pada ${floor.floorName} berhasil diperbarui."
                )
            }
        )
    }
}

@Composable
private fun FireAlarmHeroBanner(floorCount: Int, totalZones: Int) {
    val context = LocalContext.current
    val bannerRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_fire_alarm_banner_1796989261118)
            .crossfade(180)
            .build()
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = bannerRequest,
                contentDescription = stringResource(R.string.cd_fire_alarm_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                FireCrimsonDark.copy(alpha = 0.90f),
                                SecurityNavy.copy(alpha = 0.72f)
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
                    color = Color.White.copy(alpha = 0.2f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "MODE ZONA FIRE ALARM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Column {
                    Text(
                        text = "Detektor Titik Kebakaran Gedung",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "$floorCount Lantai • $totalZones Zona Terpetakan",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAlarmLocatorCard(
    floors: List<FireAlarmFloor>,
    selectedFloor: FireAlarmFloor?,
    selectedZone: FireAlarmZone?,
    isSharingPhoto: Boolean,
    onSelectFloor: (FireAlarmFloor) -> Unit,
    onSelectZone: (FireAlarmZone) -> Unit,
    onSharePhotoToWhatsApp: (FireAlarmFloor, FireAlarmZone) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, FireCrimson.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(FireCrimson.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = FireCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "CEK CEPAT LOKASI ALARM",
                        style = MaterialTheme.typography.titleSmall,
                        color = FireCrimson,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pilih Lantai & Nomor Zona dari panel fire alarm",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Step 1: Floor chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(floors, key = { it.id }) { floor ->
                    FilterChip(
                        selected = selectedFloor?.id == floor.id,
                        onClick = { onSelectFloor(floor) },
                        label = { Text(floor.floorName, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SecurityNavy,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("alarm_floor_chip_${floor.floorNumber}")
                    )
                }
            }

            // Step 2: Zone chips for selected floor
            if (selectedFloor != null && selectedFloor.zones.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedFloor.zones, key = { it.zoneId }) { zone ->
                        FilterChip(
                            selected = selectedZone?.zoneId == zone.zoneId,
                            onClick = { onSelectZone(zone) },
                            label = {
                                Text(
                                    text = zone.zoneLabel,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FireCrimson,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("alarm_zone_chip_${zone.zoneNumber}")
                        )
                    }
                }
            }

            // Result Alert Box when a Zone is tapped!
            AnimatedVisibility(
                visible = selectedFloor != null && selectedZone != null,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 190)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 140))
            ) {
                if (selectedFloor != null && selectedZone != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = FireCrimson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alarm_result_alert_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LOKASI KEBAKARAN TERDETEKSI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFDE68A),
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "${selectedFloor.floorName} • ${selectedZone.zoneLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                selectedZone.rooms.forEach { room ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MeetingRoom,
                                                contentDescription = null,
                                                tint = FireCrimson,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = room,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = SecurityNavy,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            SafetyCounterBadgesRow(
                                aparCount = selectedZone.safeAparCount,
                                hydrantCount = selectedZone.safeHydrantCount,
                                evacuationRouteCount = selectedZone.safeEvacuationRouteCount,
                                onDarkSurface = true,
                                tagPrefix = "alert_zone"
                            )

                            if (selectedZone.notes.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.22f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.FireExtinguisher,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = selectedZone.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { onSharePhotoToWhatsApp(selectedFloor, selectedZone) },
                                enabled = !isSharingPhoto,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF15803D),
                                    disabledContainerColor = Color.White.copy(alpha = 0.72f),
                                    disabledContentColor = Color(0xFF15803D).copy(alpha = 0.7f)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("alarm_share_photo_wa_button")
                            ) {
                                if (isSharingPhoto) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF15803D),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Menyiapkan Foto...",
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoCamera,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Kirim Foto ke WhatsApp",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FireFloorCard(
    floor: FireAlarmFloor,
    searchQuery: String,
    expanded: Boolean,
    canModifyData: Boolean,
    isSharingPhoto: Boolean,
    onToggleExpand: () -> Unit,
    onEditFloor: () -> Unit,
    onDeleteFloor: () -> Unit,
    onAddZone: () -> Unit,
    onEditZone: (FireAlarmZone) -> Unit,
    onShareZonePhoto: (FireAlarmZone) -> Unit,
    onDeleteZone: (FireAlarmZone) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleZones = remember(floor.zones, floor.floorName, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            floor.zones
        } else {
            floor.zones.filter { z ->
                floor.floorName.lowercase().contains(q) ||
                    z.zoneLabel.lowercase().contains(q) ||
                    "zona ${z.zoneNumber}".contains(q) ||
                    z.notes.lowercase().contains(q) ||
                    z.rooms.any { it.lowercase().contains(q) } ||
                    ("apar".contains(q) && z.safeAparCount > 0L) ||
                    (("hidran".contains(q) || "hydrant".contains(q)) && z.safeHydrantCount > 0L) ||
                    ("evakuasi".contains(q) && z.safeEvacuationRouteCount > 0L)
            }
        }
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "fire_floor_chevron_${floor.id}"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("fire_floor_card_${floor.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("fire_floor_header_${floor.id}"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SecurityNavy,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "L${floor.floorNumber}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = floor.floorName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = floor.description.ifBlank { "${floor.zones.size} Zona Fire Alarm" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canModifyData) {
                        IconButton(
                            onClick = onEditFloor,
                            modifier = Modifier.testTag("edit_floor_${floor.id}")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit lantai",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDeleteFloor,
                            modifier = Modifier.testTag("delete_floor_${floor.id}")
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Hapus lantai",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                    )
                }

                // Per-Floor automatic count summary (visible even when collapsed)
                SafetyCounterBadgesRow(
                    aparCount = floor.totalAparCount,
                    hydrantCount = floor.totalHydrantCount,
                    evacuationRouteCount = floor.totalEvacuationRouteCount,
                    tagPrefix = "floor_${floor.id}"
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 190)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider()

                    visibleZones.forEach { zone ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("zone_card_${zone.zoneId}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = FireCrimson
                                    ) {
                                        Text(
                                            text = zone.zoneLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onShareZonePhoto(zone) },
                                            enabled = !isSharingPhoto,
                                            modifier = Modifier.testTag("share_zone_photo_${zone.zoneId}")
                                        ) {
                                            Icon(
                                                Icons.Filled.PhotoCamera,
                                                contentDescription = "Kirim foto ${zone.zoneLabel} ke WhatsApp",
                                                tint = Color(0xFF15803D),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (canModifyData) {
                                            IconButton(
                                                onClick = { onEditZone(zone) },
                                                modifier = Modifier.testTag("edit_zone_${zone.zoneId}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Edit,
                                                    contentDescription = "Edit zona",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteZone(zone) },
                                                modifier = Modifier.testTag("delete_zone_${zone.zoneId}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Hapus zona",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Per-Zone APAR, Hidran, Jalur Evakuasi counts
                                SafetyCounterBadgesRow(
                                    aparCount = zone.safeAparCount,
                                    hydrantCount = zone.safeHydrantCount,
                                    evacuationRouteCount = zone.safeEvacuationRouteCount,
                                    tagPrefix = "zone_${zone.zoneId}"
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (zone.rooms.isEmpty()) {
                                        Text(
                                            text = "Belum ada ruangan terdaftar",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        zone.rooms.forEach { room ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Text(
                                                    text = room,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (zone.notes.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.FireExtinguisher,
                                            contentDescription = null,
                                            tint = PatrolAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = zone.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (canModifyData) {
                        OutlinedButton(
                            onClick = onAddZone,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_zone_button_${floor.id}")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Zona Baru di ${floor.floorName}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloorEditorDialog(
    dialogTitle: String,
    initialNumber: Long,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String) -> Unit
) {
    var numberText by remember { mutableStateOf(initialNumber.toString()) }
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = numberText,
                    onValueChange = { numberText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("Nomor Urut Lantai (cth: 1, 2, 3, 4, 5)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Lantai (cth: LANTAI 5 / BASEMENT)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Keterangan Area Lantai") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(numberText.toLongOrNull() ?: initialNumber, name.trim(), description.trim())
                },
                enabled = name.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZoneEditorDialog(
    dialogTitle: String,
    initialZone: FireAlarmZone,
    onDismiss: () -> Unit,
    onSave: (FireAlarmZone) -> Unit
) {
    var zoneNumText by remember { mutableStateOf(initialZone.zoneNumber.toString()) }
    var zoneLabel by remember { mutableStateOf(initialZone.zoneLabel) }
    var rooms by remember { mutableStateOf(initialZone.rooms) }
    var newRoomInput by remember { mutableStateOf("") }
    var aparCount by remember { mutableStateOf(initialZone.safeAparCount) }
    var hydrantCount by remember { mutableStateOf(initialZone.safeHydrantCount) }
    var evacuationRouteCount by remember { mutableStateOf(initialZone.safeEvacuationRouteCount) }
    var notes by remember { mutableStateOf(initialZone.notes) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 720.dp)
                .testTag("zone_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = zoneNumText,
                            onValueChange = {
                                val clean = it.filter { ch -> ch.isDigit() }
                                zoneNumText = clean
                                if (clean.isNotEmpty() && zoneLabel.startsWith("ZONA ")) {
                                    zoneLabel = "ZONA $clean"
                                }
                            },
                            label = { Text("No. Zona") },
                            singleLine = true,
                            modifier = Modifier.weight(0.4f)
                        )
                        OutlinedTextField(
                            value = zoneLabel,
                            onValueChange = { zoneLabel = it },
                            label = { Text("Label Zona") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                    }

                    Text(
                        text = "Daftar Ruangan (Bisa lebih dari 1 ruangan)",
                        style = MaterialTheme.typography.labelMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newRoomInput,
                            onValueChange = { newRoomInput = it },
                            placeholder = { Text("Nama ruangan (cth: Ruang ICU)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val clean = newRoomInput.trim()
                                if (clean.isNotEmpty()) {
                                    rooms = rooms + clean
                                    newRoomInput = ""
                                }
                            },
                            enabled = newRoomInput.isNotBlank()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Tambah ruangan")
                        }
                    }

                    if (rooms.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rooms.forEachIndexed { idx, roomName ->
                                InputChip(
                                    selected = true,
                                    onClick = { rooms = rooms.filterIndexed { i, _ -> i != idx } },
                                    label = { Text(roomName) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Hapus $roomName",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Jumlah Sarana Proteksi Kebakaran di Zona Ini",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    SafetyCounterStepperField(
                        label = "Jumlah APAR",
                        value = aparCount,
                        accentColor = FireCrimson,
                        icon = Icons.Filled.FireExtinguisher,
                        tagPrefix = "zone_apar",
                        onValueChange = { aparCount = it }
                    )

                    SafetyCounterStepperField(
                        label = "Jumlah Hidran",
                        value = hydrantCount,
                        accentColor = MaterialTheme.colorScheme.primary,
                        icon = Icons.Filled.WaterDrop,
                        tagPrefix = "zone_hydrant",
                        onValueChange = { hydrantCount = it }
                    )

                    SafetyCounterStepperField(
                        label = "Jalur Evakuasi",
                        value = evacuationRouteCount,
                        accentColor = MedicalTeal,
                        icon = Icons.AutoMirrored.Filled.DirectionsRun,
                        tagPrefix = "zone_evac",
                        onValueChange = { evacuationRouteCount = it }
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan Tambahan (Lokasi APAR / Hidran / Jalur Evakuasi)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalRooms = if (newRoomInput.isNotBlank()) rooms + newRoomInput.trim() else rooms
                            val zNum = zoneNumText.toLongOrNull() ?: initialZone.zoneNumber
                            onSave(
                                FireAlarmZone(
                                    zoneId = initialZone.zoneId.ifBlank { "z_${UUID.randomUUID().toString().take(8)}" },
                                    zoneNumber = zNum.coerceAtLeast(1L),
                                    zoneLabel = zoneLabel.trim().ifBlank { "ZONA $zNum" },
                                    rooms = finalRooms,
                                    notes = notes.trim(),
                                    aparCount = aparCount.coerceIn(0L, 999L),
                                    hydrantCount = hydrantCount.coerceIn(0L, 999L),
                                    evacuationRouteCount = evacuationRouteCount.coerceIn(0L, 999L)
                                )
                            )
                        },
                        enabled = zoneLabel.isNotBlank(),
                        modifier = Modifier.testTag("zone_editor_save_button")
                    ) { Text("Simpan Zona") }
                }
            }
        }
    }
}
