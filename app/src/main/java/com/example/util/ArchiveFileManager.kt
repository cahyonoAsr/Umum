package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.OriginalPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Play-Policy compliant file manager for Unit Keamanan Archives:
 * - Zero broad storage permissions (uses MediaStore.Downloads on API 29+, app-scoped Downloads on API 24-28).
 * - Opens PDF, Word, Excel, TXT, and photo attachments safely via FileProvider + ACTION_VIEW.
 */
object ArchiveFileManager {

    private val indonesianLocale = Locale.forLanguageTag("id-ID")

    fun todayIsoDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun currentTimeHHmm(): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        return sdf.format(Date())
    }

    fun currentMonthPrefix(): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date())
    }

    fun millisUtcToIsoDate(utcMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(utcMillis))
    }

    fun isoDateToUtcMillis(isoDate: String): Long? {
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            sdf.parse(isoDate.trim())?.time
        }.getOrNull()
    }

    fun formatIndonesianDate(isoDate: String): String {
        if (isoDate.length != 10) return isoDate.ifBlank { "-" }
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = parser.parse(isoDate) ?: return isoDate
            val formatter = SimpleDateFormat("EEE, dd MMM yyyy", indonesianLocale)
            formatter.format(date)
        }.getOrDefault(isoDate)
    }

    fun formatIndonesianLongDate(isoDate: String): String {
        if (isoDate.length != 10) return isoDate.ifBlank { "-" }
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = parser.parse(isoDate) ?: return isoDate
            val formatter = SimpleDateFormat("EEEE, dd MMMM yyyy", indonesianLocale)
            formatter.format(date)
        }.getOrDefault(isoDate)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024f * 1024f))
        }
    }

    fun sanitizeFileName(rawName: String, mimeType: String, fallbackBase: String = "arsip_keamanan"): String {
        val cleaned = rawName.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\u0000]"), "_")
            .replace(Regex("\\.{2,}"), "_")
            .replace(Regex("\\s+"), "_")
            .trimStart('.')
            .trimEnd('.')
            .take(120)
        if (cleaned.isNotBlank() && cleaned.contains('.')) return cleaned
        val base = cleaned.trim('_').ifBlank { fallbackBase }
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.lowercase(Locale.ROOT))
            ?: when {
                mimeType.contains("pdf", ignoreCase = true) -> "pdf"
                mimeType.contains("wordprocessingml", ignoreCase = true) -> "docx"
                mimeType.contains("spreadsheetml", ignoreCase = true) -> "xlsx"
                mimeType.contains("presentationml", ignoreCase = true) -> "pptx"
                mimeType.contains("png", ignoreCase = true) -> "png"
                mimeType.contains("jpeg", ignoreCase = true) || mimeType.contains("jpg", ignoreCase = true) -> "jpg"
                mimeType.contains("plain", ignoreCase = true) -> "txt"
                else -> "bin"
            }
        return "$base.$ext"
    }

    suspend fun resolveAttachmentBytes(context: Context, mediaUrl: String): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            val trimmed = mediaUrl.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Lampiran tidak tersedia."))
            }
            if (OriginalPhotoStore.isCloudOriginalMediaUrl(trimmed)) {
                return@withContext OriginalPhotoStore.fetchOriginalPhotoBytes(context, trimmed)
            }
            if (trimmed.startsWith("data:") && trimmed.contains(",")) {
                return@withContext runCatching {
                    val base64Part = trimmed.substringAfter(",")
                    Base64.decode(base64Part, Base64.DEFAULT)
                }
            }
            if (trimmed.startsWith("https://", ignoreCase = true)) {
                return@withContext SafeUrlValidator.downloadSafeHttpsBytes(
                    rawUrl = trimmed,
                    maxBytes = 25_000_000,
                    connectTimeoutMs = 15_000,
                    readTimeoutMs = 20_000
                )
            }
            if (trimmed.startsWith("http://", ignoreCase = true)) {
                return@withContext Result.failure(
                    IllegalStateException("Tautan HTTP tidak aman ditolak. Gunakan tautan HTTPS.")
                )
            }
            Result.failure(IllegalStateException("Format tautan lampiran tidak didukung."))
        }

    /**
     * Downloads any cloud/inline attachment directly into the device Downloads/UmumRsmpp folder
     * without requiring any dangerous storage permissions.
     */
    suspend fun downloadAttachmentToDevice(
        context: Context,
        mediaUrl: String,
        fileName: String,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val bytesResult = resolveAttachmentBytes(context, mediaUrl)
        val bytes = bytesResult.getOrElse { return@withContext Result.failure(it) }
        val resolvedMime = mimeType.ifBlank { "application/octet-stream" }
        val safeName = sanitizeFileName(fileName, resolvedMime)
        saveBytesToDownloads(context.applicationContext, safeName, resolvedMime, bytes)
    }

    /**
     * Saves a formatted plain-text incident/document report to Downloads/UmumRsmpp/ so users can
     * always download a record even when it has no binary file attachment.
     */
    suspend fun downloadTextReportToDevice(
        context: Context,
        fileName: String,
        content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName, "text/plain", "laporan_keamanan")
        saveBytesToDownloads(
            appContext = context.applicationContext,
            safeName = safeName,
            mimeType = "text/plain",
            bytes = content.toByteArray(Charsets.UTF_8)
        )
    }

    private fun saveBytesToDownloads(
        appContext: Context,
        safeName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/UmumRsmpp")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Gagal membuat file di folder Download."))

                resolver.openOutputStream(itemUri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: return Result.failure(IllegalStateException("Gagal menulis file ke folder Download."))

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                Result.success("Download/UmumRsmpp/$safeName")
            } else {
                val targetDir = File(
                    appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appContext.filesDir,
                    "UmumRsmpp"
                ).apply { mkdirs() }
                val outFile = uniqueFile(targetDir, safeName)
                outFile.writeBytes(bytes)
                Result.success(outFile.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Gagal mengunduh file: ${e.localizedMessage ?: "kesalahan penyimpanan"}")
            )
        }
    }

    /**
     * Writes attachment bytes to app-private FileProvider cache and launches an external viewer
     * (PDF reader, Office viewer, Gallery, etc.) with read-only URI grant.
     */
    suspend fun openAttachmentExternally(
        context: Context,
        mediaUrl: String,
        fileName: String,
        mimeType: String
    ): Result<Unit> {
        val bytesResult = resolveAttachmentBytes(context, mediaUrl)
        val bytes = bytesResult.getOrElse { return Result.failure(it) }
        val resolvedMime = mimeType.ifBlank { "application/octet-stream" }
        val safeName = sanitizeFileName(fileName, resolvedMime)

        val shareFile = withContext(Dispatchers.IO) {
            val dir = File(context.applicationContext.cacheDir, "rsmpp_share").apply { mkdirs() }
            // Keep cache tidy (delete stale files older than 24 hours)
            val cutoff = Calendar.getInstance().timeInMillis - 24L * 60L * 60L * 1000L
            dir.listFiles()?.forEach { old -> if (old.lastModified() < cutoff) old.delete() }
            SafeUrlValidator.resolveConfinedFile(dir, safeName).apply { writeBytes(bytes) }
        }

        return withContext(Dispatchers.Main) {
            runCatching {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    shareFile
                )
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, resolvedMime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(viewIntent, "Buka $safeName").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }.recoverCatching { err ->
                throw IllegalStateException(
                    "Tidak ada aplikasi pembuka untuk format ini. Gunakan tombol Download untuk menyimpannya. (${err.localizedMessage ?: ""})"
                )
            }
        }
    }

    /**
     * Shares formatted incident report text directly to WhatsApp (regular or WhatsApp Business),
     * falling back gracefully to the system share sheet if WhatsApp is not installed.
     */
    fun shareTextToWhatsApp(
        context: Context,
        text: String,
        chooserTitle: String = "Bagikan Laporan via WhatsApp"
    ): Result<Unit> {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi laporan kosong."))
        }
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val waIntent = Intent(baseIntent).apply { setPackage(pkg) }
            try {
                context.startActivity(waIntent)
                return Result.success(Unit)
            } catch (_: android.content.ActivityNotFoundException) {
                // Try next WhatsApp package or fallback to system chooser
            }
        }
        return runCatching {
            val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.recoverCatching { err ->
            throw IllegalStateException(
                "Tidak dapat membuka WhatsApp atau menu berbagi: ${err.localizedMessage ?: "aplikasi tidak ditemukan"}"
            )
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = SafeUrlValidator.resolveConfinedFile(dir, name)
        if (!candidate.exists()) return candidate
        val leafName = candidate.name
        val dot = leafName.lastIndexOf('.')
        val stem = if (dot > 0) leafName.substring(0, dot) else leafName
        val ext = if (dot > 0) leafName.substring(dot) else ""
        var counter = 1
        while (candidate.exists() && counter < 500) {
            candidate = SafeUrlValidator.resolveConfinedFile(dir, "${stem}_$counter$ext")
            counter++
        }
        return candidate
    }
}
