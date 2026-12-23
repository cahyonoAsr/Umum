package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.ExtractedDocument
import com.example.ai.ExtractedSection
import com.example.ai.ExtractedSectionStyle
import com.example.ai.rememberOfflineTextSpeaker

sealed interface AiExtractUiState {
    data object Idle : AiExtractUiState
    data class Loading(val statusLabel: String = "AI Offline sedang membaca & menyusun teks dari foto...") : AiExtractUiState
    data class Success(
        val document: ExtractedDocument,
        val optionalSourceUri: Uri? = null,
        val isSaving: Boolean = false,
        val saveError: String? = null
    ) : AiExtractUiState

    data class Error(val message: String) : AiExtractUiState
}

/**
 * Displays the AI-extracted & intelligently organized document from a photo,
 * allowing users to read, copy, edit, and (for admins) insert formatted Word blocks into Buku Saku.
 */
@Composable
fun AiExtractTextDialog(
    state: AiExtractUiState,
    canModifyData: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onInsertIntoPocketBook: (document: ExtractedDocument, includeSourcePhoto: Boolean) -> Unit
) {
    if (state is AiExtractUiState.Idle) return

    val context = LocalContext.current
    val speaker = rememberOfflineTextSpeaker()
    var copiedNotice by remember(state) { mutableStateOf(false) }

    val handleDismiss = {
        speaker.stop()
        onDismiss()
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(min = 260.dp, max = 720.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "AI Pembaca Teks (Offline)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "100% Offline tanpa internet • Tersusun rapi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                    IconButton(
                        onClick = handleDismiss,
                        modifier = Modifier.testTag("ai_extract_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup dialog ekstrak AI",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                when (state) {
                    is AiExtractUiState.Idle -> Unit

                    is AiExtractUiState.Loading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.secondary,
                                strokeWidth = 3.5.dp
                            )
                            Text(
                                text = state.statusLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "AI membaca teks langsung di perangkat (tanpa kuota internet), merapikan kolom SPO & daftar poin, lalu menyusun maksud dan tujuannya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is AiExtractUiState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Ekstraksi Teks AI Gagal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                OutlinedButton(onClick = onDismiss) {
                                    Text("Tutup")
                                }
                                Button(
                                    onClick = onRetry,
                                    modifier = Modifier.testTag("ai_extract_retry_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Coba Lagi")
                                }
                            }
                        }
                    }

                    is AiExtractUiState.Success -> {
                        var editableDoc by remember(state.document) { mutableStateOf(state.document) }
                        var isEditMode by remember(state.document) { mutableStateOf(false) }
                        var includePhoto by remember(state.optionalSourceUri) {
                            mutableStateOf(state.optionalSourceUri != null)
                        }

                        // Scrollable content area
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Preview / Edit toggle row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "Mode Offline • ${editableDoc.sections.size} Bagian Rapi",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { isEditMode = !isEditMode },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("ai_extract_toggle_edit_button")
                                ) {
                                    Icon(
                                        imageVector = if (isEditMode) Icons.Filled.Visibility else Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isEditMode) "Pratinjau Rapi" else "Sesuaikan Teks")
                                }
                            }

                            if (isEditMode) {
                                EditableDocumentForm(
                                    document = editableDoc,
                                    onDocumentChange = { editableDoc = it }
                                )
                            } else {
                                StructuredDocumentPreview(document = editableDoc)
                            }

                            // Option to also save the original uncompressed source photo when extracted from gallery
                            if (canModifyData && state.optionalSourceUri != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Checkbox(
                                            checked = includePhoto,
                                            enabled = !state.isSaving,
                                            onCheckedChange = { includePhoto = it }
                                        )
                                        Text(
                                            text = "Sertakan juga foto asli (tanpa kompresi) di atas teks hasil ekstrak",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            if (!state.saveError.isNullOrBlank()) {
                                Text(
                                    text = state.saveError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        HorizontalDivider()

                        // Bottom Action Row
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        if (speaker.isSpeaking) {
                                            speaker.stop()
                                        } else {
                                            speaker.speakSingle("ai_doc", editableDoc.toFormattedPlainText())
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_extract_speak_button")
                                ) {
                                    Icon(
                                        imageVector = if (speaker.isSpeaking) {
                                            Icons.Filled.Stop
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (speaker.isSpeaking) "Stop Suara" else "Baca Suara")
                                }

                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(
                                            context = context,
                                            label = editableDoc.documentTitle,
                                            text = editableDoc.toFormattedPlainText()
                                        )
                                        copiedNotice = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_extract_copy_button")
                                ) {
                                    Icon(
                                        imageVector = if (copiedNotice) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (copiedNotice) "Tersalin" else "Salin Teks")
                                }
                            }

                            if (canModifyData) {
                                Button(
                                    onClick = {
                                        speaker.stop()
                                        onInsertIntoPocketBook(editableDoc, includePhoto)
                                    },
                                    enabled = !state.isSaving,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_extract_insert_button")
                                ) {
                                    if (state.isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Mengunggah Foto Asli & Menyimpan...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.PostAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Simpan ke Buku Saku")
                                    }
                                }
                            }

                            speaker.statusError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StructuredDocumentPreview(document: ExtractedDocument) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Title + Metadata Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = document.documentTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (document.documentMeta.isNotBlank()) {
                    Text(
                        text = document.documentMeta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // Purpose & Meaning Callout
        if (document.purposeSummary.isNotBlank()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Maksud & Tujuan",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = document.purposeSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Structured Sections
        document.sections.forEach { section ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (section.heading.isNotBlank()) {
                        Text(
                            text = section.heading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    section.items.forEachIndexed { idx, rawItem ->
                        val cleaned = ExtractedDocument.stripLeadingListPrefix(rawItem.trim(), section.style)
                        val lineText = when (section.style) {
                            ExtractedSectionStyle.NUMBERED_LIST -> "${idx + 1}. $cleaned"
                            ExtractedSectionStyle.BULLET_LIST -> "• $cleaned"
                            ExtractedSectionStyle.CALLOUT -> "▸ $cleaned"
                            ExtractedSectionStyle.PARAGRAPH -> cleaned
                        }
                        if (section.style == ExtractedSectionStyle.CALLOUT) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = lineText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        } else {
                            Text(
                                text = lineText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableDocumentForm(
    document: ExtractedDocument,
    onDocumentChange: (ExtractedDocument) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = document.documentTitle,
            onValueChange = { onDocumentChange(document.copy(documentTitle = it)) },
            label = { Text("Judul Dokumen") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = document.documentMeta,
            onValueChange = { onDocumentChange(document.copy(documentMeta = it)) },
            label = { Text("Nomor / Metadata Dokumen (Opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = document.purposeSummary,
            onValueChange = { onDocumentChange(document.copy(purposeSummary = it)) },
            label = { Text("Ringkasan Maksud & Tujuan") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        document.sections.forEachIndexed { index, section ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = section.heading,
                        onValueChange = { newHeading ->
                            val updated = document.sections.toMutableList()
                            updated[index] = section.copy(heading = newHeading)
                            onDocumentChange(document.copy(sections = updated))
                        },
                        label = { Text("Sub-Judul Bagian ${index + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = section.items.joinToString("\n"),
                        onValueChange = { rawBody ->
                            val updated = document.sections.toMutableList()
                            val lines = rawBody.split("\n").map { it.trimEnd() }
                            updated[index] = section.copy(items = lines)
                            onDocumentChange(document.copy(sections = updated))
                        },
                        label = { Text("Isi Bagian (1 baris = 1 poin)") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label.ifBlank { "Ekstrak Teks AI" }, text))
}
