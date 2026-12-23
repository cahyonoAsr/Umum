package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DefaultOperationalUnits
import com.example.data.IncidentTemplate
import com.example.data.OriginalPhotoStore
import com.example.data.RichBulletStyle
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveStatus
import com.example.data.SecurityArchiveType
import com.example.data.SecurityDocumentCategories
import com.example.ui.theme.FireCrimson
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PatrolAmber
import com.example.ui.theme.SecurityNavy
import com.example.util.ArchiveFileManager
import com.example.util.MediaHelper
import com.example.util.MediaHelper.NormalizedCropRect
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveDatePickerModal(
    initialIsoDate: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val initialMillis = remember(initialIsoDate) {
        ArchiveFileManager.isoDateToUtcMillis(initialIsoDate) ?: System.currentTimeMillis()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        onDateSelected(ArchiveFileManager.millisUtcToIsoDate(millis))
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("archive_datepicker_confirm")
            ) {
                Text("Pilih Tanggal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityArchiveDetailDialog(
    archive: SecurityArchive,
    canModifyData: Boolean,
    isSuperAdmin: Boolean = canModifyData,
    isDownloading: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenExternal: () -> Unit,
    onOpenPhotoViewer: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShareWhatsApp: (() -> Unit)? = null,
    onMarkRead: (Boolean) -> Unit = {},
    onConfirmReport: () -> Unit = {},
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val statusColor = archiveStatusColor(archive.parsedStatus)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(16.dp)
                .heightIn(max = 700.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SecurityNavy)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = archive.parsedType.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = archive.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = archive.parsedStatus.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (archive.parsedType == SecurityArchiveType.INCIDENT_REPORT) {
                            val readColor = if (archive.readByAdmin) MedicalTeal else FireCrimson
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = readColor.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (archive.readByAdmin) Icons.Filled.MarkEmailRead else Icons.Filled.MarkEmailUnread,
                                        contentDescription = null,
                                        tint = readColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (archive.readByAdmin) "Sudah Dibaca Admin" else "Belum Dibaca Admin",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = readColor
                                    )
                                }
                            }
                            val confirmColor = if (archive.adminConfirmed) Color(0xFF15803D) else PatrolAmber
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = confirmColor.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (archive.adminConfirmed) Icons.Filled.DoneAll else Icons.Filled.ReportProblem,
                                        contentDescription = null,
                                        tint = confirmColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (archive.adminConfirmed) "Sudah Dikonfirmasi" else "Menunggu Konfirmasi",
                                        style = MaterialTheme.typography.labelMedium,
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
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Metadata Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArchiveMetaRow(
                                icon = Icons.Filled.CalendarMonth,
                                label = "Tanggal",
                                value = ArchiveFileManager.formatIndonesianLongDate(archive.eventDate)
                            )
                            if (archive.eventTime.isNotBlank()) {
                                ArchiveMetaRow(
                                    icon = Icons.Filled.Schedule,
                                    label = "Waktu",
                                    value = "${archive.eventTime} WIB"
                                )
                            }
                            if (archive.location.isNotBlank()) {
                                ArchiveMetaRow(
                                    icon = Icons.Filled.LocationOn,
                                    label = "Lokasi",
                                    value = archive.location
                                )
                            }
                            if (archive.documentNumber.isNotBlank()) {
                                ArchiveMetaRow(
                                    icon = Icons.Filled.Tag,
                                    label = "No. Dokumen",
                                    value = archive.documentNumber
                                )
                            }
                            if (archive.officerName.isNotBlank()) {
                                ArchiveMetaRow(
                                    icon = Icons.Filled.Person,
                                    label = "Petugas",
                                    value = archive.officerName
                                )
                            }
                            if (archive.reporterUnitName.isNotBlank() || archive.reporterEmail.isNotBlank()) {
                                val reporterDesc = listOfNotNull(
                                    archive.reporterUnitName.takeIf { it.isNotBlank() }?.let { "Unit $it" },
                                    archive.reporterEmail.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                ArchiveMetaRow(
                                    icon = Icons.Filled.Groups,
                                    label = "Akun Pelapor",
                                    value = reporterDesc
                                )
                            }
                        }
                    }

                    // Description / Chronology (renders Word formatting if present)
                    if (archive.plainDescription.isNotBlank()) {
                        val docState = remember(archive.description) {
                            ArchiveWordDescriptionCodec.parse(archive.description)
                        }
                        val calloutBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        val boxBg = remember(docState.highlightHex, docState.bulletStyle, calloutBg) {
                            when {
                                docState.highlightHex.isNotBlank() ->
                                    MediaHelper.parseHexColorOrDefault(docState.highlightHex, Color.Transparent)
                                docState.bulletStyle == RichBulletStyle.CALLOUT -> calloutBg
                                else -> Color.Transparent
                            }
                        }
                        val defaultInk = MaterialTheme.colorScheme.onSurface
                        val textInk = remember(docState.textColorHex, defaultInk) {
                            if (docState.isDefaultStyle) defaultInk
                            else MediaHelper.parseHexColorOrDefault(docState.textColorHex, defaultInk)
                        }
                        val prefix = when (docState.bulletStyle) {
                            RichBulletStyle.BULLET -> "• "
                            RichBulletStyle.NUMBERED -> "1. "
                            else -> ""
                        }

                        Text(
                            text = if (archive.parsedType == SecurityArchiveType.INCIDENT_REPORT) {
                                "Kronologi & Tindakan Penanganan"
                            } else {
                                "Ringkasan & Keterangan Dokumen"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(boxBg)
                                .padding(if (boxBg != Color.Transparent) 12.dp else 0.dp)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = prefix + docState.text,
                                    fontFamily = docState.fontFamily.composeFamily,
                                    fontSize = docState.fontSizeSp.toInt().sp,
                                    lineHeight = (docState.fontSizeSp.toInt() + 7).sp,
                                    fontWeight = if (docState.bold) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (docState.italic) FontStyle.Italic else FontStyle.Normal,
                                    textDecoration = if (docState.underlined) TextDecoration.Underline else TextDecoration.None,
                                    textAlign = docState.alignment.composeAlign,
                                    color = textInk,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Attachment Preview Section
                    if (archive.hasAttachment) {
                        HorizontalDivider()
                        Text(
                            text = "Lampiran Arsip",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (archive.isImageAttachment) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.06f))
                                    .clickable(onClick = onOpenPhotoViewer)
                                    .testTag("archive_detail_photo_preview")
                            ) {
                                SyncedImageView(
                                    mediaUrl = archive.attachmentUrl,
                                    contentDescription = archive.title,
                                    contentScale = ContentScale.Fit,
                                    highResolution = true,
                                    rotationDegrees = archive.attachmentRotationDegrees,
                                    modifier = Modifier.fillMaxWidth().height(220.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.ZoomIn,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Zoom & AI Baca Teks",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // File Info + Open External
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (archive.isImageAttachment) Icons.Filled.PhotoLibrary else Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = archive.attachmentFileName.ifBlank { "lampiran_keamanan" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sizeLabel = ArchiveFileManager.formatFileSize(archive.attachmentByteSize)
                                    val mimeShort = archive.attachmentMimeType.substringAfterLast('/').uppercase().take(18)
                                    Text(
                                        text = listOf(mimeShort, sizeLabel).filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!archive.isImageAttachment) {
                                    TextButton(
                                        onClick = onOpenExternal,
                                        modifier = Modifier.testTag("archive_detail_open_file")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Buka")
                                    }
                                }
                            }
                        }
                    }

                    if (archive.updatedBy.isNotBlank()) {
                        Text(
                            text = "Terakhir diperbarui oleh: ${archive.updatedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider()

                // Bottom Action Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onDownload,
                            enabled = !isDownloading,
                            colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("archive_detail_download_button")
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (archive.hasAttachment) "Download File" else "Download (.txt)")
                        }

                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText(archive.title, archive.toPlainTextReport())
                                )
                                onNotify("Ringkasan arsip disalin ke clipboard.")
                            },
                            modifier = Modifier.testTag("archive_detail_copy_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salin")
                        }
                    }

                    if (isSuperAdmin && archive.parsedType == SecurityArchiveType.INCIDENT_REPORT) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onMarkRead(!archive.readByAdmin) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_toggle_read_button")
                            ) {
                                Icon(
                                    imageVector = if (archive.readByAdmin) Icons.Filled.MarkEmailUnread else Icons.Filled.MarkEmailRead,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (archive.readByAdmin) "Tandai Belum Dibaca" else "Tandai Dibaca",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!archive.adminConfirmed) {
                                Button(
                                    onClick = onConfirmReport,
                                    colors = ButtonDefaults.buttonColors(containerColor = SecurityNavy),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("detail_confirm_incident_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Konfirmasi")
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF15803D).copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.DoneAll,
                                            contentDescription = null,
                                            tint = Color(0xFF15803D),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Terkonfirmasi",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF15803D)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (canModifyData) {
                        if (archive.parsedType == SecurityArchiveType.INCIDENT_REPORT && onShareWhatsApp != null) {
                            Button(
                                onClick = onShareWhatsApp,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF16A34A),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("archive_detail_share_wa_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share Laporan ke WhatsApp", fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("archive_detail_edit_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (archive.parsedType == SecurityArchiveType.INCIDENT_REPORT) {
                                        "Edit Laporan"
                                    } else {
                                        "Edit Dokumen"
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = onDelete,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("archive_detail_delete_button")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hapus")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityArchiveEditorDialog(
    initialArchive: SecurityArchive?,
    defaultType: SecurityArchiveType,
    defaultOfficerName: String,
    canCreateSecurityDocuments: Boolean = true,
    mediaUploadUnitId: String = DefaultOperationalUnits.UNIT_SATPAM,
    incidentTemplates: List<IncidentTemplate> = emptyList(),
    documentCategories: List<String> = SecurityDocumentCategories.presets,
    onManageDocumentCategories: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (archive: SecurityArchive, previousAttachmentUrl: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = initialArchive != null

    val effectiveDocCategories = remember(documentCategories, initialArchive?.documentSubCategory) {
        val base = documentCategories.map { it.trim() }.filter { it.isNotBlank() }.ifEmpty {
            SecurityDocumentCategories.presets
        }
        val current = initialArchive?.documentSubCategory?.trim().orEmpty()
        if (current.isNotBlank() && base.none { it.equals(current, ignoreCase = true) }) {
            base + current
        } else {
            base
        }
    }

    var archiveType by remember {
        mutableStateOf(
            if (!canCreateSecurityDocuments) {
                SecurityArchiveType.INCIDENT_REPORT
            } else {
                initialArchive?.parsedType ?: defaultType
            }
        )
    }
    var title by remember { mutableStateOf(initialArchive?.title.orEmpty()) }
    var eventDate by remember {
        mutableStateOf(
            initialArchive?.eventDate?.takeIf { it.length == 10 } ?: ArchiveFileManager.todayIsoDate()
        )
    }
    var eventTime by remember {
        mutableStateOf(
            initialArchive?.eventTime ?: if (defaultType == SecurityArchiveType.INCIDENT_REPORT) {
                ArchiveFileManager.currentTimeHHmm()
            } else ""
        )
    }
    var location by remember { mutableStateOf(initialArchive?.location.orEmpty()) }
    var documentNumber by remember { mutableStateOf(initialArchive?.documentNumber.orEmpty()) }
    var documentSubCategory by remember {
        mutableStateOf(
            initialArchive?.documentSubCategory.orEmpty()
                .ifBlank { effectiveDocCategories.firstOrNull() ?: "Berita Acara" }
        )
    }
    var officerName by remember {
        mutableStateOf(initialArchive?.officerName?.ifBlank { defaultOfficerName } ?: defaultOfficerName)
    }
    var status by remember {
        mutableStateOf(
            initialArchive?.parsedStatus ?: if (defaultType == SecurityArchiveType.INCIDENT_REPORT) {
                SecurityArchiveStatus.SELESAI
            } else {
                SecurityArchiveStatus.ARSIP
            }
        )
    }
    var description by remember { mutableStateOf(initialArchive?.description.orEmpty()) }

    // Attachment state: supports existing cloud URL OR newly picked local photo/document
    val originalAttachmentUrl = remember { initialArchive?.attachmentUrl.orEmpty() }
    var attachmentUrl by remember { mutableStateOf(initialArchive?.attachmentUrl.orEmpty()) }
    var attachmentFileName by remember { mutableStateOf(initialArchive?.attachmentFileName.orEmpty()) }
    var attachmentMimeType by remember { mutableStateOf(initialArchive?.attachmentMimeType.orEmpty()) }
    var attachmentByteSize by remember { mutableLongStateOf(initialArchive?.attachmentByteSize ?: 0L) }
    var attachmentRotation by remember { mutableIntStateOf(initialArchive?.attachmentRotationDegrees ?: 0) }

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCropRect by remember { mutableStateOf(NormalizedCropRect()) }
    var pendingDocumentUri by remember { mutableStateOf<Uri?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showPhotoStudio by remember { mutableStateOf(false) }
    var showWordDescriptionEditor by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val activeIncidentTemplates = remember(incidentTemplates) {
        incidentTemplates.filter { it.active }
    }
    var appliedTemplateId by remember { mutableStateOf<String?>(null) }
    var lastAppliedTemplate by remember { mutableStateOf<IncidentTemplate?>(null) }
    var pendingOverwriteTemplate by remember { mutableStateOf<IncidentTemplate?>(null) }

    fun applyIncidentTemplate(tpl: IncidentTemplate, forceOverwriteBody: Boolean = false) {
        val prev = lastAppliedTemplate
        val prevBody = prev?.bodyTemplate.orEmpty()
        val hasCustomBody = description.isNotBlank() && description != prevBody
        if (hasCustomBody && !forceOverwriteBody) {
            pendingOverwriteTemplate = tpl
            return
        }
        pendingOverwriteTemplate = null
        appliedTemplateId = tpl.id
        lastAppliedTemplate = tpl
        if (tpl.defaultTitle.isNotBlank() && (title.isBlank() || title == prev?.defaultTitle)) {
            title = tpl.defaultTitle.take(140)
        }
        if (tpl.defaultLocation.isNotBlank() && (location.isBlank() || location == prev?.defaultLocation)) {
            location = tpl.defaultLocation.take(120)
        }
        status = tpl.parsedDefaultStatus
        description = tpl.bodyTemplate.take(6000)
    }

    fun queryUriDisplayName(uri: Uri, fallback: String): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        }.getOrNull()?.trim()
        return queried?.takeIf { it.isNotBlank() }?.take(180) ?: fallback
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
            pendingDocumentUri = null
            pendingCropRect = NormalizedCropRect()
            attachmentRotation = 0
            attachmentFileName = queryUriDisplayName(uri, "foto_arsip_${System.currentTimeMillis()}.jpg")
            attachmentMimeType = context.contentResolver.getType(uri)?.ifBlank { "image/jpeg" } ?: "image/jpeg"
            attachmentByteSize = 0L
            errorMessage = null
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingDocumentUri = uri
            pendingPhotoUri = null
            pendingCropRect = NormalizedCropRect()
            attachmentRotation = 0
            attachmentFileName = queryUriDisplayName(uri, "dokumen_keamanan_${System.currentTimeMillis()}.pdf")
            attachmentMimeType = context.contentResolver.getType(uri)?.ifBlank { "application/pdf" } ?: "application/pdf"
            attachmentByteSize = 0L
            errorMessage = null
        }
    }

    val hasAnyAttachment = pendingPhotoUri != null || pendingDocumentUri != null || attachmentUrl.isNotBlank()
    val isPreviewImage = pendingPhotoUri != null || (
        pendingDocumentUri == null && attachmentUrl.isNotBlank() && (
            attachmentMimeType.startsWith("image/", ignoreCase = true) ||
                attachmentUrl.startsWith("data:image", ignoreCase = true)
            )
        )

    fun submitSaveArchive() {
        scope.launch {
            isUploading = true
            errorMessage = null
            try {
                val allowAttachments = archiveType == SecurityArchiveType.SECURITY_DOCUMENT
                var finalUrl = if (allowAttachments) attachmentUrl else ""
                var finalFileName = if (allowAttachments) attachmentFileName else ""
                var finalMime = if (allowAttachments) attachmentMimeType else ""
                var finalByteSize = if (allowAttachments) attachmentByteSize else 0L
                var finalRotation = if (allowAttachments) attachmentRotation else 0

                if (allowAttachments) when {
                    pendingPhotoUri != null -> {
                        val uri = pendingPhotoUri!!
                        val hasCrop = !pendingCropRect.isFullImage
                        if (hasCrop) {
                            val (croppedBytes, croppedMime) = MediaHelper.cropAndRotateToHighQualityBytes(
                                context = context,
                                sourceUri = uri,
                                sourceMediaUrl = null,
                                rotationDegrees = attachmentRotation,
                                cropRect = pendingCropRect
                            ).getOrElse { err ->
                                errorMessage = err.localizedMessage ?: "Gagal memotong foto."
                                return@launch
                            }
                            val uploadedUrl = OriginalPhotoStore.uploadOriginalPhotoBytes(
                                context = context,
                                originalBytes = croppedBytes,
                                preferredMimeType = croppedMime,
                                unitId = mediaUploadUnitId
                            ).getOrElse { err ->
                                errorMessage = err.localizedMessage ?: "Gagal mengunggah foto."
                                return@launch
                            }
                            finalUrl = uploadedUrl
                            finalMime = croppedMime
                            finalByteSize = croppedBytes.size.toLong()
                            finalRotation = 0
                        } else {
                            val uploaded = OriginalPhotoStore.uploadOriginalDocumentFromUri(
                                context = context,
                                uri = uri,
                                unitId = mediaUploadUnitId
                            ).getOrElse { err ->
                                errorMessage = err.localizedMessage ?: "Gagal mengunggah foto asli."
                                return@launch
                            }
                            finalUrl = uploaded.mediaUrl
                            finalFileName = uploaded.fileName
                            finalMime = uploaded.mimeType
                            finalByteSize = uploaded.byteSize
                        }
                    }

                    pendingDocumentUri != null -> {
                        val uploaded = OriginalPhotoStore.uploadOriginalDocumentFromUri(
                            context = context,
                            uri = pendingDocumentUri!!,
                            unitId = mediaUploadUnitId
                        ).getOrElse { err ->
                            errorMessage = err.localizedMessage ?: "Gagal mengunggah file dokumen."
                            return@launch
                        }
                        finalUrl = uploaded.mediaUrl
                        finalFileName = uploaded.fileName
                        finalMime = uploaded.mimeType
                        finalByteSize = uploaded.byteSize
                        finalRotation = 0
                    }

                    isPreviewImage && !pendingCropRect.isFullImage && attachmentUrl.isNotBlank() -> {
                        val (croppedBytes, croppedMime) = MediaHelper.cropAndRotateToHighQualityBytes(
                            context = context,
                            sourceUri = null,
                            sourceMediaUrl = attachmentUrl,
                            rotationDegrees = attachmentRotation,
                            cropRect = pendingCropRect
                        ).getOrElse { err ->
                            errorMessage = err.localizedMessage ?: "Gagal memotong foto."
                            return@launch
                        }
                        val uploadedUrl = OriginalPhotoStore.uploadOriginalPhotoBytes(
                            context = context,
                            originalBytes = croppedBytes,
                            preferredMimeType = croppedMime,
                            unitId = mediaUploadUnitId
                        ).getOrElse { err ->
                            errorMessage = err.localizedMessage ?: "Gagal mengunggah foto hasil crop."
                            return@launch
                        }
                        finalUrl = uploadedUrl
                        finalMime = croppedMime
                        finalByteSize = croppedBytes.size.toLong()
                        finalRotation = 0
                    }
                }

                val resultArchive = (initialArchive ?: SecurityArchive()).copy(
                    archiveType = archiveType.name,
                    title = title.trim(),
                    eventDate = eventDate,
                    eventTime = if (archiveType == SecurityArchiveType.INCIDENT_REPORT) eventTime.trim() else "",
                    location = if (archiveType == SecurityArchiveType.INCIDENT_REPORT) location.trim() else "",
                    documentNumber = if (archiveType == SecurityArchiveType.SECURITY_DOCUMENT) documentNumber.trim() else "",
                    documentSubCategory = if (archiveType == SecurityArchiveType.SECURITY_DOCUMENT) documentSubCategory.trim() else "",
                    officerName = officerName.trim(),
                    status = status.name,
                    description = description.trim().take(6000),
                    attachmentUrl = finalUrl,
                    attachmentFileName = finalFileName,
                    attachmentMimeType = finalMime,
                    attachmentByteSize = finalByteSize,
                    attachmentRotationDegrees = finalRotation
                )
                onSave(resultArchive, originalAttachmentUrl)
            } finally {
                isUploading = false
            }
        }
    }

    BackHandler(enabled = !isUploading) {
        onDismiss()
    }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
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
                            onClick = { if (!isUploading) onDismiss() },
                            enabled = !isUploading
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                        Text(
                            text = when {
                                isEditing && archiveType == SecurityArchiveType.INCIDENT_REPORT -> "Edit Laporan Kejadian"
                                isEditing -> "Edit Dokumen Keamanan"
                                archiveType == SecurityArchiveType.INCIDENT_REPORT -> "Buat Laporan Kejadian"
                                else -> "Upload Dokumen Keamanan"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = !isUploading && title.trim().isNotEmpty(),
                            onClick = { submitSaveArchive() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MedicalTeal,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("archive_editor_save_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                when {
                                    isEditing -> "Simpan"
                                    archiveType == SecurityArchiveType.INCIDENT_REPORT -> "Kirim"
                                    else -> "Upload"
                                }
                            )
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
                if (canCreateSecurityDocuments) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SecurityArchiveType.entries.forEach { typeOption ->
                            FilterChip(
                                selected = archiveType == typeOption,
                                onClick = {
                                    archiveType = typeOption
                                    if (!isEditing) {
                                        status = if (typeOption == SecurityArchiveType.INCIDENT_REPORT) {
                                            SecurityArchiveStatus.SELESAI
                                        } else {
                                            SecurityArchiveStatus.ARSIP
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (typeOption == SecurityArchiveType.INCIDENT_REPORT) "Laporan Kejadian" else "Dokumen",
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MedicalTeal.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Laporan Kejadian Privat: hanya terlihat oleh akun Anda dan Admin Utama (saputragadel@gmail.com).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedicalTeal,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                // Date Picker Row
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isUploading) { showDatePicker = true }
                        .testTag("archive_editor_date_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tanggal Arsip",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${ArchiveFileManager.formatIndonesianDate(eventDate)} ($eventDate)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = { eventDate = ArchiveFileManager.todayIsoDate() },
                            enabled = !isUploading
                        ) {
                            Text("Hari Ini")
                        }
                    }
                }

                if (archiveType == SecurityArchiveType.INCIDENT_REPORT && activeIncidentTemplates.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("archive_editor_template_section")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Article,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Pilih Templet Laporan dari Admin",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Ketuk salah satu templet untuk mengisi format laporan otomatis:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(activeIncidentTemplates, key = { it.id }) { tpl ->
                                    val isSelected = appliedTemplateId == tpl.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { if (!isUploading) applyIncidentTemplate(tpl) },
                                        leadingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        label = {
                                            Column {
                                                Text(
                                                    text = tpl.templateName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                                if (tpl.category.isNotBlank()) {
                                                    Text(
                                                        text = tpl.category,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("archive_template_chip_${tpl.id}")
                                    )
                                }
                            }
                            if (pendingOverwriteTemplate != null) {
                                val targetTpl = pendingOverwriteTemplate!!
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PatrolAmber.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Isi kronologi saat ini akan diganti oleh templet \"${targetTpl.templateName}\". Lanjutkan?",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { applyIncidentTemplate(targetTpl, forceOverwriteBody = true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = SecurityNavy)
                                            ) {
                                                Text("Terapkan Templet")
                                            }
                                            TextButton(onClick = { pendingOverwriteTemplate = null }) {
                                                Text("Batal")
                                            }
                                        }
                                    }
                                }
                            } else if (lastAppliedTemplate != null) {
                                Text(
                                    text = "Templet \"${lastAppliedTemplate!!.templateName}\" diterapkan — silakan lengkapi detail kejadian di bawah.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MedicalTeal,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = {
                        Text(
                            if (archiveType == SecurityArchiveType.INCIDENT_REPORT) {
                                "Judul Laporan Kejadian *"
                            } else {
                                "Nama / Judul Dokumen *"
                            }
                        )
                    },
                    singleLine = true,
                    enabled = !isUploading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("archive_editor_title_input")
                )

                if (archiveType == SecurityArchiveType.INCIDENT_REPORT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = eventTime,
                            onValueChange = { eventTime = it.take(30) },
                            label = { Text("Waktu (WIB)") },
                            placeholder = { Text("14:30") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.weight(0.42f)
                        )
                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it.take(120) },
                            label = { Text("Lokasi Kejadian") },
                            placeholder = { Text("IGD / Parkir / Lt. 2") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.weight(0.58f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = documentNumber,
                        onValueChange = { documentNumber = it.take(80) },
                        label = { Text("Nomor Dokumen (Opsional)") },
                        placeholder = { Text("012/SEC-RSMPP/2026") },
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kategori Dokumen Keamanan",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (onManageDocumentCategories != null) {
                            TextButton(
                                onClick = onManageDocumentCategories,
                                enabled = !isUploading,
                                modifier = Modifier.testTag("editor_manage_doc_categories_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tambah / Edit Kategori")
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        effectiveDocCategories.forEach { categoryName ->
                            FilterChip(
                                selected = documentSubCategory == categoryName,
                                onClick = { documentSubCategory = categoryName },
                                label = { Text(categoryName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = officerName,
                    onValueChange = { officerName = it.take(100) },
                    label = { Text("Petugas / Penanggung Jawab") },
                    singleLine = true,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Status Arsip",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val statusChoices = if (archiveType == SecurityArchiveType.INCIDENT_REPORT) {
                        listOf(
                            SecurityArchiveStatus.SELESAI,
                            SecurityArchiveStatus.TINDAK_LANJUT,
                            SecurityArchiveStatus.DARURAT
                        )
                    } else {
                        listOf(
                            SecurityArchiveStatus.ARSIP,
                            SecurityArchiveStatus.SELESAI,
                            SecurityArchiveStatus.TINDAK_LANJUT
                        )
                    }
                    statusChoices.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                val parsedDescState = remember(description) {
                    ArchiveWordDescriptionCodec.parse(description)
                }
                val descSectionTitle = if (archiveType == SecurityArchiveType.INCIDENT_REPORT) {
                    "Kronologi & Tindakan Penanganan"
                } else {
                    "Ringkasan / Keterangan Dokumen"
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (parsedDescState.highlightHex.isNotBlank()) {
                        MediaHelper.parseHexColorOrDefault(parsedDescState.highlightHex, MaterialTheme.colorScheme.surface)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isUploading) { showWordDescriptionEditor = true }
                        .testTag("archive_editor_desc_input")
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
                                    text = descSectionTitle,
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
                                        text = "Mode Word",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (parsedDescState.text.isBlank()) {
                            Text(
                                text = "Ketuk di sini untuk menulis $descSectionTitle dalam mode layar penuh seperti Microsoft Word...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val prefix = when (parsedDescState.bulletStyle) {
                                RichBulletStyle.BULLET -> "• "
                                RichBulletStyle.NUMBERED -> "1. "
                                else -> ""
                            }
                            Text(
                                text = prefix + parsedDescState.text,
                                fontFamily = parsedDescState.fontFamily.composeFamily,
                                fontSize = parsedDescState.fontSizeSp.toInt().sp,
                                fontWeight = if (parsedDescState.bold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (parsedDescState.italic) FontStyle.Italic else FontStyle.Normal,
                                textDecoration = if (parsedDescState.underlined) TextDecoration.Underline else TextDecoration.None,
                                textAlign = parsedDescState.alignment.composeAlign,
                                color = if (parsedDescState.isDefaultStyle) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MediaHelper.parseHexColorOrDefault(parsedDescState.textColorHex, MaterialTheme.colorScheme.onSurface)
                                },
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Attachment Upload Section: ONLY for Dokumen Keamanan (Admin-only). Removed from Laporan Kejadian.
                if (archiveType == SecurityArchiveType.SECURITY_DOCUMENT) {
                    HorizontalDivider()
                    Text(
                        text = "Lampiran Foto Asli / File Dokumen (PDF, Word, Excel)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("archive_upload_photo_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Foto Asli", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                documentPicker.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/msword",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/vnd.ms-excel",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "text/plain",
                                        "image/*",
                                        "*/*"
                                    )
                                )
                            },
                            enabled = !isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("archive_upload_doc_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("File PDF/Doc", maxLines = 1)
                        }
                    }

                    if (hasAnyAttachment) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isPreviewImage) {
                                    SyncedImageView(
                                        mediaUrl = if (pendingPhotoUri == null) attachmentUrl else "",
                                        localUri = pendingPhotoUri,
                                        contentDescription = "Pratinjau foto arsip",
                                        contentScale = ContentScale.Fit,
                                        highResolution = false,
                                        rotationDegrees = attachmentRotation,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.Black.copy(alpha = 0.06f))
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AttachFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = attachmentFileName.ifBlank { "Lampiran terpasang" },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isPreviewImage) {
                                        TextButton(
                                            onClick = { showPhotoStudio = true },
                                            enabled = !isUploading
                                        ) {
                                            Icon(Icons.Filled.CropRotate, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Crop/Putar")
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            pendingPhotoUri = null
                                            pendingDocumentUri = null
                                            pendingCropRect = NormalizedCropRect()
                                            attachmentUrl = ""
                                            attachmentFileName = ""
                                            attachmentMimeType = ""
                                            attachmentByteSize = 0L
                                            attachmentRotation = 0
                                        },
                                        enabled = !isUploading
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Hapus lampiran",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isUploading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Mengunggah file kualitas asli ke server RSMPP...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    if (showWordDescriptionEditor) {
        val descTitle = if (archiveType == SecurityArchiveType.INCIDENT_REPORT) {
            "Mode Word — Kronologi Kejadian"
        } else {
            "Mode Word — Keterangan Dokumen"
        }
        FullScreenWordTextEditor(
            editorTitle = descTitle,
            placeholderText = if (archiveType == SecurityArchiveType.INCIDENT_REPORT) {
                "Ketik kronologi kejadian, waktu, pihak terlibat, dan tindakan penanganan SATPAM..."
            } else {
                "Ketik ringkasan atau keterangan dokumen keamanan lengkap di sini..."
            },
            initialState = ArchiveWordDescriptionCodec.parse(description),
            allowEmptySave = true,
            showIncidentTemplateButton = archiveType == SecurityArchiveType.INCIDENT_REPORT,
            customIncidentTemplates = if (archiveType == SecurityArchiveType.INCIDENT_REPORT) activeIncidentTemplates else emptyList(),
            showParagraphStyleControls = true,
            saveButtonLabel = "Terapkan",
            onDismiss = { showWordDescriptionEditor = false },
            onSave = { editedDoc ->
                description = ArchiveWordDescriptionCodec.encode(editedDoc, maxTotalChars = 6000)
                showWordDescriptionEditor = false
            }
        )
    }

    if (showDatePicker) {
        ArchiveDatePickerModal(
            initialIsoDate = eventDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked ->
                eventDate = picked
                showDatePicker = false
            }
        )
    }

    if (showPhotoStudio && isPreviewImage && archiveType == SecurityArchiveType.SECURITY_DOCUMENT) {
        PhotoRotateCropDialog(
            sourceUri = pendingPhotoUri,
            sourceMediaUrl = if (pendingPhotoUri == null) attachmentUrl else null,
            initialRotationDegrees = attachmentRotation,
            initialCropRect = pendingCropRect,
            onDismiss = { showPhotoStudio = false },
            onApply = { rot, rect ->
                attachmentRotation = rot
                pendingCropRect = rect
                showPhotoStudio = false
            }
        )
    }
}

internal fun archiveStatusColor(status: SecurityArchiveStatus): Color = when (status) {
    SecurityArchiveStatus.SELESAI -> MedicalTeal
    SecurityArchiveStatus.TINDAK_LANJUT -> Color(0xFFD97706)
    SecurityArchiveStatus.DARURAT -> FireCrimson
    SecurityArchiveStatus.ARSIP -> SecurityNavy
}
