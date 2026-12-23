package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import coil.transform.Transformation
import com.example.data.ContentBlock
import com.example.data.DefaultOperationalUnits
import com.example.data.OriginalPhotoStore
import com.example.data.RichBlockType
import com.example.data.RichBulletStyle
import com.example.data.RichFontFamily
import com.example.data.RichTextAlign
import com.example.util.MediaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun WordRichTextEditorDialog(
    initialBlock: ContentBlock?,
    onDismiss: () -> Unit,
    onSave: (ContentBlock) -> Unit
) {
    FullScreenWordTextEditor(
        editorTitle = if (initialBlock == null) "Mode Word — Tambah Teks / SOP" else "Mode Word — Edit Teks / SOP",
        placeholderText = "Ketik isi teks atau SOP lengkap di sini...",
        initialState = WordDocumentState(
            text = initialBlock?.text.orEmpty(),
            fontFamily = initialBlock?.parsedFontFamily ?: RichFontFamily.DEFAULT,
            fontSizeSp = initialBlock?.fontSizeSp ?: 15L,
            bold = initialBlock?.bold ?: false,
            italic = initialBlock?.italic ?: false,
            underlined = initialBlock?.underlined ?: false,
            alignment = initialBlock?.parsedAlignment ?: RichTextAlign.LEFT,
            bulletStyle = initialBlock?.parsedBulletStyle ?: RichBulletStyle.NONE,
            textColorHex = initialBlock?.textColorHex ?: "#0F172A",
            highlightHex = initialBlock?.highlightHex.orEmpty()
        ),
        allowEmptySave = false,
        showIncidentTemplateButton = false,
        showParagraphStyleControls = true,
        saveButtonLabel = "Simpan Teks",
        onDismiss = onDismiss,
        onSave = { doc ->
            onSave(
                ContentBlock(
                    blockId = initialBlock?.blockId?.ifBlank { null }
                        ?: "blk_${UUID.randomUUID().toString().take(10)}",
                    type = RichBlockType.TEXT.name,
                    text = doc.text.trim(),
                    fontFamily = doc.fontFamily.name,
                    fontSizeSp = doc.fontSizeSp,
                    bold = doc.bold,
                    italic = doc.italic,
                    underlined = doc.underlined,
                    alignment = doc.alignment.name,
                    textColorHex = doc.textColorHex,
                    highlightHex = doc.highlightHex,
                    bulletStyle = doc.bulletStyle.name
                )
            )
        }
    )
}

