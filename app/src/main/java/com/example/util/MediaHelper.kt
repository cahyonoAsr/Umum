package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object MediaHelper {

    /**
     * Compresses an image selected via Android Photo Picker into a crisp Base64 JPEG data URL
     * so it syncs instantaneously across all devices via Firestore without requiring external Storage.
     */
    suspend fun compressUriToDataUrl(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val originalBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Gagal membaca file gambar."))

                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size, boundsOptions)

                val initialMaxDim = 1080
                var sampleSize = 1
                while (boundsOptions.outWidth / sampleSize > initialMaxDim * 2 ||
                    boundsOptions.outHeight / sampleSize > initialMaxDim * 2
                ) {
                    sampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size, decodeOptions)
                    ?: return@withContext Result.failure(IllegalStateException("Format gambar tidak didukung."))

                val uprightBitmap = applyExifRotationIfNeeded(rawBitmap, originalBytes)
                if (uprightBitmap !== rawBitmap) rawBitmap.recycle()

                var workingBitmap = scaleBitmapDown(uprightBitmap, initialMaxDim)
                if (workingBitmap !== uprightBitmap) uprightBitmap.recycle()

                var encoded = compressBitmapWithinBudget(workingBitmap, maxEncodedChars = 185_000, minQuality = 44)
                if (encoded.length > 198_000) {
                    val smaller = scaleBitmapDown(workingBitmap, 820)
                    if (smaller !== workingBitmap) {
                        workingBitmap.recycle()
                        workingBitmap = smaller
                    }
                    encoded = compressBitmapWithinBudget(workingBitmap, maxEncodedChars = 185_000, minQuality = 30)
                }

                workingBitmap.recycle()

                if (encoded.length > 205_000) {
                    return@withContext Result.failure(
                        IllegalStateException("Ukuran gambar terlalu besar. Pilih gambar lebih kecil atau gunakan tautan URL.")
                    )
                }
                Result.success(encoded)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun compressBitmapWithinBudget(
        bitmap: Bitmap,
        maxEncodedChars: Int,
        minQuality: Int
    ): String {
        var quality = 80
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val bytes = out.toByteArray()
            encoded = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            quality -= 8
        } while (encoded.length > maxEncodedChars && quality >= minQuality)
        return encoded
    }

    fun normalizeRotationDegrees(degrees: Int): Int {
        val snapped = ((((degrees % 360) + 360) % 360) / 90) * 90
        return when (snapped) {
            90, 180, 270 -> snapped
            else -> 0
        }
    }

    /**
     * Loads the ORIGINAL uncompressed photo (up to 4096px on the longest edge — zero downscaling
     * for standard smartphone document photos) from a gallery Uri for maximum AI OCR accuracy.
     */
    suspend fun loadBitmapForAiFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 4096,
        rotationDegrees: Int = 0
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Gagal membaca foto dari galeri."))
            decodeScaledBitmapFromBytes(bytes, maxDimension, rotationDegrees)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Loads a full-resolution Bitmap from an uncompressed cloud photo (rsmpp-media://),
     * legacy data URL, local content/file URI, or HTTPS URL for AI OCR text extraction.
     */
    suspend fun loadBitmapForAiFromMediaUrl(
        context: Context,
        mediaUrl: String,
        maxDimension: Int = 4096,
        rotationDegrees: Int = 0
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val trimmed = mediaUrl.trim()
            if (trimmed.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Sumber foto kosong."))
            }
            when {
                com.example.data.OriginalPhotoStore.isCloudOriginalMediaUrl(trimmed) -> {
                    val bytes = com.example.data.OriginalPhotoStore.fetchOriginalPhotoBytes(context, trimmed)
                        .getOrElse { return@withContext Result.failure(it) }
                    decodeScaledBitmapFromBytes(bytes, maxDimension, rotationDegrees)
                }

                trimmed.startsWith("data:image") -> {
                    val commaIndex = trimmed.indexOf(',')
                    if (commaIndex < 0) {
                        return@withContext Result.failure(IllegalStateException("Format data foto tidak valid."))
                    }
                    val base64Part = trimmed.substring(commaIndex + 1)
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    decodeScaledBitmapFromBytes(bytes, maxDimension, rotationDegrees)
                }

                trimmed.startsWith("content://") || trimmed.startsWith("file://") -> {
                    loadBitmapForAiFromUri(context, trimmed.toUri(), maxDimension, rotationDegrees)
                }

                trimmed.startsWith("https://", ignoreCase = true) -> {
                    val bytes = SafeUrlValidator.downloadSafeHttpsBytes(
                        rawUrl = trimmed,
                        maxBytes = 25_000_000,
                        connectTimeoutMs = 12_000,
                        readTimeoutMs = 15_000
                    ).getOrElse { return@withContext Result.failure(it) }
                    decodeScaledBitmapFromBytes(bytes, maxDimension, rotationDegrees)
                }

                trimmed.startsWith("http://", ignoreCase = true) -> {
                    Result.failure(IllegalStateException("Tautan HTTP tidak aman ditolak. Gunakan tautan HTTPS."))
                }

                else -> Result.failure(IllegalStateException("Tautan foto tidak didukung untuk ekstraksi AI."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeScaledBitmapFromBytes(
        bytes: ByteArray,
        maxDimension: Int,
        extraRotationDegrees: Int = 0
    ): Result<Bitmap> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return Result.failure(IllegalStateException("File gambar tidak dapat dibaca."))
        }
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimension * 2 ||
            bounds.outHeight / sampleSize > maxDimension * 2
        ) {
            sampleSize *= 2
        }
        val raw = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return Result.failure(IllegalStateException("Gagal membuka gambar."))

        val oriented = applyExifRotationIfNeeded(raw, bytes, extraRotationDegrees)
        if (oriented !== raw) raw.recycle()

        val scaled = scaleBitmapDown(oriented, maxDimension)
        if (scaled !== oriented) oriented.recycle()
        return Result.success(scaled)
    }

    private fun applyExifRotationIfNeeded(
        bitmap: Bitmap,
        imageBytes: ByteArray,
        extraRotationDegrees: Int = 0
    ): Bitmap {
        val exifDegrees = runCatching {
            val exif = android.media.ExifInterface(java.io.ByteArrayInputStream(imageBytes))
            when (exif.getAttributeInt(
                android.media.ExifInterface.TAG_ORIENTATION,
                android.media.ExifInterface.ORIENTATION_NORMAL
            )) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)

        val totalDegrees = normalizeRotationDegrees(exifDegrees + extraRotationDegrees)
        if (totalDegrees == 0) return bitmap
        val matrix = android.graphics.Matrix().apply { postRotate(totalDegrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val targetW: Int
        val targetH: Int
        if (width > height) {
            targetW = maxDimension
            targetH = (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDimension
            targetW = (maxDimension * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private val decodedPhotoCache = android.util.LruCache<String, ImageBitmap>(32)

    fun trimMemoryCache() {
        decodedPhotoCache.evictAll()
    }

    private fun photoCacheKey(mediaUrl: String, highResolution: Boolean, rotationDegrees: Int): String {
        val suffix = if (highResolution) "full" else "card"
        val normRot = normalizeRotationDegrees(rotationDegrees)
        val trimmed = mediaUrl.trim()
        if (com.example.data.OriginalPhotoStore.isCloudOriginalMediaUrl(trimmed)) {
            return "${trimmed}_${suffix}_r$normRot"
        }
        val tail = if (trimmed.length > 24) trimmed.substring(trimmed.length - 24) else trimmed
        return "${trimmed.length}_${trimmed.hashCode()}_${tail}_${suffix}_r$normRot"
    }

    fun getCachedPhotoBitmap(
        mediaUrl: String,
        highResolution: Boolean = false,
        rotationDegrees: Int = 0
    ): ImageBitmap? {
        val trimmed = mediaUrl.trim()
        if (!trimmed.startsWith("data:image") &&
            !com.example.data.OriginalPhotoStore.isCloudOriginalMediaUrl(trimmed)
        ) {
            return null
        }
        // If full-resolution at the same rotation is already cached, serve card preview immediately
        if (!highResolution) {
            decodedPhotoCache.get(photoCacheKey(trimmed, true, rotationDegrees))?.let { return it }
        }
        return decodedPhotoCache.get(photoCacheKey(trimmed, highResolution, rotationDegrees))
    }

    /**
     * Decodes either an uncompressed cloud photo (rsmpp-media://) or legacy data URL off the main thread
     * with exact pixel-level rotation (swapping width/height cleanly for 90° and 270°).
     * - highResolution = false (card preview): crisp 1800px max dimension for smooth 60fps list scrolling
     * - highResolution = true (full-screen viewer): full native resolution up to 4096px GPU texture ceiling
     */
    suspend fun loadDisplayImageBitmapAsync(
        context: Context,
        mediaUrl: String,
        highResolution: Boolean = false,
        rotationDegrees: Int = 0
    ): ImageBitmap? {
        val trimmed = mediaUrl.trim()
        val normRot = normalizeRotationDegrees(rotationDegrees)
        getCachedPhotoBitmap(trimmed, highResolution, normRot)?.let { return it }

        val maxDim = if (highResolution) 4096 else 1800
        val rawBytes: ByteArray = when {
            com.example.data.OriginalPhotoStore.isCloudOriginalMediaUrl(trimmed) -> {
                com.example.data.OriginalPhotoStore.fetchOriginalPhotoBytes(context, trimmed)
                    .getOrNull() ?: return null
            }

            trimmed.startsWith("data:image") -> {
                val commaIndex = trimmed.indexOf(',')
                if (commaIndex < 0) return null
                withContext(Dispatchers.Default) {
                    runCatching { Base64.decode(trimmed.substring(commaIndex + 1), Base64.DEFAULT) }.getOrNull()
                } ?: return null
            }

            else -> return null
        }

        return withContext(Dispatchers.Default) {
            try {
                val bitmap = decodeScaledBitmapFromBytes(rawBytes, maxDim, normRot).getOrNull()
                    ?: return@withContext null
                val imageBitmap = bitmap.asImageBitmap()
                decodedPhotoCache.put(photoCacheKey(trimmed, highResolution, normRot), imageBitmap)
                imageBitmap
            } catch (_: OutOfMemoryError) {
                val fallback = decodeScaledBitmapFromBytes(rawBytes, 2048, normRot).getOrNull()?.asImageBitmap()
                if (fallback != null) {
                    decodedPhotoCache.put(photoCacheKey(trimmed, highResolution, normRot), fallback)
                }
                fallback
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Normalized crop rectangle in 0f..1f image coordinates (relative to the rotated upright image).
     */
    data class NormalizedCropRect(
        val left: Float = 0f,
        val top: Float = 0f,
        val right: Float = 1f,
        val bottom: Float = 1f
    ) {
        val width: Float get() = (right - left).coerceAtLeast(0f)
        val height: Float get() = (bottom - top).coerceAtLeast(0f)
        val isFullImage: Boolean
            get() = left <= 0.005f && top <= 0.005f && right >= 0.995f && bottom >= 0.995f
    }

    /**
     * Loads a local gallery Uri (content:// or file://) for instant rotated preview inside the photo editor.
     */
    suspend fun loadDisplayImageBitmapFromUriAsync(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1800,
        rotationDegrees: Int = 0
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val normRot = normalizeRotationDegrees(rotationDegrees)
        val cacheKey = "uri_${uri}_${maxDimension}_r$normRot"
        decodedPhotoCache.get(cacheKey)?.let { return@withContext it }
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            withContext(Dispatchers.Default) {
                val bitmap = decodeScaledBitmapFromBytes(bytes, maxDimension, normRot).getOrNull()
                    ?: return@withContext null
                val imageBitmap = bitmap.asImageBitmap()
                decodedPhotoCache.put(cacheKey, imageBitmap)
                imageBitmap
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Applies rotation (0/90/180/270) and optional pixel-exact crop on the FULL-RESOLUTION original
     * image (up to 4096px, zero downscaling for normal photos) and encodes with maximum clarity
     * (PNG lossless for PNG inputs, JPEG quality 98 for JPEG/other photos) so text stays razor-sharp.
     */
    suspend fun cropAndRotateToHighQualityBytes(
        context: Context,
        sourceUri: Uri? = null,
        sourceMediaUrl: String? = null,
        rotationDegrees: Int = 0,
        cropRect: NormalizedCropRect = NormalizedCropRect()
    ): Result<Pair<ByteArray, String>> = withContext(Dispatchers.IO) {
        try {
            val normRot = normalizeRotationDegrees(rotationDegrees)
            val fullBitmapResult = when {
                sourceUri != null -> loadBitmapForAiFromUri(context, sourceUri, maxDimension = 4096, rotationDegrees = normRot)
                !sourceMediaUrl.isNullOrBlank() -> loadBitmapForAiFromMediaUrl(
                    context,
                    sourceMediaUrl,
                    maxDimension = 4096,
                    rotationDegrees = normRot
                )
                else -> Result.failure(IllegalStateException("Sumber foto tidak ditemukan."))
            }
            val rotatedBitmap = fullBitmapResult.getOrElse { return@withContext Result.failure(it) }

            val finalBitmap = try {
                if (cropRect.isFullImage) {
                    rotatedBitmap
                } else {
                    val imgW = rotatedBitmap.width
                    val imgH = rotatedBitmap.height
                    val leftPx = (cropRect.left.coerceIn(0f, 0.95f) * imgW).toInt().coerceIn(0, imgW - 1)
                    val topPx = (cropRect.top.coerceIn(0f, 0.95f) * imgH).toInt().coerceIn(0, imgH - 1)
                    val rightPx = (cropRect.right.coerceIn(0.05f, 1f) * imgW).toInt().coerceIn(leftPx + 1, imgW)
                    val bottomPx = (cropRect.bottom.coerceIn(0.05f, 1f) * imgH).toInt().coerceIn(topPx + 1, imgH)
                    val cropW = (rightPx - leftPx).coerceAtLeast(1)
                    val cropH = (bottomPx - topPx).coerceAtLeast(1)
                    Bitmap.createBitmap(rotatedBitmap, leftPx, topPx, cropW, cropH)
                }
            } finally {
                // Recycle rotatedBitmap only if a separate cropped copy was created (done below)
            }

            try {
                val isPngSource = sourceUri?.let { context.contentResolver.getType(it)?.contains("png", ignoreCase = true) == true } == true ||
                    sourceMediaUrl?.startsWith("data:image/png", ignoreCase = true) == true
                val out = ByteArrayOutputStream()
                val mimeType = if (isPngSource && finalBitmap.width * finalBitmap.height <= 4_500_000) {
                    finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    "image/png"
                } else {
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 98, out)
                    "image/jpeg"
                }
                val encodedBytes = out.toByteArray()
                if (encodedBytes.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("Gagal menyimpan hasil potong foto."))
                }
                Result.success(encodedBytes to mimeType)
            } finally {
                if (finalBitmap !== rotatedBitmap && !finalBitmap.isRecycled) {
                    finalBitmap.recycle()
                }
                if (!rotatedBitmap.isRecycled) {
                    rotatedBitmap.recycle()
                }
            }
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Memori perangkat tidak cukup untuk memotong foto beresolusi sangat besar."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Copies a locally picked video into app-private storage so playback stays available
     * without requiring broad storage permissions.
     */
    suspend fun copyVideoUriToPrivateStorage(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "satpam_videos").apply { mkdirs() }
                val outFile = File(dir, "vid_${UUID.randomUUID().toString().take(12)}.mp4")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Gagal membaca file video."))
                Result.success(Uri.fromFile(outFile).toString())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun isDirectPlayableVideo(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("file://") ||
            lower.startsWith("content://") ||
            lower.endsWith(".mp4") ||
            lower.endsWith(".m3u8") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".3gp") ||
            lower.contains(".mp4?")
    }

    fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color(android.graphics.Color.parseColor(hex.trim()))
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Renders freehand finger/stylus signature strokes onto a crisp 640x240 PNG Base64 data URL
     * so drawn signatures sync across all user devices via Firestore immediately.
     */
    fun renderSignatureToDataUrl(
        strokes: List<List<Pair<Float, Float>>>,
        canvasWidth: Float,
        canvasHeight: Float,
        inkColorArgb: Int = android.graphics.Color.parseColor("#0B2545")
    ): String {
        if (strokes.isEmpty() || canvasWidth <= 1f || canvasHeight <= 1f) return ""
        val outWidth = 640
        val outHeight = 240
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColorArgb
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 6.5f
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }

        val scaleX = outWidth / canvasWidth
        val scaleY = outHeight / canvasHeight

        strokes.forEach { points ->
            if (points.size == 1) {
                val (x, y) = points[0]
                canvas.drawCircle(x * scaleX, y * scaleY, 3.5f, paint.apply { style = android.graphics.Paint.Style.FILL })
                paint.style = android.graphics.Paint.Style.STROKE
            } else if (points.size > 1) {
                val path = android.graphics.Path()
                path.moveTo(points[0].first * scaleX, points[0].second * scaleY)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val midX = (prev.first + curr.first) / 2f * scaleX
                    val midY = (prev.second + curr.second) / 2f * scaleY
                    path.quadTo(prev.first * scaleX, prev.second * scaleY, midX, midY)
                }
                val last = points.last()
                path.lineTo(last.first * scaleX, last.second * scaleY)
                canvas.drawPath(path, paint)
            }
        }

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
        bitmap.recycle()
        return "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
