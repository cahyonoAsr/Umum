package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.CropLandscape
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.MediaHelper
import com.example.util.MediaHelper.NormalizedCropRect
import kotlin.math.hypot
import kotlin.math.min

private enum class CropAspectPreset(val label: String, val ratio: Float?) {
    FREE("Bebas", null),
    PORTRAIT("Potret 3:4", 3f / 4f),
    LANDSCAPE("Landscape 4:3", 4f / 3f),
    SQUARE("1:1", 1f)
}

private enum class CropDragHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
    MOVE
}

/**
 * Full-screen interactive Photo Studio editor for rotating (Portrait / Landscape / -90° / +90°)
 * and pixel-accurate cropping before saving at full original clarity.
 */
@Composable
fun PhotoRotateCropDialog(
    sourceUri: Uri? = null,
    sourceMediaUrl: String? = null,
    initialRotationDegrees: Int = 0,
    initialCropRect: NormalizedCropRect = NormalizedCropRect(),
    onDismiss: () -> Unit,
    onApply: (rotationDegrees: Int, cropRect: NormalizedCropRect) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var rotationDegrees by remember(sourceUri, sourceMediaUrl) {
        mutableIntStateOf(MediaHelper.normalizeRotationDegrees(initialRotationDegrees))
    }
    var cropRect by remember(sourceUri, sourceMediaUrl) {
        mutableStateOf(initialCropRect)
    }
    var selectedPreset by remember(sourceUri, sourceMediaUrl) {
        mutableStateOf(CropAspectPreset.FREE)
    }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val previewState by produceState<Pair<androidx.compose.ui.graphics.ImageBitmap?, Boolean>>(
        initialValue = null to false,
        key1 = sourceUri,
        key2 = sourceMediaUrl,
        key3 = rotationDegrees
    ) {
        val decoded = when {
            sourceUri != null -> MediaHelper.loadDisplayImageBitmapFromUriAsync(
                context = context,
                uri = sourceUri,
                maxDimension = 1800,
                rotationDegrees = rotationDegrees
            )

            !sourceMediaUrl.isNullOrBlank() -> MediaHelper.loadDisplayImageBitmapAsync(
                context = context,
                mediaUrl = sourceMediaUrl,
                highResolution = false,
                rotationDegrees = rotationDegrees
            )

            else -> null
        }
        value = decoded to true
    }

    val previewBitmap = previewState.first
    val isPreviewLoaded = previewState.second
    val isCurrentlyPortrait = previewBitmap == null || previewBitmap.height >= previewBitmap.width
    val isCurrentlyLandscape = previewBitmap != null && previewBitmap.width > previewBitmap.height

    val fittedImageRect = remember(canvasSize, previewBitmap) {
        if (previewBitmap == null || canvasSize.width <= 0 || canvasSize.height <= 0) {
            Rect.Zero
        } else {
            val containerW = canvasSize.width.toFloat()
            val containerH = canvasSize.height.toFloat()
            val imgW = previewBitmap.width.toFloat().coerceAtLeast(1f)
            val imgH = previewBitmap.height.toFloat().coerceAtLeast(1f)
            val scale = min(containerW / imgW, containerH / imgH)
            val drawW = imgW * scale
            val drawH = imgH * scale
            val offsetX = (containerW - drawW) / 2f
            val offsetY = (containerH - drawH) / 2f
            Rect(offsetX, offsetY, offsetX + drawW, offsetY + drawH)
        }
    }

    fun applyAspectPreset(preset: CropAspectPreset) {
        selectedPreset = preset
        val ratio = preset.ratio
        if (ratio == null || previewBitmap == null) {
            cropRect = NormalizedCropRect()
            return
        }
        val imgAspect = previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f)
        // Normalized box width/height ratio = ratio / imgAspect
        val normRatio = ratio / imgAspect
        val targetW: Float
        val targetH: Float
        if (normRatio >= 1f) {
            targetW = 0.92f
            targetH = (targetW / normRatio).coerceIn(0.15f, 0.92f)
        } else {
            targetH = 0.92f
            targetW = (targetH * normRatio).coerceIn(0.15f, 0.92f)
        }
        val left = (1f - targetW) / 2f
        val top = (1f - targetH) / 2f
        cropRect = NormalizedCropRect(left, top, left + targetW, top + targetH)
    }

    fun rotateBy(deltaDegrees: Int) {
        rotationDegrees = MediaHelper.normalizeRotationDegrees(rotationDegrees + deltaDegrees)
        cropRect = NormalizedCropRect()
        selectedPreset = CropAspectPreset.FREE
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0F18))
        ) {
            // Top Studio Bar
            Surface(
                color = Color(0xFF101929),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("photo_crop_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Batal edit foto",
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "Rotasi & Crop Foto",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            val orientLabel = if (isCurrentlyLandscape) "Landscape" else "Potret"
                            val cropLabel = if (cropRect.isFullImage) "Utuh" else "Dipotong"
                            Text(
                                text = "$orientLabel • ${rotationDegrees}° • $cropLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF5EEAD4)
                            )
                        }
                    }

                    Button(
                        onClick = { onApply(rotationDegrees, cropRect) },
                        enabled = previewBitmap != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("photo_crop_apply_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Terapkan", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Interactive Photo + Draggable Crop Canvas
            val handleHitRadiusPx = with(density) { 34.dp.toPx() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .onSizeChanged { canvasSize = it },
                contentAlignment = Alignment.Center
            ) {
                when {
                    previewBitmap != null -> {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Pratinjau foto untuk rotasi dan potong",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (fittedImageRect.width > 1f && fittedImageRect.height > 1f) {
                            var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
                            val lockedRatio = selectedPreset.ratio
                            val imgAspect = previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f)

                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(fittedImageRect, lockedRatio, imgAspect) {
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val boxLeft = fittedImageRect.left + cropRect.left * fittedImageRect.width
                                                val boxTop = fittedImageRect.top + cropRect.top * fittedImageRect.height
                                                val boxRight = fittedImageRect.left + cropRect.right * fittedImageRect.width
                                                val boxBottom = fittedImageRect.top + cropRect.bottom * fittedImageRect.height

                                                activeHandle = detectCropHandle(
                                                    touch = startOffset,
                                                    left = boxLeft,
                                                    top = boxTop,
                                                    right = boxRight,
                                                    bottom = boxBottom,
                                                    hitRadius = handleHitRadiusPx
                                                )
                                            },
                                            onDragEnd = { activeHandle = CropDragHandle.NONE },
                                            onDragCancel = { activeHandle = CropDragHandle.NONE },
                                            onDrag = { change, dragAmount ->
                                                if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                                                change.consume()
                                                val dx = dragAmount.x / fittedImageRect.width
                                                val dy = dragAmount.y / fittedImageRect.height
                                                cropRect = updateCropRectOnDrag(
                                                    current = cropRect,
                                                    handle = activeHandle,
                                                    dx = dx,
                                                    dy = dy,
                                                    lockedAspectRatio = lockedRatio,
                                                    imageAspect = imgAspect
                                                )
                                            }
                                        )
                                    }
                            ) {
                                val cLeft = fittedImageRect.left + cropRect.left * fittedImageRect.width
                                val cTop = fittedImageRect.top + cropRect.top * fittedImageRect.height
                                val cRight = fittedImageRect.left + cropRect.right * fittedImageRect.width
                                val cBottom = fittedImageRect.top + cropRect.bottom * fittedImageRect.height
                                val cWidth = (cRight - cLeft).coerceAtLeast(1f)
                                val cHeight = (cBottom - cTop).coerceAtLeast(1f)

                                // Semi-transparent scrim outside crop frame (restricted to image bounds)
                                val scrimColor = Color.Black.copy(alpha = 0.62f)
                                // Top scrim
                                drawRect(
                                    color = scrimColor,
                                    topLeft = Offset(fittedImageRect.left, fittedImageRect.top),
                                    size = Size(fittedImageRect.width, (cTop - fittedImageRect.top).coerceAtLeast(0f))
                                )
                                // Bottom scrim
                                drawRect(
                                    color = scrimColor,
                                    topLeft = Offset(fittedImageRect.left, cBottom),
                                    size = Size(fittedImageRect.width, (fittedImageRect.bottom - cBottom).coerceAtLeast(0f))
                                )
                                // Left scrim
                                drawRect(
                                    color = scrimColor,
                                    topLeft = Offset(fittedImageRect.left, cTop),
                                    size = Size((cLeft - fittedImageRect.left).coerceAtLeast(0f), cHeight)
                                )
                                // Right scrim
                                drawRect(
                                    color = scrimColor,
                                    topLeft = Offset(cRight, cTop),
                                    size = Size((fittedImageRect.right - cRight).coerceAtLeast(0f), cHeight)
                                )

                                // Rule-of-thirds guide lines
                                val gridColor = Color.White.copy(alpha = 0.42f)
                                val gridStroke = 1.dp.toPx()
                                for (i in 1..2) {
                                    val gx = cLeft + cWidth * (i / 3f)
                                    val gy = cTop + cHeight * (i / 3f)
                                    drawLine(gridColor, Offset(gx, cTop), Offset(gx, cBottom), strokeWidth = gridStroke)
                                    drawLine(gridColor, Offset(cLeft, gy), Offset(cRight, gy), strokeWidth = gridStroke)
                                }

                                // Outer crisp border
                                drawRect(
                                    color = Color.White,
                                    topLeft = Offset(cLeft, cTop),
                                    size = Size(cWidth, cHeight),
                                    style = Stroke(width = 2.dp.toPx())
                                )

                                // Corner L-handles for easy dragging
                                val handleColor = Color(0xFF2DD4BF)
                                val handleLen = min(24.dp.toPx(), min(cWidth, cHeight) / 3f)
                                val handleStroke = 4.dp.toPx()
                                // Top-Left
                                drawLine(handleColor, Offset(cLeft, cTop), Offset(cLeft + handleLen, cTop), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(cLeft, cTop), Offset(cLeft, cTop + handleLen), handleStroke, StrokeCap.Round)
                                // Top-Right
                                drawLine(handleColor, Offset(cRight, cTop), Offset(cRight - handleLen, cTop), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(cRight, cTop), Offset(cRight, cTop + handleLen), handleStroke, StrokeCap.Round)
                                // Bottom-Left
                                drawLine(handleColor, Offset(cLeft, cBottom), Offset(cLeft + handleLen, cBottom), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(cLeft, cBottom), Offset(cLeft, cBottom - handleLen), handleStroke, StrokeCap.Round)
                                // Bottom-Right
                                drawLine(handleColor, Offset(cRight, cBottom), Offset(cRight - handleLen, cBottom), handleStroke, StrokeCap.Round)
                                drawLine(handleColor, Offset(cRight, cBottom), Offset(cRight, cBottom - handleLen), handleStroke, StrokeCap.Round)

                                // Edge midpoint bars
                                val edgeBar = min(18.dp.toPx(), min(cWidth, cHeight) / 4f)
                                val midX = (cLeft + cRight) / 2f
                                val midY = (cTop + cBottom) / 2f
                                drawLine(Color.White, Offset(midX - edgeBar / 2, cTop), Offset(midX + edgeBar / 2, cTop), 3.dp.toPx(), StrokeCap.Round)
                                drawLine(Color.White, Offset(midX - edgeBar / 2, cBottom), Offset(midX + edgeBar / 2, cBottom), 3.dp.toPx(), StrokeCap.Round)
                                drawLine(Color.White, Offset(cLeft, midY - edgeBar / 2), Offset(cLeft, midY + edgeBar / 2), 3.dp.toPx(), StrokeCap.Round)
                                drawLine(Color.White, Offset(cRight, midY - edgeBar / 2), Offset(cRight, midY + edgeBar / 2), 3.dp.toPx(), StrokeCap.Round)
                            }
                        }
                    }

                    !isPreviewLoaded -> {
                        CircularProgressIndicator(color = Color(0xFF2DD4BF))
                    }

                    else -> {
                        Text(
                            text = "Foto tidak dapat dimuat untuk diedit.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Bottom Studio Controls: Orientation (Potret / Landscape) + Rotate -90°/+90° + Crop Presets
            Surface(
                color = Color(0xFF101929),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Geser sudut/sisi kotak hijau untuk memotong area foto yang diinginkan",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )

                    // Row 1: Orientation (Potret / Landscape) + Rotate -90° / +90°
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = isCurrentlyPortrait,
                                onClick = {
                                    if (!isCurrentlyPortrait) rotateBy(90)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.StayCurrentPortrait,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Potret") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0D7C7B),
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White,
                                    containerColor = Color.White.copy(alpha = 0.1f),
                                    labelColor = Color.White.copy(alpha = 0.85f),
                                    iconColor = Color.White.copy(alpha = 0.85f)
                                ),
                                modifier = Modifier.testTag("photo_crop_orientation_portrait")
                            )

                            FilterChip(
                                selected = isCurrentlyLandscape,
                                onClick = {
                                    if (!isCurrentlyLandscape) rotateBy(90)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.StayCurrentLandscape,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Landscape") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0D7C7B),
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White,
                                    containerColor = Color.White.copy(alpha = 0.1f),
                                    labelColor = Color.White.copy(alpha = 0.85f),
                                    iconColor = Color.White.copy(alpha = 0.85f)
                                ),
                                modifier = Modifier.testTag("photo_crop_orientation_landscape")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                IconButton(
                                    onClick = { rotateBy(-90) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("photo_crop_rotate_left")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                                        contentDescription = "Putar kiri 90 derajat",
                                        tint = Color.White
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                IconButton(
                                    onClick = { rotateBy(90) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("photo_crop_rotate_right")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                        contentDescription = "Putar kanan 90 derajat",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Row 2: Crop Aspect Ratio Presets + Reset
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(CropAspectPreset.entries) { preset ->
                                val icon = when (preset) {
                                    CropAspectPreset.FREE -> Icons.Filled.CropFree
                                    CropAspectPreset.PORTRAIT -> Icons.Filled.CropPortrait
                                    CropAspectPreset.LANDSCAPE -> Icons.Filled.CropLandscape
                                    CropAspectPreset.SQUARE -> Icons.Filled.CropSquare
                                }
                                FilterChip(
                                    selected = selectedPreset == preset,
                                    onClick = { applyAspectPreset(preset) },
                                    leadingIcon = {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF1D4ED8),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color.White,
                                        containerColor = Color.White.copy(alpha = 0.08f),
                                        labelColor = Color.White.copy(alpha = 0.85f),
                                        iconColor = Color.White.copy(alpha = 0.85f)
                                    )
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                rotationDegrees = 0
                                cropRect = NormalizedCropRect()
                                selectedPreset = CropAspectPreset.FREE
                            },
                            modifier = Modifier.testTag("photo_crop_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", color = Color(0xFFFDE68A))
                        }
                    }
                }
            }
        }
    }
}

