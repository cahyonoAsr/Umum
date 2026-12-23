package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DocumentCategory
import com.example.data.SecurityDocumentCategories
import com.example.data.UiState
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.SecurityNavy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentCategoryManagerDialog(
    categoriesState: UiState<List<DocumentCategory>>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddCategory: (name: String, sortOrder: Long) -> Unit,
    onUpdateCategory: (category: DocumentCategory, newName: String, newSortOrder: Long) -> Unit,
    onDeleteCategory: (DocumentCategory) -> Unit
) {
    var showCreateEditor by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<DocumentCategory?>(null) }
    var deletingCategory by remember { mutableStateOf<DocumentCategory?>(null) }

    val loadedCategories = remember(categoriesState) {
        (categoriesState as? UiState.Success)?.data.orEmpty()
    }
    val existingNamesLower = remember(loadedCategories) {
        loadedCategories.map { it.name.trim().lowercase() }.toSet()
    }
    val missingPresets = remember(existingNamesLower) {
        SecurityDocumentCategories.presets.filter { it.trim().lowercase() !in existingNamesLower }
    }

    BackHandler(enabled = !isBusy) { onDismiss() }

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
                .testTag("document_category_manager_dialog")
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
                            enabled = !isBusy,
                            modifier = Modifier.testTag("doc_cat_manager_close")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kelola Kategori Dokumen",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Khusus Admin Utama • Sinkron ke semua pengguna",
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
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("doc_cat_add_button")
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
                            .widthIn(max = 720.dp)
                    ) {
                        item(key = "doc_cat_info") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Category,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Tambah, ubah, atau hapus kategori Dokumen Keamanan di sini. Kategori langsung tampil pada form upload dokumen & filter seluruh akun.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (missingPresets.isNotEmpty()) {
                            item(key = "doc_cat_quick_presets") {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Tambah Cepat Kategori Standar",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            missingPresets.forEachIndexed { idx, preset ->
                                                AssistChip(
                                                    onClick = {
                                                        if (!isBusy) {
                                                            onAddCategory(preset, (loadedCategories.size + idx).toLong())
                                                        }
                                                    },
                                                    enabled = !isBusy,
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Filled.Add,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = { Text(preset) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        when (categoriesState) {
                            is UiState.Loading -> {
                                item(key = "doc_cat_loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 36.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }

                            is UiState.Error -> {
                                item(key = "doc_cat_error") {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = categoriesState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }

                            is UiState.Success -> {
                                if (loadedCategories.isEmpty()) {
                                    item(key = "doc_cat_empty") {
                                        Card(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.FolderCopy,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(38.dp)
                                                )
                                                Text(
                                                    text = "Belum Ada Kategori Kustom",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Saat ini sistem menampilkan daftar kategori standar. Ketuk \"Tambah\" atau pilih kategori cepat di atas untuk mengatur daftar kategori Anda sendiri.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(loadedCategories, key = { it.id }) { cat ->
                                        Card(
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("doc_cat_item_${cat.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = SecurityNavy.copy(alpha = 0.1f)
                                                ) {
                                                    Text(
                                                        text = "#${cat.sortOrder}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = SecurityNavy,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = cat.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (cat.updatedBy.isNotBlank()) {
                                                        Text(
                                                            text = "Diperbarui oleh ${cat.updatedBy}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { editingCategory = cat },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.testTag("doc_cat_edit_${cat.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Edit,
                                                        contentDescription = "Edit kategori ${cat.name}",
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { deletingCategory = cat },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.testTag("doc_cat_delete_${cat.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Delete,
                                                        contentDescription = "Hapus kategori ${cat.name}",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "doc_cat_spacer") {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreateEditor || editingCategory != null) {
        DocumentCategoryEditorDialog(
            initialCategory = editingCategory,
            defaultSortOrder = editingCategory?.sortOrder ?: loadedCategories.size.toLong(),
            isBusy = isBusy,
            onDismiss = {
                showCreateEditor = false
                editingCategory = null
            },
            onSave = { name, sortOrder ->
                val target = editingCategory
                if (target != null) {
                    onUpdateCategory(target, name, sortOrder)
                } else {
                    onAddCategory(name, sortOrder)
                }
                showCreateEditor = false
                editingCategory = null
            }
        )
    }

    if (deletingCategory != null) {
        val target = deletingCategory!!
        AlertDialog(
            onDismissRequest = { if (!isBusy) deletingCategory = null },
            title = { Text("Hapus Kategori Dokumen?") },
            text = {
                Text(
                    "Kategori \"${target.name}\" akan dihapus dari daftar pilihan kategori. Dokumen yang sudah tersimpan tetap aman dan tidak terhapus."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCategory(target)
                        deletingCategory = null
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("doc_cat_confirm_delete")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun DocumentCategoryEditorDialog(
    initialCategory: DocumentCategory?,
    defaultSortOrder: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, sortOrder: Long) -> Unit
) {
    val isEditing = initialCategory != null
    var name by remember(initialCategory) { mutableStateOf(initialCategory?.name.orEmpty()) }
    var sortOrderText by remember(initialCategory, defaultSortOrder) {
        mutableStateOf(defaultSortOrder.toString())
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(if (isEditing) "Edit Kategori Dokumen" else "Tambah Kategori Dokumen")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nama Kategori *") },
                    placeholder = { Text("Contoh: Berita Acara, SOP, SK Direktur") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doc_cat_name_input")
                )
                OutlinedTextField(
                    value = sortOrderText,
                    onValueChange = { raw -> sortOrderText = raw.filter { it.isDigit() }.take(4) },
                    label = { Text("Urutan Tampil (Angka)") },
                    singleLine = true,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doc_cat_sort_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty()) {
                        val order = sortOrderText.toLongOrNull()?.coerceIn(0L, 1000L) ?: defaultSortOrder
                        onSave(clean, order)
                    }
                },
                enabled = !isBusy && name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SecurityNavy),
                modifier = Modifier.testTag("doc_cat_save_button")
            ) {
                Text(if (isEditing) "Simpan" else "Tambah")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Batal")
            }
        }
    )
}