@Composable
fun ImageBlockEditorDialog(
    initialBlock: ContentBlock?,
    unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
    onDismiss: () -> Unit,
    onSave: (ContentBlock) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mediaUrl by remember { mutableStateOf(initialBlock?.mediaUrl.orEmpty()) }
    var pendingLocalUri by remember { mutableStateOf<Uri?>(null) }
    var pendingMimeType by remember { mutableStateOf<String?>(null) }
    var isCroppedResult by remember { mutableStateOf(false) }
    var rotationDegrees by remember {
        mutableIntStateOf(initialBlock?.normalizedRotationDegrees ?: 0)
    }
    var previewDimensions by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var caption by remember { mutableStateOf(initialBlock?.caption.orEmpty()) }
    var isProcessing by remember { mutableStateOf(false) }
    var processingLabel by remember { mutableStateOf("Memproses foto...") }
    var statusError by remember { mutableStateOf<String?>(null) }
    var showRotateCropStudio by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingLocalUri = uri
            pendingMimeType = null
            isCroppedResult = false
            rotationDegrees = 0
            previewDimensions = null
            statusError = null
        }
    }

    val hasAnyPhoto = pendingLocalUri != null || mediaUrl.isNotBlank()
    val isManagedSyncedPhoto = pendingLocalUri != null ||
        mediaUrl.startsWith("data:image") ||
        OriginalPhotoStore.isCloudOriginalMediaUrl(mediaUrl)

    val isCurrentlyPortrait = previewDimensions?.let { (w, h) -> h >= w } ?: true
    val isCurrentlyLandscape = previewDimensions?.let { (w, h) -> w > h } ?: false

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        title = { Text(if (initialBlock == null) "Tambah Gambar" else "Edit Gambar") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pilih Foto Asli (Tanpa Kompresi)")
                }

                if (isProcessing) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = processingLabel,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (!isManagedSyncedPhoto) {
                    OutlinedTextField(
                        value = mediaUrl,
                        onValueChange = {
                            mediaUrl = it
                            previewDimensions = null
                        },
                        label = { Text("Atau Tempel URL Gambar (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isCroppedResult -> "Foto hasil crop kualitas tinggi siap disimpan"
                                    pendingLocalUri != null -> "Foto asli (tanpa kompresi) siap diunggah saat disimpan"
                                    OriginalPhotoStore.isCloudOriginalMediaUrl(mediaUrl) ->
                                        "Foto kualitas asli (tanpa kompresi) tersinkron ke semua HP"
                                    else -> "Foto galeri siap disinkronkan ke semua HP"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                enabled = !isProcessing,
                                onClick = {
                                    pendingLocalUri = null
                                    pendingMimeType = null
                                    isCroppedResult = false
                                    mediaUrl = ""
                                    rotationDegrees = 0
                                    previewDimensions = null
                                }
                            ) {
                                Text("Ganti")
                            }
                        }
                    }
                }

                if (hasAnyPhoto) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .clickable(enabled = !isProcessing) { showRotateCropStudio = true },
                        contentAlignment = Alignment.Center
                    ) {
                        SyncedImageView(
                            mediaUrl = mediaUrl,
                            localUri = pendingLocalUri,
                            contentDescription = caption.ifBlank { "Pratinjau gambar" },
                            contentScale = ContentScale.Fit,
                            rotationDegrees = rotationDegrees,
                            onDimensionsLoaded = { w, h ->
                                if (w > 0 && h > 0) previewDimensions = w to h
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    }

                    // Rotation (Potret / Landscape / -90° / +90°) + Crop Studio Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Rotasi & Crop Foto",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${if (isCurrentlyLandscape) "Landscape" else "Potret"} • ${rotationDegrees}°",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            // Potret / Landscape Quick Toggle Chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = isCurrentlyPortrait,
                                    enabled = !isProcessing,
                                    onClick = {
                                        if (!isCurrentlyPortrait) {
                                            rotationDegrees = MediaHelper.normalizeRotationDegrees(rotationDegrees + 90)
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.StayCurrentPortrait,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Potret") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("image_editor_portrait_chip")
                                )
                                FilterChip(
                                    selected = isCurrentlyLandscape,
                                    enabled = !isProcessing,
                                    onClick = {
                                        if (!isCurrentlyLandscape) {
                                            rotationDegrees = MediaHelper.normalizeRotationDegrees(rotationDegrees + 90)
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.StayCurrentLandscape,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Landscape") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("image_editor_landscape_chip")
                                )
                            }

                            // Fine 90° Rotation + Crop Button Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        rotationDegrees = MediaHelper.normalizeRotationDegrees(rotationDegrees - 90)
                                    },
                                    enabled = !isProcessing,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("image_editor_rotate_left")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                                        contentDescription = "Putar kiri 90 derajat",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        rotationDegrees = MediaHelper.normalizeRotationDegrees(rotationDegrees + 90)
                                    },
                                    enabled = !isProcessing,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("image_editor_rotate_right")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                        contentDescription = "Putar kanan 90 derajat",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { showRotateCropStudio = true },
                                    enabled = !isProcessing,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("image_editor_open_crop_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Crop,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Crop Foto", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Keterangan Gambar (Opsional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (statusError != null) {
                    Text(
                        text = statusError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val localToUpload = pendingLocalUri
                    if (localToUpload != null) {
                        isProcessing = true
                        processingLabel = if (isCroppedResult) {
                            "Mengunggah foto hasil crop kualitas tinggi..."
                        } else {
                            "Mengunggah foto kualitas asli (tanpa kompresi)..."
                        }
                        statusError = null
                        scope.launch {
                            val uploadResult = if (pendingMimeType != null) {
                                val bytes = withContext(Dispatchers.IO) {
                                    runCatching {
                                        context.contentResolver.openInputStream(localToUpload)?.use { it.readBytes() }
                                    }.getOrNull()
                                }
                                if (bytes == null) {
                                    Result.failure(IllegalStateException("Gagal membaca hasil potong foto."))
                                } else {
                                    OriginalPhotoStore.uploadOriginalPhotoBytes(
                                        context = context,
                                        originalBytes = bytes,
                                        preferredMimeType = pendingMimeType!!,
                                        unitId = unitId
                                    )
                                }
                            } else {
                                OriginalPhotoStore.uploadOriginalPhotoFromUri(context, localToUpload, unitId)
                            }

                            uploadResult
                                .onSuccess { cloudMediaUrl ->
                                    isProcessing = false
                                    onSave(
                                        ContentBlock(
                                            blockId = initialBlock?.blockId?.ifBlank { null }
                                                ?: "img_${UUID.randomUUID().toString().take(10)}",
                                            type = RichBlockType.IMAGE.name,
                                            mediaUrl = cloudMediaUrl,
                                            caption = caption.trim(),
                                            rotationDegrees = rotationDegrees.toLong()
                                        )
                                    )
                                }
                                .onFailure { err ->
                                    isProcessing = false
                                    statusError = err.localizedMessage ?: "Gagal mengunggah foto kualitas asli."
                                }
                        }
                    } else {
                        onSave(
                            ContentBlock(
                                blockId = initialBlock?.blockId?.ifBlank { null }
                                    ?: "img_${UUID.randomUUID().toString().take(10)}",
                                type = RichBlockType.IMAGE.name,
                                mediaUrl = mediaUrl.trim(),
                                caption = caption.trim(),
                                rotationDegrees = rotationDegrees.toLong()
                            )
                        )
                    }
                },
                enabled = hasAnyPhoto && !isProcessing,
                modifier = Modifier.testTag("image_editor_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessing
            ) { Text("Batal") }
        }
    )

    if (showRotateCropStudio && hasAnyPhoto) {
        PhotoRotateCropDialog(
            sourceUri = pendingLocalUri,
            sourceMediaUrl = if (pendingLocalUri == null) mediaUrl else null,
            initialRotationDegrees = rotationDegrees,
            onDismiss = { showRotateCropStudio = false },
            onApply = { newRotation, cropRect ->
                showRotateCropStudio = false
                if (cropRect.isFullImage) {
                    // Lossless orientation update — zero re-encoding!
                    rotationDegrees = newRotation
                } else {
                    isProcessing = true
                    processingLabel = "Memotong foto pada resolusi penuh..."
                    statusError = null
                    scope.launch {
                        MediaHelper.cropAndRotateToHighQualityBytes(
                            context = context,
                            sourceUri = pendingLocalUri,
                            sourceMediaUrl = if (pendingLocalUri == null) mediaUrl else null,
                            rotationDegrees = newRotation,
                            cropRect = cropRect
                        ).onSuccess { (croppedBytes, mimeType) ->
                            val tempFile = withContext(Dispatchers.IO) {
                                val dir = File(context.cacheDir, "rsmpp_crop_tmp").apply { mkdirs() }
                                val ext = if (mimeType.contains("png")) "png" else "jpg"
                                File(dir, "crop_${UUID.randomUUID().toString().take(10)}.$ext").apply {
                                    writeBytes(croppedBytes)
                                }
                            }
                            pendingLocalUri = Uri.fromFile(tempFile)
                            pendingMimeType = mimeType
                            isCroppedResult = true
                            rotationDegrees = 0
                            previewDimensions = null
                            isProcessing = false
                        }.onFailure { err ->
                            statusError = err.localizedMessage ?: "Gagal memotong foto."
                            isProcessing = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun VideoBlockEditorDialog(
    initialBlock: ContentBlock?,
    onDismiss: () -> Unit,
    onSave: (ContentBlock) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var videoUrl by remember { mutableStateOf(initialBlock?.mediaUrl.orEmpty()) }
    var caption by remember { mutableStateOf(initialBlock?.caption.orEmpty()) }
    var isProcessing by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessing = true
            statusError = null
            scope.launch {
                MediaHelper.copyVideoUriToPrivateStorage(context, uri)
                    .onSuccess { localUri ->
                        videoUrl = localUri
                        isProcessing = false
                    }
                    .onFailure { err ->
                        statusError = err.localizedMessage ?: "Gagal menyalin video."
                        isProcessing = false
                    }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialBlock == null) "Tambah Video" else "Edit Video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Gunakan URL video online (MP4 / YouTube / Google Drive) agar dapat diputar di semua perangkat petugas, atau pilih video lokal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("URL Video (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    enabled = !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.VideoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pilih Video dari Perangkat")
                }
                if (isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Judul / Keterangan Video") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (statusError != null) {
                    Text(
                        text = statusError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ContentBlock(
                            blockId = initialBlock?.blockId?.ifBlank { null }
                                ?: "vid_${UUID.randomUUID().toString().take(10)}",
                            type = RichBlockType.VIDEO.name,
                            mediaUrl = videoUrl.trim(),
                            caption = caption.trim()
                        )
                    )
                },
                enabled = videoUrl.isNotBlank() && !isProcessing
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

private class CoilRotationTransformation(
    private val degrees: Int
) : Transformation {
    override val cacheKey: String = "rsmpp_rotate_$degrees"

    override suspend fun transform(input: android.graphics.Bitmap, size: CoilSize): android.graphics.Bitmap {
        val norm = MediaHelper.normalizeRotationDegrees(degrees)
        if (norm == 0) return input
        val matrix = android.graphics.Matrix().apply { postRotate(norm.toFloat()) }
        return android.graphics.Bitmap.createBitmap(input, 0, 0, input.width, input.height, matrix, true)
    }
}

@Composable
fun SyncedImageView(
    mediaUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    highResolution: Boolean = false,
    rotationDegrees: Int = 0,
    localUri: Uri? = null,
    onDimensionsLoaded: ((width: Int, height: Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val normRotation = MediaHelper.normalizeRotationDegrees(rotationDegrees)
    val isManagedPhoto = localUri != null ||
        mediaUrl.startsWith("data:image") ||
        OriginalPhotoStore.isCloudOriginalMediaUrl(mediaUrl)

    if (isManagedPhoto) {
        val cachedBitmap = remember(localUri, mediaUrl, highResolution, normRotation) {
            if (localUri == null) {
                MediaHelper.getCachedPhotoBitmap(mediaUrl, highResolution, normRotation)
            } else {
                null
            }
        }
        val decodeState by produceState(
            initialValue = cachedBitmap to (cachedBitmap != null),
            key1 = localUri,
            key2 = mediaUrl,
            key3 = "${highResolution}_$normRotation"
        ) {
            if (cachedBitmap == null) {
                val decoded = if (localUri != null) {
                    MediaHelper.loadDisplayImageBitmapFromUriAsync(
                        context = context,
                        uri = localUri,
                        maxDimension = if (highResolution) 4096 else 1800,
                        rotationDegrees = normRotation
                    )
                } else {
                    MediaHelper.loadDisplayImageBitmapAsync(
                        context = context,
                        mediaUrl = mediaUrl,
                        highResolution = highResolution,
                        rotationDegrees = normRotation
                    )
                }
                value = decoded to true
            }
        }
        val (decodedBitmap, isFinished) = decodeState
        val activeBitmap = cachedBitmap ?: decodedBitmap

        LaunchedEffect(activeBitmap) {
            if (activeBitmap != null) {
                onDimensionsLoaded?.invoke(activeBitmap.width, activeBitmap.height)
            }
        }

        if (cachedBitmap != null) {
            Image(
                bitmap = cachedBitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            Crossfade(
                targetState = decodedBitmap to isFinished,
                animationSpec = tween(durationMillis = 180),
                label = "synced_image_fade"
            ) { (bitmap, finished) ->
                when {
                    bitmap != null -> {
                        Image(
                            bitmap = bitmap,
                            contentDescription = contentDescription,
                            contentScale = contentScale,
                            modifier = modifier
                        )
                    }

                    !finished -> {
                        Box(
                            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    else -> {
                        Box(
                            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Gambar tidak dapat dimuat", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    } else {
        val request = remember(context, mediaUrl, normRotation) {
            ImageRequest.Builder(context)
                .data(mediaUrl)
                .apply {
                    if (normRotation != 0) {
                        transformations(CoilRotationTransformation(normRotation))
                    }
                }
                .crossfade(180)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            onSuccess = { state ->
                val d = state.result.drawable
                if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                    onDimensionsLoaded?.invoke(d.intrinsicWidth, d.intrinsicHeight)
                }
            },
            modifier = modifier
        )
    }
}

@Composable
fun VideoBlockCard(
    videoUrl: String,
    caption: String
) {
    val context = LocalContext.current
    var isPlayingInline by remember(videoUrl) { mutableStateOf(false) }
    val canPlayInline = remember(videoUrl) { MediaHelper.isDirectPlayableVideo(videoUrl) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isPlayingInline && canPlayInline) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(videoUrl))
                            setOnPreparedListener { start() }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (canPlayInline) {
                            isPlayingInline = true
                        } else {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(videoUrl)))
                            }
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (canPlayInline) Icons.Filled.PlayArrow else Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Putar Video",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = caption.ifBlank { "Video Panduan Satpam" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (canPlayInline) "Ketuk untuk memutar video langsung" else "Ketuk untuk membuka tautan video",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
        if (caption.isNotBlank() && isPlayingInline) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
