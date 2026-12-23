package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.EmergencyContact
import com.example.data.EmergencyContactCategory
import com.example.data.UiState
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy
import com.example.ui.theme.SecurityNavyLight

@Composable
fun EmergencyContactsScreen(
    contactsState: UiState<List<EmergencyContact>>,
    canModifyData: Boolean,
    isBusy: Boolean,
    listState: LazyListState = rememberLazyListState(),
    topOverlayPadding: Dp = 12.dp,
    onSeedDefaultContacts: () -> Unit,
    onAddContact: (
        name: String,
        phoneNumber: String,
        alternatePhone: String,
        category: EmergencyContactCategory,
        unitOrAgency: String,
        addressOrLocation: String,
        notes: String,
        pinned: Boolean,
        sortOrder: Long
    ) -> Unit,
    onUpdateContact: (
        contactId: String,
        name: String,
        phoneNumber: String,
        alternatePhone: String,
        category: EmergencyContactCategory,
        unitOrAgency: String,
        addressOrLocation: String,
        notes: String,
        pinned: Boolean,
        sortOrder: Long
    ) -> Unit,
    onDeleteContact: (EmergencyContact) -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var deletingContact by remember { mutableStateOf<EmergencyContact?>(null) }

    val selectedCategory = remember(selectedCategoryName) {
        selectedCategoryName?.let { raw ->
            EmergencyContactCategory.entries.firstOrNull { it.name == raw }
        }
    }

    val allContacts = remember(contactsState) {
        (contactsState as? UiState.Success)?.data.orEmpty()
    }
    val pinnedCount = remember(allContacts) { allContacts.count { it.pinned } }

    val filteredContacts = remember(allContacts, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        allContacts.filter { contact ->
            val matchesCategory = selectedCategory == null || contact.parsedCategory == selectedCategory
            val matchesQuery = q.isEmpty() ||
                contact.name.lowercase().contains(q) ||
                contact.phoneNumber.lowercase().contains(q) ||
                contact.alternatePhone.lowercase().contains(q) ||
                contact.unitOrAgency.lowercase().contains(q) ||
                contact.addressOrLocation.lowercase().contains(q) ||
                contact.notes.lowercase().contains(q) ||
                contact.parsedCategory.label.lowercase().contains(q)
            matchesCategory && matchesQuery
        }
    }

    val categoryCounts = remember(allContacts) {
        EmergencyContactCategory.entries.associateWith { cat ->
            allContacts.count { it.parsedCategory == cat }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("emergency_contacts_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topOverlayPadding,
                bottom = if (canModifyData) 104.dp else 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "contacts_hero") {
                ContactsHeroBanner(
                    totalContacts = allContacts.size,
                    pinnedContacts = pinnedCount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }

            item(key = "contacts_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text("Cari Damkar, Polsek, nomor, atau instansi...")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Cari kontak"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("contact_search_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Hapus pencarian"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .testTag("contact_search_input")
                )
            }

            item(key = "contacts_category_filters") {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "cat_all") {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategoryName = null },
                            label = { Text("Semua (${allContacts.size})") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.ContactPhone,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("contact_filter_ALL")
                        )
                    }
                    items(EmergencyContactCategory.entries, key = { it.name }) { cat ->
                        val count = categoryCounts[cat] ?: 0
                        val accent = categoryAccentColor(cat)
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategoryName = if (selectedCategory == cat) null else cat.name
                            },
                            label = { Text("${cat.label} ($count)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.16f),
                                selectedLabelColor = accent,
                                selectedLeadingIconColor = accent
                            ),
                            modifier = Modifier.testTag("contact_filter_${cat.name}")
                        )
                    }
                }
            }

            when (contactsState) {
                is UiState.Loading -> {
                    item(key = "contacts_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Memuat daftar kontak penting...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "contacts_error") {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        ) {
                            Text(
                                text = contactsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    if (allContacts.isEmpty()) {
                        item(key = "contacts_empty_initial") {
                            EmptyContactsCard(
                                canModifyData = canModifyData,
                                isBusy = isBusy,
                                onSeedDefaultContacts = onSeedDefaultContacts,
                                onOpenAddContact = { showAddDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                            )
                        }
                    } else if (filteredContacts.isEmpty()) {
                        item(key = "contacts_empty_filtered") {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Tidak ada kontak yang cocok",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Ubah kata kunci pencarian atau pilih kategori lain.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            searchQuery = ""
                                            selectedCategoryName = null
                                        },
                                        modifier = Modifier.testTag("contact_reset_filter_button")
                                    ) {
                                        Text("Reset Filter")
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredContacts, key = { it.id }) { contact ->
                            EmergencyContactCard(
                                contact = contact,
                                canModifyData = canModifyData,
                                onCall = { number ->
                                    openPhoneDialer(context, number, onNotify)
                                },
                                onWhatsApp = { waNumber ->
                                    openWhatsAppChat(context, waNumber, onNotify)
                                },
                                onCopy = {
                                    copyPhoneToClipboard(context, contact, onNotify)
                                },
                                onShare = {
                                    shareContactText(context, contact, onNotify)
                                },
                                onEdit = { editingContact = contact },
                                onDelete = { deletingContact = contact },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                            )
                        }
                    }
                }
            }
        }

        if (canModifyData) {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Tambah Kontak") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_contact_fab")
            )
        }
    }

    if (showAddDialog) {
        EmergencyContactEditorDialog(
            title = "Tambah Kontak Penting",
            initialContact = null,
            nextSortOrder = (allContacts.maxOfOrNull { it.sortOrder } ?: 0L) + 1L,
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, altPhone, category, agency, address, notes, pinned, sortOrder ->
                showAddDialog = false
                onAddContact(name, phone, altPhone, category, agency, address, notes, pinned, sortOrder)
            }
        )
    }

    editingContact?.let { target ->
        EmergencyContactEditorDialog(
            title = "Edit Kontak Penting",
            initialContact = target,
            nextSortOrder = target.sortOrder,
            isBusy = isBusy,
            onDismiss = { editingContact = null },
            onSave = { name, phone, altPhone, category, agency, address, notes, pinned, sortOrder ->
                val targetId = target.id
                editingContact = null
                onUpdateContact(targetId, name, phone, altPhone, category, agency, address, notes, pinned, sortOrder)
            }
        )
    }

    deletingContact?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingContact = null },
            title = { Text("Hapus Kontak Penting?") },
            text = {
                Text(
                    "Kontak \"${target.name}\" (${target.phoneNumber}) akan dihapus dari seluruh perangkat RSMPP."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = target
                        deletingContact = null
                        onDeleteContact(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FireCrimson),
                    modifier = Modifier.testTag("contact_confirm_delete_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingContact = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun ContactsHeroBanner(
    totalContacts: Int,
    pinnedContacts: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(SecurityNavy, SecurityNavyLight)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = FireCrimson,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ContactPhone,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kontak Penting & Darurat",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Damkar, Polsek, Ambulans, PLN & Internal RSMPP",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HeroMetricPill(
                        label = "$totalContacts Kontak Tersimpan",
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White
                    )
                    HeroMetricPill(
                        label = "$pinnedContacts Prioritas",
                        containerColor = FireCrimson.copy(alpha = 0.85f),
                        contentColor = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun EmptyContactsCard(
    canModifyData: Boolean,
    isBusy: Boolean,
    onSeedDefaultContacts: () -> Unit,
    onOpenAddContact: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = FireCrimson.copy(alpha = 0.12f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.ContactPhone,
                        contentDescription = null,
                        tint = FireCrimson,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = "Belum Ada Kontak Penting",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Catat nomor darurat seperti Damkar, Polsek, Ambulans, PLN, dan Pos Keamanan agar seluruh petugas bisa menghubungi dengan cepat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (canModifyData) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onSeedDefaultContacts,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("seed_contacts_button")
                ) {
                    Text("Muat Daftar Kontak Darurat Standar")
                }
                OutlinedButton(
                    onClick = onOpenAddContact,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Kontak Manual")
                }
            }
        }
    }
}

@Composable
private fun EmergencyContactCard(
    contact: EmergencyContact,
    canModifyData: Boolean,
    onCall: (String) -> Unit,
    onWhatsApp: (String) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = contact.parsedCategory
    val accent = categoryAccentColor(category)
    val waNumber = contact.whatsAppPhone

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (contact.pinned) 1.5.dp else 1.dp,
            color = if (contact.pinned) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (contact.pinned) 3.dp else 1.dp),
        modifier = modifier.testTag("contact_card_${contact.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = category.label,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (contact.pinned) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = FireCrimson.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Prioritas",
                                        tint = FireCrimson,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "PRIORITAS",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = FireCrimson
                                    )
                                }
                            }
                        }
                    }
                }

                if (canModifyData) {
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("contact_edit_${contact.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit kontak ${contact.name}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("contact_delete_${contact.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Hapus kontak ${contact.name}",
                                tint = FireCrimson,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Primary & Alternate Phone Block
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = contact.phoneNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (contact.alternatePhone.isNotBlank()) {
                        Text(
                            text = "Cadangan / WA: ${contact.alternatePhone}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Optional metadata rows (agency, location, notes)
            if (contact.unitOrAgency.isNotBlank() ||
                contact.addressOrLocation.isNotBlank() ||
                contact.notes.isNotBlank()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (contact.unitOrAgency.isNotBlank()) {
                        Text(
                            text = contact.unitOrAgency,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (contact.addressOrLocation.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = contact.addressOrLocation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (contact.notes.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Notes,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = contact.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Quick Action Row: Telepon, WhatsApp (if applicable), Salin, Bagikan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onCall(contact.dialablePhone.ifBlank { contact.phoneNumber }) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (category == EmergencyContactCategory.DARURAT) FireCrimson else MedicalTeal,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("contact_call_${contact.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Telepon", maxLines = 1)
                }

                if (waNumber.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onWhatsApp(waNumber) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("contact_wa_${contact.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = MedicalTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WA", maxLines = 1)
                    }
                }

                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("contact_copy_${contact.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Salin nomor ${contact.name}",
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("contact_share_${contact.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Bagikan kontak ${contact.name}",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmergencyContactEditorDialog(
    title: String,
    initialContact: EmergencyContact?,
    nextSortOrder: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        phoneNumber: String,
        alternatePhone: String,
        category: EmergencyContactCategory,
        unitOrAgency: String,
        addressOrLocation: String,
        notes: String,
        pinned: Boolean,
        sortOrder: Long
    ) -> Unit
) {
    var name by remember(initialContact) { mutableStateOf(initialContact?.name.orEmpty()) }
    var phoneNumber by remember(initialContact) { mutableStateOf(initialContact?.phoneNumber.orEmpty()) }
    var alternatePhone by remember(initialContact) { mutableStateOf(initialContact?.alternatePhone.orEmpty()) }
    var selectedCategory by remember(initialContact) {
        mutableStateOf(initialContact?.parsedCategory ?: EmergencyContactCategory.DARURAT)
    }
    var unitOrAgency by remember(initialContact) { mutableStateOf(initialContact?.unitOrAgency.orEmpty()) }
    var addressOrLocation by remember(initialContact) { mutableStateOf(initialContact?.addressOrLocation.orEmpty()) }
    var notes by remember(initialContact) { mutableStateOf(initialContact?.notes.orEmpty()) }
    var pinned by remember(initialContact) { mutableStateOf(initialContact?.pinned ?: true) }
    var sortOrderText by remember(initialContact, nextSortOrder) {
        mutableStateOf((initialContact?.sortOrder ?: nextSortOrder).toString())
    }

    val canSave = name.trim().isNotEmpty() && phoneNumber.trim().isNotEmpty() && !isBusy

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 720.dp)
                .testTag("contact_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80) },
                        label = { Text("Nama Kontak / Instansi *") },
                        placeholder = { Text("Contoh: Damkar Pos Plumbon / Polsek Patrol") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_name_input")
                    )

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it.take(40) },
                        label = { Text("Nomor Telepon Utama *") },
                        placeholder = { Text("Contoh: 113 atau 0231-321113") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_phone_input")
                    )

                    OutlinedTextField(
                        value = alternatePhone,
                        onValueChange = { alternatePhone = it.take(40) },
                        label = { Text("Nomor Cadangan / WhatsApp (Opsional)") },
                        placeholder = { Text("Contoh: 0812-3456-7890") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_alt_phone_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Kategori Kontak",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        EmergencyContactCategory.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { cat ->
                                    val isSelected = selectedCategory == cat
                                    val accent = categoryAccentColor(cat)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            accent.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        onClick = { selectedCategory = cat },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("contact_cat_${cat.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = categoryIcon(cat),
                                                contentDescription = null,
                                                tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = cat.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = unitOrAgency,
                        onValueChange = { unitOrAgency = it.take(80) },
                        label = { Text("Unit / Instansi (Opsional)") },
                        placeholder = { Text("Contoh: Dinas Pemadam Kebakaran Kab. Indramayu") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_agency_input")
                    )

                    OutlinedTextField(
                        value = addressOrLocation,
                        onValueChange = { addressOrLocation = it.take(160) },
                        label = { Text("Alamat / Lokasi Pos (Opsional)") },
                        placeholder = { Text("Contoh: Jl. Raya Pantura Patrol") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_address_input")
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(300) },
                        label = { Text("Catatan Operasional (Opsional)") },
                        placeholder = { Text("Contoh: Aktif 24 jam, laporkan lokasi & jenis insiden") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_notes_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = sortOrderText,
                            onValueChange = { input ->
                                sortOrderText = input.filter { it.isDigit() }.take(4)
                            },
                            label = { Text("Urutan") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(104.dp)
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f)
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
                                        text = "Sematkan di Atas",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Kontak darurat utama",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = pinned,
                                    onCheckedChange = { pinned = it },
                                    modifier = Modifier.testTag("contact_pinned_switch")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                name.trim(),
                                phoneNumber.trim(),
                                alternatePhone.trim(),
                                selectedCategory,
                                unitOrAgency.trim(),
                                addressOrLocation.trim(),
                                notes.trim(),
                                pinned,
                                (sortOrderText.toLongOrNull() ?: nextSortOrder).coerceIn(0L, 1000L)
                            )
                        },
                        enabled = canSave,
                        modifier = Modifier.testTag("contact_save_button")
                    ) {
                        Text("Simpan Kontak")
                    }
                }
            }
        }
    }
}

private fun categoryIcon(category: EmergencyContactCategory): ImageVector = when (category) {
    EmergencyContactCategory.DARURAT -> Icons.Filled.LocalFireDepartment
    EmergencyContactCategory.KEAMANAN -> Icons.Filled.LocalPolice
    EmergencyContactCategory.MEDIS -> Icons.Filled.LocalHospital
    EmergencyContactCategory.UTILITAS -> Icons.Filled.Bolt
    EmergencyContactCategory.INTERNAL -> Icons.Filled.Security
    EmergencyContactCategory.LAINNYA -> Icons.Filled.Phone
}

private fun categoryAccentColor(category: EmergencyContactCategory): Color = when (category) {
    EmergencyContactCategory.DARURAT -> FireCrimson
    EmergencyContactCategory.KEAMANAN -> SecurityNavyLight
    EmergencyContactCategory.MEDIS -> MedicalTeal
    EmergencyContactCategory.UTILITAS -> PatrolAmber
    EmergencyContactCategory.INTERNAL -> MedicalTeal
    EmergencyContactCategory.LAINNYA -> SecurityNavyLight
}

private fun openPhoneDialer(context: Context, phoneNumber: String, onNotify: (String) -> Unit) {
    val clean = EmergencyContact.sanitizeDialablePhone(phoneNumber).ifBlank { phoneNumber.trim() }
    if (clean.isEmpty()) {
        onNotify("Nomor telepon tidak valid.")
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onNotify("Tidak dapat membuka aplikasi telepon di perangkat ini.")
    }
}

private fun openWhatsAppChat(context: Context, waNumber: String, onNotify: (String) -> Unit) {
    if (waNumber.isBlank()) {
        onNotify("Nomor ini tidak mendukung WhatsApp.")
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waNumber")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onNotify("Aplikasi WhatsApp atau browser tidak ditemukan.")
    }
}

private fun copyPhoneToClipboard(
    context: Context,
    contact: EmergencyContact,
    onNotify: (String) -> Unit
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText(contact.name, contact.phoneNumber))
        onNotify("Nomor ${contact.name} (${contact.phoneNumber}) disalin.")
    } else {
        onNotify("Gagal menyalin ke papan klip.")
    }
}

private fun shareContactText(
    context: Context,
    contact: EmergencyContact,
    onNotify: (String) -> Unit
) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Kontak Penting: ${contact.name}")
            putExtra(Intent.EXTRA_TEXT, contact.toShareText())
        }
        val chooser = Intent.createChooser(intent, "Bagikan Kontak Penting").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }.onFailure {
        onNotify("Tidak dapat membuka menu bagikan.")
    }
}
