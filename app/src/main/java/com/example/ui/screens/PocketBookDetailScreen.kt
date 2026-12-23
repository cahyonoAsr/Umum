package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.OfflinePhotoTextExtractor
import com.example.ai.SpokenTextSegment
import com.example.ai.rememberOfflineTextSpeaker
import com.example.data.ContentBlock
import com.example.data.OriginalPhotoStore
import com.example.data.PocketBookSection
import com.example.data.RichBlockType
import com.example.data.RichBulletStyle
import com.example.ui.responsive.AdaptiveContainer
import com.example.util.MediaHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

private sealed interface AiExtractionSource {
    data class ExistingMedia(
        val mediaUrl: String,
        val caption: String,
        val rotationDegrees: Int = 0
    ) : AiExtractionSource
    data class GalleryUri(val uri: Uri) : AiExtractionSource
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PocketBookDetailScreen(
    section: PocketBookSection,
    canModifyData: Boolean,
    onNavigateBack: () -> Unit,
    onSaveBlocks: (List<ContentBlock>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offlineExtractor = remember { OfflinePhotoTextExtractor() }
    val textSpeaker = rememberOfflineTextSpeaker()

    val handleBack = {
        textSpeaker.stop()
        onNavigateBack()
    }
    BackHandler(onBack = handleBack)

    var showTextEditor by remember { mutableStateOf(false) }
    var showImageEditor by remember { mutableStateOf(false) }
    var showVideoEditor by remember { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf<ContentBlock?>(null) }

    var fullScreenPhotoBlock by remember { mutableStateOf<ContentBlock?>(null) }
    var aiExtractState by remember { mutableStateOf<AiExtractUiState>(AiExtractUiState.Idle) }
    var lastAiSource by remember { mutableStateOf<AiExtractionSource?>(null) }
    var activeAiJob by remember { mutableStateOf<Job?>(null) }

    val textSegments = remember(section.blocks, section.title) {
        section.blocks
            .filter { it.blockType == RichBlockType.TEXT && it.text.isNotBlank() }
            .map { SpokenTextSegment(blockId = it.blockId, text = it.text) }
    }

    fun upsertBlock(updated: ContentBlock) {
        val current = section.blocks.toMutableList()
        val idx = current.indexOfFirst { it.blockId == updated.blockId }
        if (idx >= 0) current[idx] = updated else current.add(updated)
        onSaveBlocks(current)
    }

    fun appendBlocks(newBlocks: List<ContentBlock>) {
        if (newBlocks.isEmpty()) return
        onSaveBlocks(section.blocks + newBlocks)
    }

    fun moveBlock(index: Int, delta: Int) {
        val target = index + delta
        if (target !in section.blocks.indices) return
        val updated = section.blocks.toMutableList()
        val item = updated.removeAt(index)
        updated.add(target, item)
        onSaveBlocks(updated)
    }

    fun deleteBlock(blockId: String) {
        if (textSpeaker.activeBlockId == blockId) textSpeaker.stop()
        onSaveBlocks(section.blocks.filterNot { it.blockId == blockId })
    }

    fun startAiExtraction(source: AiExtractionSource) {
        textSpeaker.stop()
        activeAiJob?.cancel()
        lastAiSource = source
        aiExtractState = AiExtractUiState.Loading("Membaca teks dari foto secara offline...")
        activeAiJob = scope.launch {
            val bitmapResult = when (source) {
                is AiExtractionSource.ExistingMedia ->
                    MediaHelper.loadBitmapForAiFromMediaUrl(
                        context = context,
                        mediaUrl = source.mediaUrl,
                        rotationDegrees = source.rotationDegrees
                    )
                is AiExtractionSource.GalleryUri ->
                    MediaHelper.loadBitmapForAiFromUri(context, source.uri)
            }

            val bitmap = bitmapResult.getOrElse { err ->
                aiExtractState = AiExtractUiState.Error(
                    err.localizedMessage ?: "Gagal membuka foto untuk pembacaan teks offline."
                )
                return@launch
            }

            val sourceGalleryUri = (source as? AiExtractionSource.GalleryUri)?.uri
            val captionHint = (source as? AiExtractionSource.ExistingMedia)?.caption.orEmpty()
            aiExtractState = AiExtractUiState.Loading(
                "AI Offline sedang membaca & merapikan struktur teks dokumen..."
            )

            try {
                val extractResult = offlineExtractor.extractStructuredDocumentOffline(
                    bitmap = bitmap,
                    sectionContextTitle = section.title,
                    imageCaption = captionHint
                )
                extractResult
                    .onSuccess { doc ->
                        aiExtractState = AiExtractUiState.Success(
                            document = doc,
                            optionalSourceUri = sourceGalleryUri
                        )
                    }
                    .onFailure { err ->
                        aiExtractState = AiExtractUiState.Error(
                            err.localizedMessage ?: "Gagal membaca teks dari foto ini secara offline."
                        )
                    }
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
    }

    // Zero-permission Photo Picker for direct AI Extraction from Gallery
    val aiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            startAiExtraction(AiExtractionSource.GalleryUri(uri))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (section.subtitle.isNotBlank()) {
                            Text(
                                text = section.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = handleBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (textSegments.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                if (textSpeaker.isSpeaking) {
                                    textSpeaker.stop()
                                } else {
                                    textSpeaker.speakSegments(textSegments)
                                }
                            },
                            modifier = Modifier.testTag("topbar_speak_all_button")
                        ) {
                            Icon(
                                imageVector = if (textSpeaker.isSpeaking) {
                                    Icons.Filled.StopCircle
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = if (textSpeaker.isSpeaking) {
                                    "Hentikan suara pembaca teks"
                                } else {
                                    "Bacakan semua teks (Offline)"
                                },
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        AdaptiveContainer(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) { metrics ->
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Admin Word-Style Insert Bar + Direct AI Photo Text Extraction
            if (canModifyData) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = metrics.horizontalPadding, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    editingBlock = null
                                    showTextEditor = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_word_text_block_button"),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+ Teks", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    editingBlock = null
                                    showImageEditor = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_image_block_button"),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+ Gambar", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    editingBlock = null
                                    showVideoEditor = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_video_block_button"),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+ Video", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Button(
                            onClick = {
                                aiPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("extract_text_from_gallery_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ekstrak & Rapikan Teks Foto (AI Offline)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Offline Voice Text Reader Control Bar (visible to ALL users whenever text blocks exist)
            if (textSegments.isNotEmpty()) {
                val readerBarColor by animateColorAsState(
                    targetValue = if (textSpeaker.isSpeaking) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    label = "reader_bar_color"
                )
                Surface(
                    color = readerBarColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (textSpeaker.isSpeaking) {
                                        textSpeaker.stop()
                                    } else {
                                        textSpeaker.speakSegments(textSegments)
                                    }
                                },
                                colors = if (textSpeaker.isSpeaking) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("offline_voice_read_all_button")
                            ) {
                                Icon(
                                    imageVector = if (textSpeaker.isSpeaking) {
                                        Icons.Filled.Stop
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (textSpeaker.isSpeaking) {
                                        "Hentikan Pembaca Teks"
                                    } else {
                                        "Baca Teks dengan Suara (Offline)"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = { textSpeaker.cycleSpeechRate() },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("offline_voice_speed_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Speed,
                                    contentDescription = "Ubah kecepatan suara",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val speedLabel = when {
                                    textSpeaker.speechRate < 0.95f -> "0.85x"
                                    textSpeaker.speechRate > 1.15f -> "1.25x"
                                    else -> "1.0x"
                                }
                                Text(speedLabel, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        textSpeaker.statusError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (section.blocks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (canModifyData) {
                                "Belum ada isi konten. Gunakan tombol + Teks, + Gambar, + Video, atau Ekstrak Teks Foto di atas."
                            } else {
                                "Belum ada informasi atau SOP untuk ${section.title}."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val detailListState = rememberLazyListState()
                val numberedMap = remember(section.blocks) {
                    var counter = 0
                    buildMap {
                        for (blk in section.blocks) {
                            if (blk.blockType == RichBlockType.TEXT &&
                                blk.parsedBulletStyle == RichBulletStyle.NUMBERED
                            ) {
                                counter += 1
                                put(blk.blockId, counter)
                            }
                        }
                    }
                }
                LazyColumn(
                    state = detailListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = metrics.horizontalPadding,
                        vertical = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(metrics.cardSpacing)
                ) {
                    itemsIndexed(
                        items = section.blocks,
                        key = { _, b -> b.blockId },
                        contentType = { _, b -> b.type }
                    ) { index, block ->
                        val numberLabel = numberedMap[block.blockId] ?: 0
                        val isThisBlockSpeaking = textSpeaker.isSpeaking && textSpeaker.activeBlockId == block.blockId

                        ContentBlockCard(
                            block = block,
                            numberLabel = numberLabel,
                            canModifyData = canModifyData,
                            canMoveUp = index > 0,
                            canMoveDown = index < section.blocks.lastIndex,
                            isBeingSpoken = isThisBlockSpeaking,
                            onToggleSpeakText = {
                                if (isThisBlockSpeaking) {
                                    textSpeaker.stop()
                                } else {
                                    textSpeaker.speakSingle(block.blockId, block.text)
                                }
                            },
                            onZoomImage = { photoBlock -> fullScreenPhotoBlock = photoBlock },
                            onExtractImageAi = { photoBlock ->
                                startAiExtraction(
                                    AiExtractionSource.ExistingMedia(
                                        mediaUrl = photoBlock.mediaUrl,
                                        caption = photoBlock.caption,
                                        rotationDegrees = photoBlock.normalizedRotationDegrees
                                    )
                                )
                            },
                            onEdit = {
                                editingBlock = block
                                when (block.blockType) {
                                    RichBlockType.TEXT -> showTextEditor = true
                                    RichBlockType.IMAGE -> showImageEditor = true
                                    RichBlockType.VIDEO -> showVideoEditor = true
                                }
                            },
                            onMoveUp = { moveBlock(index, -1) },
                            onMoveDown = { moveBlock(index, 1) },
                            onDelete = { deleteBlock(block.blockId) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
        }
    }

    if (showTextEditor) {
        WordRichTextEditorDialog(
            initialBlock = editingBlock,
            onDismiss = {
                showTextEditor = false
                editingBlock = null
            },
            onSave = { block ->
                showTextEditor = false
                editingBlock = null
                upsertBlock(block)
            }
        )
    }

    if (showImageEditor) {
        ImageBlockEditorDialog(
            initialBlock = editingBlock,
            unitId = section.unitId,
            onDismiss = {
                showImageEditor = false
                editingBlock = null
            },
            onSave = { block ->
                showImageEditor = false
                editingBlock = null
                upsertBlock(block)
            }
        )
    }

    if (showVideoEditor) {
        VideoBlockEditorDialog(
            initialBlock = editingBlock,
            onDismiss = {
                showVideoEditor = false
                editingBlock = null
            },
            onSave = { block ->
                showVideoEditor = false
                editingBlock = null
                upsertBlock(block)
            }
        )
    }

    fullScreenPhotoBlock?.let { photoBlock ->
        FullScreenPhotoViewerDialog(
            mediaUrl = photoBlock.mediaUrl,
            caption = photoBlock.caption.ifBlank { section.title },
            initialRotationDegrees = photoBlock.normalizedRotationDegrees,
            canSaveRotation = canModifyData,
            onSaveRotation = { newRotation ->
                val updated = photoBlock.copy(rotationDegrees = newRotation.toLong())
                fullScreenPhotoBlock = updated
                upsertBlock(updated)
            },
            onDismiss = { fullScreenPhotoBlock = null },
            onExtractTextWithAi = { currentRotation ->
                fullScreenPhotoBlock = null
                startAiExtraction(
                    AiExtractionSource.ExistingMedia(
                        mediaUrl = photoBlock.mediaUrl,
                        caption = photoBlock.caption,
                        rotationDegrees = currentRotation
                    )
                )
            }
        )
    }

    AiExtractTextDialog(
        state = aiExtractState,
        canModifyData = canModifyData,
        onDismiss = {
            activeAiJob?.cancel()
            textSpeaker.stop()
            aiExtractState = AiExtractUiState.Idle
        },
        onRetry = {
            lastAiSource?.let { startAiExtraction(it) }
        },
        onInsertIntoPocketBook = { extractedDoc, includeSourcePhoto ->
            val currentState = aiExtractState as? AiExtractUiState.Success ?: return@AiExtractTextDialog
            val sourceUri = currentState.optionalSourceUri
            if (includeSourcePhoto && sourceUri != null) {
                aiExtractState = currentState.copy(isSaving = true, saveError = null)
                scope.launch {
                    OriginalPhotoStore.uploadOriginalPhotoFromUri(context, sourceUri, section.unitId)
                        .onSuccess { cloudMediaUrl ->
                            val newBlocks = mutableListOf<ContentBlock>()
                            newBlocks.add(
                                ContentBlock(
                                    blockId = "img_${UUID.randomUUID().toString().take(10)}",
                                    type = RichBlockType.IMAGE.name,
                                    mediaUrl = cloudMediaUrl,
                                    caption = extractedDoc.documentTitle
                                )
                            )
                            newBlocks.addAll(extractedDoc.toWordContentBlocks())
                            appendBlocks(newBlocks)
                            aiExtractState = AiExtractUiState.Idle
                        }
                        .onFailure { err ->
                            aiExtractState = currentState.copy(
                                isSaving = false,
                                saveError = err.localizedMessage
                                    ?: "Gagal mengunggah foto asli. Hapus centang foto jika ingin menyimpan teks saja."
                            )
                        }
                }
            } else {
                appendBlocks(extractedDoc.toWordContentBlocks())
                aiExtractState = AiExtractUiState.Idle
            }
        }
    )
}

@Composable
private fun ContentBlockCard(
    block: ContentBlock,
    numberLabel: Int,
    canModifyData: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isBeingSpoken: Boolean,
    onToggleSpeakText: () -> Unit,
    onZoomImage: (ContentBlock) -> Unit,
    onExtractImageAi: (ContentBlock) -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardContainerColor by animateColorAsState(
        targetValue = if (isBeingSpoken) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "block_speaking_bg"
    )
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = if (isBeingSpoken) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.secondary)
        } else {
            null
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            when (block.blockType) {
                RichBlockType.TEXT -> {
                    val calloutBg = MaterialTheme.colorScheme.secondaryContainer
                    val defaultTextColor = MaterialTheme.colorScheme.onSurface
                    val bgColor = remember(block.highlightHex, block.bulletStyle, calloutBg) {
                        if (block.highlightHex.isNotBlank()) {
                            MediaHelper.parseHexColorOrDefault(block.highlightHex, Color.Transparent)
                        } else if (block.parsedBulletStyle == RichBulletStyle.CALLOUT) {
                            calloutBg
                        } else {
                            Color.Transparent
                        }
                    }

                    val textColor = remember(block.textColorHex, defaultTextColor) {
                        MediaHelper.parseHexColorOrDefault(block.textColorHex, defaultTextColor)
                    }

                    val prefix = when (block.parsedBulletStyle) {
                        RichBulletStyle.BULLET -> "• "
                        RichBulletStyle.NUMBERED -> "$numberLabel. "
                        else -> ""
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .then(
                                if (canModifyData) {
                                    Modifier.clickable(onClick = onEdit)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(if (bgColor != Color.Transparent) 12.dp else 4.dp)
                    ) {
                        Text(
                            text = prefix + block.text,
                            fontFamily = block.parsedFontFamily.composeFamily,
                            fontSize = block.fontSizeSp.toInt().sp,
                            lineHeight = (block.fontSizeSp.toInt() + 7).sp,
                            fontWeight = if (block.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (block.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (block.underlined) TextDecoration.Underline else TextDecoration.None,
                            textAlign = block.parsedAlignment.composeAlign,
                            color = textColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Per-block Offline Voice Reader button (available to ALL users)
                    if (block.text.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = onToggleSpeakText,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.testTag("speak_text_block_${block.blockId}")
                            ) {
                                Icon(
                                    imageVector = if (isBeingSpoken) {
                                        Icons.Filled.Stop
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBeingSpoken) "Stop Suara" else "Baca Teks Ini (Suara Offline)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                RichBlockType.IMAGE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp, max = 420.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .clickable { onZoomImage(block) }
                                .testTag("image_block_preview_${block.blockId}"),
                            contentAlignment = Alignment.Center
                        ) {
                            SyncedImageView(
                                mediaUrl = block.mediaUrl,
                                contentDescription = block.caption.ifBlank { "Foto dokumen SOP" },
                                contentScale = ContentScale.Fit,
                                rotationDegrees = block.normalizedRotationDegrees,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 240.dp, max = 420.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Fullscreen,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Ketuk Layar Penuh",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        if (block.caption.isNotBlank()) {
                            Text(
                                text = block.caption,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Quick actions for every photo: Fullscreen Zoom + Offline OCR Text Extraction
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onZoomImage(block) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_fullscreen_photo_${block.blockId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Fullscreen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Layar Penuh", style = MaterialTheme.typography.labelMedium)
                            }

                            FilledTonalButton(
                                onClick = { onExtractImageAi(block) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1.15f)
                                    .testTag("extract_ai_photo_${block.blockId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Baca Teks Offline", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                RichBlockType.VIDEO -> {
                    VideoBlockCard(videoUrl = block.mediaUrl, caption = block.caption)
                }
            }

            if (canModifyData) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canMoveUp) {
                        IconButton(onClick = onMoveUp) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Naikkan", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (canMoveDown) {
                        IconButton(onClick = onMoveDown) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Turunkan", modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.cd_edit),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