private fun detectCropHandle(
    touch: Offset,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    hitRadius: Float
): CropDragHandle {
    val corners = listOf(
        CropDragHandle.TOP_LEFT to Offset(left, top),
        CropDragHandle.TOP_RIGHT to Offset(right, top),
        CropDragHandle.BOTTOM_LEFT to Offset(left, bottom),
        CropDragHandle.BOTTOM_RIGHT to Offset(right, bottom)
    )
    val nearestCorner = corners
        .map { (handle, pt) -> handle to hypot(touch.x - pt.x, touch.y - pt.y) }
        .minByOrNull { it.second }
    if (nearestCorner != null && nearestCorner.second <= hitRadius) {
        return nearestCorner.first
    }

    val nearLeft = kotlin.math.abs(touch.x - left) <= hitRadius && touch.y in (top - hitRadius)..(bottom + hitRadius)
    val nearRight = kotlin.math.abs(touch.x - right) <= hitRadius && touch.y in (top - hitRadius)..(bottom + hitRadius)
    val nearTop = kotlin.math.abs(touch.y - top) <= hitRadius && touch.x in (left - hitRadius)..(right + hitRadius)
    val nearBottom = kotlin.math.abs(touch.y - bottom) <= hitRadius && touch.x in (left - hitRadius)..(right + hitRadius)

    return when {
        nearLeft -> CropDragHandle.LEFT
        nearRight -> CropDragHandle.RIGHT
        nearTop -> CropDragHandle.TOP
        nearBottom -> CropDragHandle.BOTTOM
        touch.x in left..right && touch.y in top..bottom -> CropDragHandle.MOVE
        else -> CropDragHandle.NONE
    }
}

