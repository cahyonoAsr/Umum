package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class UploadedFileResult(
    val mediaUrl: String,
    val fileName: String,
    val mimeType: String,
    val byteSize: Long
)

/**
 * Stores and retrieves 100% ORIGINAL, UNCOMPRESSED photos and security documents across all devices
 * via Firestore binary Blob chunks (/media_assets/{assetId} + /media_assets/{assetId}/chunks/chunk_{i})
 * backed by an atomic local disk cache for instant offline reuse.
 *
 * Photos are NEVER downscaled and NEVER re-compressed as JPEG, preserving full native
 * sharpness for 5x zoom inspection and Offline AI OCR text recognition.
 */
object OriginalPhotoStore {

    const val RSMPP_MEDIA_PREFIX = "rsmpp-media://"
    private const val COL_MEDIA_ASSETS = "media_assets"
    private const val SUBCOL_CHUNKS = "chunks"
    private const val CHUNK_SIZE_BYTES = 680_000
    private const val MAX_ORIGINAL_PHOTO_BYTES = 25_000_000
    private const val MAX_CHUNK_COUNT = 40

    private val inFlightDownloads = ConcurrentHashMap<String, CompletableDeferred<Result<ByteArray>>>()

    fun isCloudOriginalMediaUrl(url: String): Boolean =
        url.trim().startsWith(RSMPP_MEDIA_PREFIX)

    fun extractAssetId(url: String): String =
        url.trim().removePrefix(RSMPP_MEDIA_PREFIX).trim()

    fun getLocalCachedFile(context: Context, assetId: String): File {
        val safeId = assetId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val dir = File(context.applicationContext.cacheDir, "rsmpp_media").apply { mkdirs() }
        return File(dir, "$safeId.bin")
    }

    private fun getDatabase(context: Context): FirebaseFirestore {
        return com.example.data.local.SevenLayerEngine.getConfiguredFirestore(context)
    }

