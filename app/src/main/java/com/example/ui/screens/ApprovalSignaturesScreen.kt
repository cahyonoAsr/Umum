package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ApprovalSignature
import com.example.data.ApprovalStatus
import com.example.data.OriginalPhotoStore
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UiState
import com.example.ui.responsive.AdaptiveContainer
import com.example.ui.responsive.adaptiveGridItems
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy
import com.example.util.MediaHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SignatureInkOptions = listOf(
    "#0B2545" to "Navy",
    "#0F172A" to "Hitam",
    "#1D4ED8" to "Biru"
)

@Composable
fun ApprovalSignaturesScreen(
    signaturesState: UiState<List<ApprovalSignature>>,
    canModifyData: Boolean,
    isBusy: Boolean,
    listState: LazyListState = rememberLazyListState(),
    topOverlayPadding: Dp = 12.dp,
    onSaveSignature: (ApprovalSignature) -> Unit,
    onClearSignature: (ApprovalSignature) -> Unit
) {
    var compactSheetMode by remember { mutableStateOf(false) }
    var editingSignature by remember { mutableStateOf<ApprovalSignature?>(null) }
    var clearingSignature by remember { mutableStateOf<ApprovalSignature?>(null) }
    var previewSignature by remember { mutableStateOf<ApprovalSignature?>(null) }

    when (signaturesState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Memuat Lembar Pengesahan TTD...")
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
                        text = signaturesState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        is UiState.Success -> {
            val signatures = remember(signaturesState.data) {
                signaturesState.data.sortedBy { it.rank }
            }
            val signedCount = remember(signatures) {
                signatures.count {
                    it.parsedStatus == ApprovalStatus.DISAHKAN || it.signatureDataUrl.isNotBlank()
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
                        bottom = 36.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(metrics.cardSpacing)
                ) {
                // Header Summary Card
                item(key = "ttd_header", contentType = "ttd_header") {
                    ApprovalHeaderCard(
                        signedCount = signedCount,
                        totalCount = signatures.size
                    )
                }

                // View Mode Toggle (Hierarchy List vs Official Sheet Grid)
                item(key = "ttd_mode_toggle", contentType = "ttd_mode_toggle") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !compactSheetMode,
                            onClick = { compactSheetMode = false },
                            leadingIcon = {
                                Icon(Icons.Filled.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Struktur 1–4") },
                            modifier = Modifier.testTag("ttd_mode_hierarchy")
                        )
                        FilterChip(
                            selected = compactSheetMode,
                            onClick = { compactSheetMode = true },
                            leadingIcon = {
                                Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Lembar Pengesahan") },
                            modifier = Modifier.testTag("ttd_mode_sheet")
                        )
                    }
                }

                if (compactSheetMode) {
                    item(key = "official_sheet_card", contentType = "official_sheet") {
                        Box(modifier = Modifier.animateItem()) {
                            OfficialApprovalSheetCard(
                                signatures = signatures,
                                canModifyData = canModifyData,
                                onTapSlot = { sig ->
                                    if (canModifyData) editingSignature = sig else previewSignature = sig
                                }
                            )
                        }
                    }
                } else if (metrics.maxTwoColumnGrid > 1) {
                    adaptiveGridItems(
                        items = signatures,
                        columns = metrics.maxTwoColumnGrid,
                        spacing = metrics.cardSpacing,
                        key = { it.id },
                        contentType = "hierarchy_card_grid"
                    ) { sig ->
                        ApprovalHierarchyCard(
                            signature = sig,
                            canModifyData = canModifyData,
                            isBusy = isBusy,
                            onSignOrEdit = { editingSignature = sig },
                            onClear = { clearingSignature = sig },
                            onPreview = { previewSignature = sig }
                        )
                    }
                } else {
                    itemsIndexed(
                        items = signatures,
                        key = { _, s -> s.id },
                        contentType = { _, _ -> "hierarchy_card" }
                    ) { index, sig ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.animateItem()
                        ) {
                            ApprovalHierarchyCard(
                                signature = sig,
                                canModifyData = canModifyData,
                                isBusy = isBusy,
                                onSignOrEdit = { editingSignature = sig },
                                onClear = { clearingSignature = sig },
                                onPreview = { previewSignature = sig }
                            )
                            if (index < signatures.lastIndex) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowDownward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    editingSignature?.let { target ->
        SignatureEditorDialog(
            signature = target,
            onDismiss = { editingSignature = null },
            onSave = { updated ->
                editingSignature = null
                onSaveSignature(updated)
            }
        )
    }

    clearingSignature?.let { target ->
        AlertDialog(
            onDismissRequest = { clearingSignature = null },
            title = { Text("Reset TTD ${target.roleTitle}?") },
            text = { Text("Gambar tanda tangan pada slot ${target.roleTitle} akan dihapus dan status kembali ke Menunggu TTD.") },
            confirmButton = {
                Button(
                    onClick = {
                        clearingSignature = null
                        onClearSignature(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset TTD") }
            },
            dismissButton = {
                TextButton(onClick = { clearingSignature = null }) { Text("Batal") }
            }
        )
    }

    previewSignature?.let { sig ->
        AlertDialog(
            onDismissRequest = { previewSignature = null },
            title = { Text("Struktur ${sig.rank} • TTD ${sig.roleTitle}") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (sig.signatureDataUrl.isNotBlank()) {
                        SyncedImageView(
                            mediaUrl = sig.signatureDataUrl,
                            contentDescription = "Tanda tangan ${sig.roleTitle}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Belum ditandatangani",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Text(
                        text = sig.signerName.ifBlank { "(Nama Pejabat Belum Diisi)" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = sig.nipOrTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (sig.signedDate.isNotBlank()) {
                        Text(
                            text = "Tanggal Pengesahan: ${sig.signedDate}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MedicalTeal
                        )
                    }
                    if (sig.notes.isNotBlank()) {
                        Text(
                            text = sig.notes,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewSignature = null }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun ApprovalHeaderCard(signedCount: Int, totalCount: Int) {
    val targetProgress = if (totalCount > 0) signedCount.toFloat() / totalCount.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "ttd_progress"
    )
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SecurityNavy),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MedicalTeal.copy(alpha = 0.28f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = Color(0xFF5EEAD4),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "PENGESAHAN RESMI RSMPP",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Text(
                    text = "$signedCount / $totalCount TTD",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = Color(0xFFFDE68A)
                )
            }

            Column {
                Text(
                    text = "Struktur Tanda Tangan",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "1. Direktur  •  2. KA BAG  •  3. KA SUBAG  •  4. Pembuat",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = Color(0xFF2DD4BF),
                trackColor = Color.White.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun ApprovalHierarchyCard(
    signature: ApprovalSignature,
    canModifyData: Boolean,
    isBusy: Boolean,
    onSignOrEdit: () -> Unit,
    onClear: () -> Unit,
    onPreview: () -> Unit
) {
    val isSigned = signature.signatureDataUrl.isNotBlank() || signature.parsedStatus == ApprovalStatus.DISAHKAN
    val rankAccent = when (signature.rank) {
        1L -> PatrolAmber
        2L -> SecurityNavy
        3L -> MedicalTeal
        else -> Color(0xFF475569)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview)
            .testTag("ttd_card_rank_${signature.rank}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Rank Badge + Role Title + Status Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(rankAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#${signature.rank}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TTD ${signature.roleTitle}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Struktur Urutan ${signature.rank}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSigned) MedicalTeal.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSigned) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = if (isSigned) MedicalTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSigned) "Disahkan" else "Menunggu",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSigned) MedicalTeal else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Signature Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(
                        width = 1.dp,
                        color = if (isSigned) MedicalTeal.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (signature.signatureDataUrl.isNotBlank()) {
                    SyncedImageView(
                        mediaUrl = signature.signatureDataUrl,
                        contentDescription = "Tanda tangan ${signature.roleTitle}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Draw,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Area Tanda Tangan ${signature.roleTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }

            // Signer Name, Jabatan & Date
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = signature.signerName.ifBlank { "(Nama Pejabat Belum Diisi)" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (signature.signerName.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (signature.nipOrTitle.isNotBlank()) {
                    Text(
                        text = signature.nipOrTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (signature.signedDate.isNotBlank()) {
                    Text(
                        text = "Disahkan: ${signature.signedDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MedicalTeal
                    )
                }
            }

            // Admin Controls ONLY
            if (canModifyData) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSignOrEdit,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ttd_sign_button_rank_${signature.rank}")
                    ) {
                        Icon(
                            imageVector = if (isSigned) Icons.Filled.Edit else Icons.Filled.Draw,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSigned) "Edit / Ubah TTD" else "Tanda Tangani")
                    }
                    if (isSigned) {
                        OutlinedButton(
                            onClick = onClear,
                            enabled = !isBusy
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Reset TTD",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficialApprovalSheetCard(
    signatures: List<ApprovalSignature>,
    canModifyData: Boolean,
    onTapSlot: (ApprovalSignature) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "LEMBAR PENGESAHAN DOKUMEN",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = SecurityNavy,
                textAlign = TextAlign.Center
            )
            Text(
                text = "SATPAM RS MITRA PLUMBON PATROL",
                style = MaterialTheme.typography.labelMedium,
                color = MedicalTeal,
                textAlign = TextAlign.Center
            )
            HorizontalDivider(color = Color(0xFFCBD5E1))

            val rows = signatures.chunked(2)
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { sig ->
                        OfficialSignatureCell(
                            signature = sig,
                            onClick = { onTapSlot(sig) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (canModifyData) {
                Text(
                    text = "Ketuk kotak TTD mana saja untuk menandatangani atau mengubah data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF64748B),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun OfficialSignatureCell(
    signature: ApprovalSignature,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        modifier = modifier
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${signature.rank}. ${signature.roleTitle}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = SecurityNavy,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (signature.signatureDataUrl.isNotBlank()) {
                    SyncedImageView(
                        mediaUrl = signature.signatureDataUrl,
                        contentDescription = "TTD ${signature.roleTitle}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = "(Belum TTD)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
            Text(
                text = signature.signerName.ifBlank { "........................" },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                textDecoration = if (signature.signerName.isNotBlank()) TextDecoration.Underline else TextDecoration.None,
                color = Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            if (signature.signedDate.isNotBlank()) {
                Text(
                    text = signature.signedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MedicalTeal,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SignatureEditorDialog(
    signature: ApprovalSignature,
    onDismiss: () -> Unit,
    onSave: (ApprovalSignature) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val todayFormatted = remember {
        SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
    }

    var signerName by remember { mutableStateOf(signature.signerName) }
    var nipOrTitle by remember { mutableStateOf(signature.nipOrTitle) }
    var signedDate by remember { mutableStateOf(signature.signedDate.ifBlank { todayFormatted }) }
    var notes by remember { mutableStateOf(signature.notes) }

    // 0 = Draw on Canvas, 1 = Upload Photo
    var inputMode by remember { mutableIntStateOf(0) }
    var selectedInkHex by remember { mutableStateOf("#0B2545") }
    var uploadedDataUrl by remember { mutableStateOf(signature.signatureDataUrl) }
    var isCompressing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showTtdCropDialog by remember { mutableStateOf(false) }

    // Interactive Canvas strokes
    val strokes = remember { mutableStateListOf<List<Pair<Float, Float>>>() }
    val activeStroke = remember { mutableStateListOf<Pair<Float, Float>>() }
    var canvasWidth by remember { mutableFloatStateOf(0f) }
    var canvasHeight by remember { mutableFloatStateOf(0f) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isCompressing = true
            errorMsg = null
            scope.launch {
                OriginalPhotoStore.uploadOriginalPhotoFromUri(context, uri, UNIT_ALL_ACCESS)
                    .onSuccess { cloudMediaUrl ->
                        uploadedDataUrl = cloudMediaUrl
                        strokes.clear()
                        isCompressing = false
                    }
                    .onFailure { err ->
                        errorMsg = err.localizedMessage ?: "Gagal mengunggah foto TTD kualitas asli."
                        isCompressing = false
                    }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .heightIn(max = 700.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TTD ${signature.roleTitle}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Struktur Pengesahan Urutan #${signature.rank}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup")
                    }
                }

                OutlinedTextField(
                    value = signerName,
                    onValueChange = { signerName = it },
                    label = { Text("Nama Lengkap Pejabat") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ttd_signer_name_input")
                )

                OutlinedTextField(
                    value = nipOrTitle,
                    onValueChange = { nipOrTitle = it },
                    label = { Text("Jabatan / NIP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = signedDate,
                    onValueChange = { signedDate = it },
                    label = { Text("Tanggal Pengesahan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Input Method Selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = inputMode == 0,
                        onClick = { inputMode = 0 },
                        leadingIcon = { Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Gores di Layar") }
                    )
                    FilterChip(
                        selected = inputMode == 1,
                        onClick = { inputMode = 1 },
                        leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Unggah Foto TTD") }
                    )
                }

                if (inputMode == 0) {
                    // Ink color & Undo/Clear controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tinta:", style = MaterialTheme.typography.labelMedium)
                            SignatureInkOptions.forEach { (hex, _) ->
                                val c = MediaHelper.parseHexColorOrDefault(hex, SecurityNavy)
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            width = if (selectedInkHex == hex) 3.dp else 1.dp,
                                            color = if (selectedInkHex == hex) MaterialTheme.colorScheme.primary else Color.LightGray,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedInkHex = hex }
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                                enabled = strokes.isNotEmpty()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Urungkan")
                            }
                            TextButton(
                                onClick = {
                                    strokes.clear()
                                    activeStroke.clear()
                                }
                            ) {
                                Text("Bersihkan")
                            }
                        }
                    }

                    // Interactive Drawing Canvas
                    val inkColor = MediaHelper.parseHexColorOrDefault(selectedInkHex, SecurityNavy)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .onSizeChanged { size ->
                                canvasWidth = size.width.toFloat()
                                canvasHeight = size.height.toFloat()
                            }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        activeStroke.clear()
                                        activeStroke.add(offset.x to offset.y)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pos = change.position
                                        activeStroke.add(
                                            pos.x.coerceIn(0f, canvasWidth) to pos.y.coerceIn(0f, canvasHeight)
                                        )
                                    },
                                    onDragEnd = {
                                        if (activeStroke.isNotEmpty()) {
                                            strokes.add(activeStroke.toList())
                                            activeStroke.clear()
                                        }
                                    },
                                    onDragCancel = {
                                        if (activeStroke.isNotEmpty()) {
                                            strokes.add(activeStroke.toList())
                                            activeStroke.clear()
                                        }
                                    }
                                )
                            }
                            .testTag("signature_canvas_pad")
                    ) {
                        if (strokes.isEmpty() && activeStroke.isEmpty()) {
                            Text(
                                text = "Tanda tangan di sini dengan jari Anda",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            fun drawStrokePoints(pts: List<Pair<Float, Float>>) {
                                if (pts.size == 1) {
                                    drawCircle(
                                        color = inkColor,
                                        radius = 4f,
                                        center = Offset(pts[0].first, pts[0].second)
                                    )
                                } else if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts[0].first, pts[0].second)
                                        for (i in 1 until pts.size) {
                                            val prev = pts[i - 1]
                                            val curr = pts[i]
                                            quadraticTo(
                                                prev.first,
                                                prev.second,
                                                (prev.first + curr.first) / 2f,
                                                (prev.second + curr.second) / 2f
                                            )
                                        }
                                        lineTo(pts.last().first, pts.last().second)
                                    }
                                    drawPath(
                                        path = path,
                                        color = inkColor,
                                        style = Stroke(
                                            width = 7f,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
                            strokes.forEach { drawStrokePoints(it) }
                            if (activeStroke.isNotEmpty()) {
                                drawStrokePoints(activeStroke)
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isCompressing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih Foto TTD / Stempel (Kualitas Asli)")
                    }

                    if (isCompressing) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Mengunggah foto TTD kualitas asli (tanpa kompresi)...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (uploadedDataUrl.isNotBlank()) {
                        SyncedImageView(
                            mediaUrl = uploadedDataUrl,
                            contentDescription = "Pratinjau foto TTD",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        )
                        FilledTonalButton(
                            onClick = { showTtdCropDialog = true },
                            enabled = !isCompressing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ttd_crop_rotate_button")
                        ) {
                            Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Atur Rotasi (Potret/Landscape) & Crop TTD")
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Pengesahan (Opsional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalDataUrl = if (inputMode == 0 && strokes.isNotEmpty()) {
                                MediaHelper.renderSignatureToDataUrl(
                                    strokes = strokes.toList(),
                                    canvasWidth = canvasWidth,
                                    canvasHeight = canvasHeight,
                                    inkColorArgb = android.graphics.Color.parseColor(selectedInkHex)
                                )
                            } else {
                                uploadedDataUrl
                            }
                            onSave(
                                signature.copy(
                                    signerName = signerName.trim(),
                                    nipOrTitle = nipOrTitle.trim(),
                                    signatureDataUrl = finalDataUrl,
                                    signedDate = signedDate.trim(),
                                    status = if (finalDataUrl.isNotBlank()) ApprovalStatus.DISAHKAN.name else ApprovalStatus.MENUNGGU.name,
                                    notes = notes.trim()
                                )
                            )
                        },
                        enabled = !isCompressing,
                        modifier = Modifier.testTag("ttd_save_button")
                    ) {
                        Text("Simpan TTD")
                    }
                }
            }
        }
    }

    if (showTtdCropDialog && uploadedDataUrl.isNotBlank()) {
        PhotoRotateCropDialog(
            sourceMediaUrl = uploadedDataUrl,
            initialRotationDegrees = 0,
            onDismiss = { showTtdCropDialog = false },
            onApply = { rotDeg, cropRect ->
                showTtdCropDialog = false
                if (rotDeg == 0 && cropRect.isFullImage) return@PhotoRotateCropDialog
                isCompressing = true
                errorMsg = null
                scope.launch {
                    MediaHelper.cropAndRotateToHighQualityBytes(
                        context = context,
                        sourceMediaUrl = uploadedDataUrl,
                        rotationDegrees = rotDeg,
                        cropRect = cropRect
                    ).fold(
                        onSuccess = { (bytes, mimeType) ->
                            OriginalPhotoStore.uploadOriginalPhotoBytes(
                                context = context,
                                originalBytes = bytes,
                                preferredMimeType = mimeType,
                                unitId = UNIT_ALL_ACCESS
                            ).onSuccess { newCloudUrl ->
                                uploadedDataUrl = newCloudUrl
                                strokes.clear()
                                isCompressing = false
                            }.onFailure { err ->
                                errorMsg = err.localizedMessage ?: "Gagal mengunggah hasil edit foto TTD."
                                isCompressing = false
                            }
                        },
                        onFailure = { err ->
                            errorMsg = err.localizedMessage ?: "Gagal memotong/memutar foto TTD."
                            isCompressing = false
                        }
                    )
                }
            }
        )
    }
}