private fun updateCropRectOnDrag(
    current: NormalizedCropRect,
    handle: CropDragHandle,
    dx: Float,
    dy: Float,
    lockedAspectRatio: Float?,
    imageAspect: Float
): NormalizedCropRect {
    val minSize = 0.12f

    if (handle == CropDragHandle.MOVE) {
        val w = current.width
        val h = current.height
        val newLeft = (current.left + dx).coerceIn(0f, 1f - w)
        val newTop = (current.top + dy).coerceIn(0f, 1f - h)
        return NormalizedCropRect(newLeft, newTop, newLeft + w, newTop + h)
    }

    var l = current.left
    var t = current.top
    var r = current.right
    var b = current.bottom

    when (handle) {
        CropDragHandle.LEFT -> l = (l + dx).coerceIn(0f, r - minSize)
        CropDragHandle.RIGHT -> r = (r + dx).coerceIn(l + minSize, 1f)
        CropDragHandle.TOP -> t = (t + dy).coerceIn(0f, b - minSize)
        CropDragHandle.BOTTOM -> b = (b + dy).coerceIn(t + minSize, 1f)
        CropDragHandle.TOP_LEFT -> {
            l = (l + dx).coerceIn(0f, r - minSize)
            t = (t + dy).coerceIn(0f, b - minSize)
        }
        CropDragHandle.TOP_RIGHT -> {
            r = (r + dx).coerceIn(l + minSize, 1f)
            t = (t + dy).coerceIn(0f, b - minSize)
        }
        CropDragHandle.BOTTOM_LEFT -> {
            l = (l + dx).coerceIn(0f, r - minSize)
            b = (b + dy).coerceIn(t + minSize, 1f)
        }
        CropDragHandle.BOTTOM_RIGHT -> {
            r = (r + dx).coerceIn(l + minSize, 1f)
            b = (b + dy).coerceIn(t + minSize, 1f)
        }
        else -> Unit
    }

    if (lockedAspectRatio != null && imageAspect > 0f) {
        val normRatio = lockedAspectRatio / imageAspect // target (width / height) in normalized coords
        val w = (r - l).coerceAtLeast(minSize)
        var targetH = w / normRatio
        when (handle) {
            CropDragHandle.TOP_LEFT, CropDragHandle.TOP_RIGHT, CropDragHandle.TOP -> {
                if (b - targetH < 0f) {
                    targetH = b
                    val adjW = (targetH * normRatio).coerceAtLeast(minSize)
                    if (handle == CropDragHandle.TOP_LEFT) l = (r - adjW).coerceAtLeast(0f)
                    else r = (l + adjW).coerceAtMost(1f)
                }
                t = (b - targetH).coerceIn(0f, b - minSize)
            }
            else -> {
                if (t + targetH > 1f) {
                    targetH = 1f - t
                    val adjW = (targetH * normRatio).coerceAtLeast(minSize)
                    if (handle == CropDragHandle.BOTTOM_LEFT || handle == CropDragHandle.LEFT) {
                        l = (r - adjW).coerceAtLeast(0f)
                    } else {
                        r = (l + adjW).coerceAtMost(1f)
                    }
                }
                b = (t + targetH).coerceIn(t + minSize, 1f)
            }
        }
    }

    return NormalizedCropRect(
        left = l.coerceIn(0f, 1f - minSize),
        top = t.coerceIn(0f, 1f - minSize),
        right = r.coerceIn(minSize, 1f),
        bottom = b.coerceIn(minSize, 1f)
    )
}