    private fun resolveDisplayName(context: Context, uri: Uri, fallbackExt: String = "bin"): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()?.trim()
        if (!queried.isNullOrBlank()) return queried.take(180)
        val lastSeg = uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty()
        if (lastSeg.isNotBlank() && lastSeg.contains('.')) return lastSeg.take(180)
        return "lampiran_${System.currentTimeMillis()}.$fallbackExt"
    }

    private fun resolveMimeType(context: Context, uri: Uri, fileName: String): String {
        val fromResolver = context.contentResolver.getType(uri)?.trim().orEmpty()
        if (fromResolver.isNotBlank() && fromResolver != "*/*") {
            return fromResolver.take(128)
        }
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val fromExt = if (ext.isNotBlank()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        } else null
        return (fromExt ?: "application/octet-stream").take(128)
    }

    /**
     * Reads exact raw bytes from the Android Photo Picker Uri (zero compression, zero resize),
     * saves them to local disk cache immediately, and uploads them as binary Firestore Blob chunks
     * tagged with the target unitId for strict per-unit access isolation.
     */
    suspend fun uploadOriginalPhotoFromUri(
        context: Context,
        uri: Uri,
        unitId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val originalBytes = try {
            appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            return@withContext Result.failure(
                IllegalStateException("Gagal membaca file foto asli: ${e.localizedMessage ?: "izin berkas ditolak"}")
            )
        } ?: return@withContext Result.failure(IllegalStateException("File foto asli tidak dapat dibaca."))

        val rawMime = appContext.contentResolver.getType(uri).orEmpty()
        uploadOriginalPhotoBytes(
            context = appContext,
            originalBytes = originalBytes,
            preferredMimeType = rawMime,
            unitId = unitId,
            requireImageValidation = true,
            assetPrefix = "img"
        )
    }

    /**
     * Reads exact raw bytes from any selected file (PDF, Word DOCX, Excel XLSX, TXT, Image, etc.)
     * via Storage Access Framework (`OpenDocument`), caches locally, and uploads as Firestore Blob chunks.
     */
    suspend fun uploadOriginalDocumentFromUri(
        context: Context,
        uri: Uri,
        unitId: String
    ): Result<UploadedFileResult> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val rawBytes = try {
            appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            return@withContext Result.failure(
                IllegalStateException("Gagal membaca file dokumen: ${e.localizedMessage ?: "izin berkas ditolak"}")
            )
        } ?: return@withContext Result.failure(IllegalStateException("File dokumen tidak dapat dibaca."))

        val fileName = resolveDisplayName(appContext, uri, "pdf")
        val mimeType = resolveMimeType(appContext, uri, fileName)
        val isImage = mimeType.startsWith("image/", ignoreCase = true)

        val uploadResult = uploadOriginalPhotoBytes(
            context = appContext,
            originalBytes = rawBytes,
            preferredMimeType = mimeType,
            unitId = unitId,
            requireImageValidation = isImage,
            assetPrefix = if (isImage) "img" else "doc"
        )
        uploadResult.map { mediaUrl ->
            UploadedFileResult(
                mediaUrl = mediaUrl,
                fileName = fileName,
                mimeType = mimeType,
                byteSize = rawBytes.size.toLong()
            )
        }
    }

    /**
     * Uploads raw uncompressed photo or document bytes directly to Firestore binary
     * Blob chunks with local disk caching and strict per-unit isolation.
     */
    suspend fun uploadOriginalPhotoBytes(
        context: Context,
        originalBytes: ByteArray,
        preferredMimeType: String = "image/jpeg",
        unitId: String,
        requireImageValidation: Boolean = true,
        assetPrefix: String = "img"
    ): Result<String> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val uid = Firebase.auth.currentUser?.uid
            ?: return@withContext Result.failure(
                IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu sebelum mengunggah file.")
            )

        if (originalBytes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("File kosong."))
        }
        if (originalBytes.size > MAX_ORIGINAL_PHOTO_BYTES) {
            val sizeMb = String.format(Locale.US, "%.1f", originalBytes.size / (1024f * 1024f))
            return@withContext Result.failure(
                IllegalStateException("Ukuran file ($sizeMb MB) melebihi batas maksimal 25 MB.")
            )
        }

        var detectedImageMime: String? = null
        if (requireImageValidation) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext Result.failure(IllegalStateException("Format file gambar tidak didukung."))
            }
            detectedImageMime = bounds.outMimeType
        }

        val defaultMime = if (requireImageValidation) "image/jpeg" else "application/octet-stream"
        val mimeType = preferredMimeType
            .ifBlank { detectedImageMime ?: defaultMime }
            .trim()
            .ifBlank { defaultMime }
            .take(128)

        val cleanUnitId = unitId.trim().ifBlank { DefaultOperationalUnits.UNIT_SATPAM }.take(64)
        val chunkCount = (originalBytes.size + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES
        if (chunkCount !in 1..MAX_CHUNK_COUNT) {
            return@withContext Result.failure(
                IllegalStateException("Ukuran file melebihi batas penyimpanan cloud (${MAX_CHUNK_COUNT} bagian).")
            )
        }

        val cleanPrefix = assetPrefix.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "doc" }.take(6)
        val assetId = "${cleanPrefix}_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val assetPath = "$COL_MEDIA_ASSETS/$assetId"

        // Save exact bytes to local disk cache immediately for instant offline viewing/OCR/download
        writeCacheAtomically(appContext, assetId, originalBytes)

        try {
            val db = getDatabase(appContext)
            val assetDocRef = db.collection(COL_MEDIA_ASSETS).document(assetId)

            val metadata = hashMapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "unitId" to cleanUnitId,
                "mimeType" to mimeType,
                "byteSize" to originalBytes.size,
                "chunkCount" to chunkCount,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            assetDocRef.set(metadata).await()

            // Upload binary Blob chunks in parallel windows of 4 (fast & safe against bandwidth spikes)
            val chunkIndices = (0 until chunkCount).toList()
            for (window in chunkIndices.chunked(4)) {
                coroutineScope {
                    window.map { idx ->
                        async {
                            val start = idx * CHUNK_SIZE_BYTES
                            val end = minOf(start + CHUNK_SIZE_BYTES, originalBytes.size)
                            val slice = originalBytes.copyOfRange(start, end)
                            val chunkPayload = hashMapOf(
                                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                                "unitId" to cleanUnitId,
                                "index" to idx,
                                "data" to Blob.fromBytes(slice),
                                "createdBy" to uid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                            assetDocRef.collection(SUBCOL_CHUNKS)
                                .document("chunk_$idx")
                                .set(chunkPayload)
                                .await()
                        }
                    }.awaitAll()
                }
            }

            Result.success("$RSMPP_MEDIA_PREFIX$assetId")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, assetPath)
            Result.failure(
                IllegalStateException(
                    "Gagal mengunggah file ke cloud. Pastikan koneksi internet aktif dan akun memiliki izin edit."
                )
            )
        }
    }

    /**
     * Best-effort cleanup of cloud Blob chunks + metadata doc + local cache when an archive item
     * or attachment is deleted or replaced. Never throws.
     */
    suspend fun deleteOriginalAssetBestEffort(
        context: Context,
        mediaUrl: String
    ) = withContext(Dispatchers.IO) {
        if (!isCloudOriginalMediaUrl(mediaUrl)) return@withContext
        val assetId = extractAssetId(mediaUrl)
        if (assetId.isBlank()) return@withContext
        val appContext = context.applicationContext
        runCatching { getLocalCachedFile(appContext, assetId).delete() }
        runCatching {
            val db = getDatabase(appContext)
            val docRef = db.collection(COL_MEDIA_ASSETS).document(assetId)
            val metaSnap = docRef.get().await()
            if (metaSnap.exists()) {
                val chunkCount = metaSnap.getLong("chunkCount")?.toInt()?.coerceIn(0, MAX_CHUNK_COUNT) ?: 0
                for (i in 0 until chunkCount) {
                    runCatching {
                        docRef.collection(SUBCOL_CHUNKS).document("chunk_$i").delete().await()
                    }
                }
                docRef.delete().await()
            }
        }
    }

    /**
     * Loads the exact original uncompressed photo bytes from local disk cache if present,
     * otherwise downloads all binary Blob chunks in parallel from Firestore and caches them locally.
     */
    suspend fun fetchOriginalPhotoBytes(
        context: Context,
        mediaUrl: String
    ): Result<ByteArray> {
        val assetId = extractAssetId(mediaUrl)
        if (assetId.isBlank()) {
            return Result.failure(IllegalStateException("ID foto cloud tidak valid."))
        }
        val appContext = context.applicationContext

        // 1. Instant local disk cache hit (works 100% offline)
        val cachedFile = getLocalCachedFile(appContext, assetId)
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            val cachedBytes = withContext(Dispatchers.IO) {
                runCatching { cachedFile.readBytes() }.getOrNull()
            }
            if (cachedBytes != null && cachedBytes.isNotEmpty()) {
                return Result.success(cachedBytes)
            }
        }

        // 2. Coalesce concurrent downloads for the same assetId
        val newDeferred = CompletableDeferred<Result<ByteArray>>()
        val existingDeferred = inFlightDownloads.putIfAbsent(assetId, newDeferred)
        if (existingDeferred != null) {
            return existingDeferred.await()
        }

        return try {
            val downloadResult = downloadFromFirestore(appContext, assetId)
            newDeferred.complete(downloadResult)
            downloadResult
        } catch (e: CancellationException) {
            newDeferred.cancel(e)
            throw e
        } catch (e: Exception) {
            val failure = Result.failure<ByteArray>(e)
            newDeferred.complete(failure)
            failure
        } finally {
            inFlightDownloads.remove(assetId, newDeferred)
        }
    }

    private suspend fun downloadFromFirestore(
        appContext: Context,
        assetId: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val assetPath = "$COL_MEDIA_ASSETS/$assetId"
        try {
            val db = getDatabase(appContext)
            val assetDocRef = db.collection(COL_MEDIA_ASSETS).document(assetId)
            val metaSnap = assetDocRef.get().await()
            if (!metaSnap.exists()) {
                return@withContext Result.failure(IllegalStateException("Foto kualitas asli tidak ditemukan di server."))
            }

            val chunkCount = metaSnap.getLong("chunkCount")?.toInt() ?: 0
            val expectedByteSize = metaSnap.getLong("byteSize")?.toInt()?.coerceAtLeast(1) ?: 65_536
            if (chunkCount !in 1..MAX_CHUNK_COUNT) {
                return@withContext Result.failure(IllegalStateException("Metadata foto tidak valid."))
            }

            val assembledChunks = arrayOfNulls<ByteArray>(chunkCount)
            val indices = (0 until chunkCount).toList()
            for (window in indices.chunked(6)) {
                coroutineScope {
                    window.map { idx ->
                        async {
                            val chunkSnap = assetDocRef.collection(SUBCOL_CHUNKS)
                                .document("chunk_$idx")
                                .get()
                                .await()
                            val bytes = chunkSnap.getBlob("data")?.toBytes()
                                ?: throw IllegalStateException("Bagian foto #$idx tidak lengkap.")
                            idx to bytes
                        }
                    }.awaitAll().forEach { (idx, bytes) ->
                        assembledChunks[idx] = bytes
                    }
                }
            }

            val output = ByteArrayOutputStream(expectedByteSize)
            for (i in 0 until chunkCount) {
                val part = assembledChunks[i]
                    ?: return@withContext Result.failure(IllegalStateException("Data foto tidak lengkap pada bagian #$i."))
                output.write(part)
            }
            val fullBytes = output.toByteArray()
            if (fullBytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Data foto kosong."))
            }

            writeCacheAtomically(appContext, assetId, fullBytes)
            Result.success(fullBytes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, assetPath)
            Result.failure(
                IllegalStateException("Gagal mengunduh foto kualitas asli: ${e.localizedMessage ?: "periksa koneksi internet"}")
            )
        }
    }

    private fun writeCacheAtomically(appContext: Context, assetId: String, bytes: ByteArray) {
        runCatching {
            val target = getLocalCachedFile(appContext, assetId)
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeBytes(bytes)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                target.writeBytes(bytes)
                temp.delete()
            }
        }
    }
}
