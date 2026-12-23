package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.MediaHelper
import kotlin.math.roundToInt

/**
 * Edge-to-edge full-screen zoomable photo viewer with pinch-to-zoom (1x..5x),
 * drag-to-pan, double-tap toggle, quick 90° rotation (with admin save), and Offline AI OCR.
 */
@Composable
fun FullScreenPhotoViewerDialog(
    mediaUrl: String,
    caption: String,
    initialRotationDegrees: Int = 0,
    canSaveRotation: Boolean = false,
    onSaveRotation: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit,
    onExtractTextWithAi: (currentRotationDegrees: Int) -> Unit
) {
    var scale by remember(mediaUrl) { mutableFloatStateOf(1f) }
    var offset by remember(mediaUrl) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var showChrome by remember { mutableStateOf(true) }
    val normalizedInitial = remember(initialRotationDegrees) {
        MediaHelper.normalizeRotationDegrees(initialRotationDegrees)
    }
    var activeRotation by remember(mediaUrl, normalizedInitial) {
        mutableIntStateOf(normalizedInitial)
    }

    fun clampOffset(candidate: Offset, targetScale: Float): Offset {
        if (targetScale <= 1f || containerSize.width == 0 || containerSize.height == 0) {
            return Offset.Zero
        }
        val maxX = (containerSize.width * (targetScale - 1f)) / 2f
        val maxY = (containerSize.height * (targetScale - 1f)) / 2f
        return Offset(
            x = candidate.x.coerceIn(-maxX, maxX),
            y = candidate.y.coerceIn(-maxY, maxY)
        )
    }

    fun updateZoom(newScale: Float) {
        val clamped = newScale.coerceIn(1f, 5f)
        scale = clamped
        offset = if (clamped <= 1.01f) Offset.Zero else clampOffset(offset, clamped)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clipToBounds()
                .onSizeChanged { containerSize = it }
                .pointerInput(mediaUrl) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale <= 1.01f) {
                            Offset.Zero
                        } else {
                            clampOffset(offset + pan, nextScale)
                        }
                    }
                }
                .pointerInput(mediaUrl) {
                    detectTapGestures(
                        onTap = { showChrome = !showChrome },
                        onDoubleTap = {
                            if (scale > 1.25f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                                offset = Offset.Zero
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // Full-screen fitted image decoded at full native uncompressed resolution (up to 4096px)
            SyncedImageView(
                mediaUrl = mediaUrl,
                contentDescription = caption.ifBlank { "Tampilan penuh foto dokumen" },
                contentScale = ContentScale.Fit,
                highResolution = true,
                rotationDegrees = activeRotation,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )

            if (showChrome) {
                // Top Floating Overlay Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = caption.ifBlank { "Foto Dokumen" },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val qualityPrefix = if (com.example.data.OriginalPhotoStore.isCloudOriginalMediaUrl(mediaUrl)) {
                                "Kualitas Asli • "
                            } else {
                                ""
                            }
                            Text(
                                text = "${qualityPrefix}${activeRotation}° • Zoom ${(scale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }

                        if (canSaveRotation && activeRotation != normalizedInitial && onSaveRotation != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onSaveRotation(activeRotation) },
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("fullscreen_save_rotation_button")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Simpan Rotasi", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("fullscreen_photo_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Tutup tampilan penuh",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Bottom Floating Control & AI Extract Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Zoom + Quick Rotate controls
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { updateZoom(scale - 0.5f) },
                                    enabled = scale > 1.01f,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("fullscreen_zoom_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ZoomOut,
                                        contentDescription = "Perkecil foto",
                                        tint = if (scale > 1.01f) Color.White else Color.White.copy(alpha = 0.35f)
                                    )
                                }
                                IconButton(
                                    onClick = { updateZoom(1f) },
                                    enabled = scale > 1.01f,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("fullscreen_zoom_reset_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Reset zoom",
                                        tint = if (scale > 1.01f) Color.White else Color.White.copy(alpha = 0.35f)
                                    )
                                }
                                IconButton(
                                    onClick = { updateZoom(scale + 0.75f) },
                                    enabled = scale < 4.95f,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("fullscreen_zoom_in_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ZoomIn,
                                        contentDescription = "Perbesar foto",
                                        tint = if (scale < 4.95f) Color.White else Color.White.copy(alpha = 0.35f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        activeRotation = MediaHelper.normalizeRotationDegrees(activeRotation + 90)
                                        scale = 1f
                                        offset = Offset.Zero
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("fullscreen_rotate_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                        contentDescription = "Putar foto 90 derajat",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Prominent AI Extract Text button
                        Button(
                            onClick = { onExtractTextWithAi(activeRotation) },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("fullscreen_extract_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Baca Teks",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
