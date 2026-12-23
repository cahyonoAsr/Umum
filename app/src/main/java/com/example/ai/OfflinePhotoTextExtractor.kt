package com.example.ai

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max

/**
 * 100% Offline on-device AI text reader powered by bundled Google ML Kit Text Recognition
 * plus a spatial Indonesian SPO/SOP layout analyzer & text structurer.
 * Works with zero internet connection.
 */
class OfflinePhotoTextExtractor {

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractStructuredDocumentOffline(
        bitmap: Bitmap,
        sectionContextTitle: String = "",
        imageCaption: String = ""
    ): Result<ExtractedDocument> = withContext(Dispatchers.Default) {
        try {
            val primaryVisionText = recognizeTextOffline(bitmap)
            var ocrLines = extractPositionedLines(primaryVisionText)

            // Automatic high-contrast grayscale fallback for dim/faint/low-contrast paper documents
            if (ocrLines.size < 2) {
                val enhancedBitmap = createHighContrastGrayscaleBitmap(bitmap)
                if (enhancedBitmap != null) {
                    try {
                        val enhancedVisionText = recognizeTextOffline(enhancedBitmap)
                        val enhancedLines = extractPositionedLines(enhancedVisionText)
                        val primaryChars = ocrLines.sumOf { it.text.length }
                        val enhancedChars = enhancedLines.sumOf { it.text.length }
                        if (enhancedLines.size > ocrLines.size || enhancedChars > primaryChars) {
                            ocrLines = enhancedLines
                        }
                    } finally {
                        if (!enhancedBitmap.isRecycled) enhancedBitmap.recycle()
                    }
                }
            }

            if (ocrLines.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Tidak ditemukan teks yang terbaca pada foto ini. Pastikan foto cukup terang dan fokus.")
                )
            }

            val document = structureRecognizedLines(
                lines = ocrLines,
                imageWidth = bitmap.width.coerceAtLeast(1),
                sectionContextTitle = sectionContextTitle,
                imageCaption = imageCaption
            )
            Result.success(document)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Offline ML Kit OCR failed", e)
            Result.failure(
                IllegalStateException("Gagal membaca teks secara offline: ${e.localizedMessage ?: "kesalahan tidak diketahui"}")
            )
        }
    }

    private fun createHighContrastGrayscaleBitmap(source: Bitmap): Bitmap? {
        return try {
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            val saturationMatrix = android.graphics.ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.65f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val contrastMatrix = android.graphics.ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            saturationMatrix.postConcat(contrastMatrix)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(saturationMatrix)
            }
            canvas.drawBitmap(source, 0f, 0f, paint)
            out
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun recognizeTextOffline(bitmap: Bitmap): Text =
        suspendCancellableCoroutine { continuation ->
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
        }

    private data class OcrLine(
        val text: String,
        val box: Rect
    ) {
        val centerY: Int get() = (box.top + box.bottom) / 2
        val height: Int get() = (box.bottom - box.top).coerceAtLeast(1)
    }

    private data class SpoHeadingMatch(
        val canonicalTitle: String,
        val line: OcrLine
    )

    private fun extractPositionedLines(visionText: Text): List<OcrLine> {
        val result = mutableListOf<OcrLine>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val cleaned = cleanSingleOcrLine(line.text)
                val box = line.boundingBox ?: block.boundingBox ?: Rect(0, 0, 1, 1)
                if (cleaned.isNotEmpty() && !isNoiseWatermark(cleaned)) {
                    result.add(OcrLine(text = cleaned, box = box))
                }
            }
        }
        return result
    }

    private fun structureRecognizedLines(
        lines: List<OcrLine>,
        imageWidth: Int,
        sectionContextTitle: String,
        imageCaption: String
    ): ExtractedDocument {
        val avgLineHeight = lines.map { it.height }.average().toInt().coerceAtLeast(14)

        // Check if this photo follows a standard 2-column hospital SPO table layout:
        // Left column has section headings (Pengertian, Tujuan, Kebijakan, Prosedur, Unit Terkait)
        // Right column holds the corresponding body text.
        val leftColumnMaxX = (imageWidth * 0.40f).toInt()
        val leftHeadings = lines
            .filter { it.box.left <= leftColumnMaxX }
            .mapNotNull { line ->
                val canonical = matchCanonicalSpoHeading(line.text)
                if (canonical != null) SpoHeadingMatch(canonical, line) else null
            }
            .sortedBy { it.line.box.top }
            .distinctBy { it.canonicalTitle }

        val rightColumnBoundary = if (leftHeadings.isNotEmpty()) {
            val maxHeadingRight = leftHeadings.maxOf { it.line.box.right }
            (maxHeadingRight - avgLineHeight / 2).coerceAtMost((imageWidth * 0.44f).toInt())
        } else {
            0
        }

        val hasRightColumnContent = leftHeadings.isNotEmpty() && lines.any { line ->
            line.box.top >= leftHeadings.first().line.box.top - avgLineHeight &&
                line.box.left >= rightColumnBoundary &&
                leftHeadings.none { it.line === line }
        }

        return if (leftHeadings.isNotEmpty() && hasRightColumnContent) {
            parseTwoColumnSpoDocument(
                lines = lines,
                headings = leftHeadings,
                rightColumnMinX = rightColumnBoundary,
                avgLineHeight = avgLineHeight,
                sectionContextTitle = sectionContextTitle,
                imageCaption = imageCaption
            )
        } else {
            parseGeneralDocument(
                lines = lines,
                avgLineHeight = avgLineHeight,
                sectionContextTitle = sectionContextTitle,
                imageCaption = imageCaption
            )
        }
    }

    private fun parseTwoColumnSpoDocument(
        lines: List<OcrLine>,
        headings: List<SpoHeadingMatch>,
        rightColumnMinX: Int,
        avgLineHeight: Int,
        sectionContextTitle: String,
        imageCaption: String
    ): ExtractedDocument {
        val firstHeadingTop = headings.first().line.box.top - avgLineHeight
        val headingLineSet = headings.map { it.line }.toSet()

        // 1. Header lines (above the SPO table body)
        val headerLines = lines
            .filter { it.box.bottom <= firstHeadingTop + avgLineHeight / 2 && it !in headingLineSet }
            .sortedWith(compareBy<OcrLine> { it.box.top }.thenBy { it.box.left })

        val (detectedTitle, detectedMeta) = extractHeaderTitleAndMeta(
            headerLines = headerLines,
            fallbackTitle = sectionContextTitle.ifBlank { imageCaption }.ifBlank { "Dokumen SPO" }
        )

        // 2. Body lines in right column, assigned to vertical bands of each left heading
        val bodyLines = lines
            .filter { line ->
                line !in headingLineSet &&
                    line.box.top >= firstHeadingTop - avgLineHeight / 2 &&
                    line.box.left >= rightColumnMinX - avgLineHeight
            }
            .sortedWith(compareBy<OcrLine> { it.box.top }.thenBy { it.box.left })

        val sections = mutableListOf<ExtractedSection>()

        // Capture any stray continuation lines above the very first heading (e.g., Page 2 of an SPO)
        val preHeadingLines = bodyLines.filter { it.centerY < headings.first().line.box.top - avgLineHeight / 2 }
        if (preHeadingLines.isNotEmpty()) {
            val (style, items) = assembleStructuredItems(mergeVisualRows(preHeadingLines, avgLineHeight))
            if (items.isNotEmpty()) {
                sections.add(
                    ExtractedSection(
                        heading = "Lanjutan Prosedur / Ketentuan",
                        style = style,
                        items = items
                    )
                )
            }
        }

        headings.forEachIndexed { idx, headingMatch ->
            val bandStartY = if (idx == 0) {
                headingMatch.line.box.top - avgLineHeight / 2
            } else {
                headingMatch.line.box.top - (avgLineHeight * 0.7f).toInt()
            }
            val bandEndY = if (idx < headings.lastIndex) {
                headings[idx + 1].line.box.top - (avgLineHeight * 0.7f).toInt()
            } else {
                Int.MAX_VALUE
            }

            val bandLines = bodyLines.filter { it.centerY in bandStartY until bandEndY }
            val mergedRows = mergeVisualRows(bandLines, avgLineHeight)
            val (style, items) = assembleStructuredItems(
                rawLines = mergedRows,
                preferredHeading = headingMatch.canonicalTitle
            )
            if (items.isNotEmpty()) {
                sections.add(
                    ExtractedSection(
                        heading = headingMatch.canonicalTitle,
                        style = style,
                        items = items
                    )
                )
            }
        }

        val purposeSummary = buildOfflinePurposeSummary(
            title = detectedTitle,
            sections = sections
        )

        return ExtractedDocument(
            documentTitle = detectedTitle,
            documentMeta = detectedMeta,
            purposeSummary = purposeSummary,
            sections = sections.ifEmpty {
                listOf(
                    ExtractedSection(
                        heading = "Isi Dokumen",
                        style = ExtractedSectionStyle.PARAGRAPH,
                        items = mergeVisualRows(lines, avgLineHeight)
                    )
                )
            }
        )
    }

    private fun parseGeneralDocument(
        lines: List<OcrLine>,
        avgLineHeight: Int,
        sectionContextTitle: String,
        imageCaption: String
    ): ExtractedDocument {
        val mergedRows = mergeVisualRows(lines, avgLineHeight)
        val sections = mutableListOf<ExtractedSection>()
        val headerCandidates = mutableListOf<OcrLine>()
        var currentHeading = ""
        val currentBuffer = mutableListOf<String>()

        fun flushCurrentSection() {
            if (currentBuffer.isEmpty()) return
            val heading = currentHeading.ifBlank { "Isi Dokumen" }
            val (style, items) = assembleStructuredItems(currentBuffer, heading)
            if (items.isNotEmpty()) {
                sections.add(
                    ExtractedSection(
                        heading = heading,
                        style = style,
                        items = items
                    )
                )
            }
            currentBuffer.clear()
        }

        var detectedTitle = ""
        val metaParts = mutableListOf<String>()

        mergedRows.forEachIndexed { index, rowText ->
            val trimmed = rowText.trim()
            if (trimmed.isEmpty()) return@forEachIndexed

            // Check metadata lines early in the document
            if (index < 10 && isMetaLine(trimmed)) {
                metaParts.add(trimmed)
                return@forEachIndexed
            }

            // Check inline "Heading: body" or standalone heading
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx in 3..26) {
                val leftPart = trimmed.substring(0, colonIdx).trim()
                val rightPart = trimmed.substring(colonIdx + 1).trim()
                val canonical = matchCanonicalSpoHeading(leftPart)
                if (canonical != null) {
                    flushCurrentSection()
                    currentHeading = canonical
                    if (rightPart.isNotEmpty()) currentBuffer.add(rightPart)
                    return@forEachIndexed
                }
            }

            val standaloneHeading = matchCanonicalSpoHeading(trimmed)
            if (standaloneHeading != null) {
                flushCurrentSection()
                currentHeading = standaloneHeading
                return@forEachIndexed
            }

            // First prominent uppercase/short line at the top becomes document title
            if (detectedTitle.isEmpty() && index < 6 && isLikelyTitleLine(trimmed)) {
                detectedTitle = formatTitleCaseIfNeeded(trimmed)
                headerCandidates.add(OcrLine(trimmed, Rect()))
                return@forEachIndexed
            }

            currentBuffer.add(trimmed)
        }
        flushCurrentSection()

        val finalTitle = detectedTitle
            .ifBlank { sectionContextTitle }
            .ifBlank { imageCaption }
            .ifBlank { "Hasil Pembacaan Teks" }

        val finalMeta = metaParts.distinct().joinToString(" • ")
        val purposeSummary = buildOfflinePurposeSummary(finalTitle, sections)

        return ExtractedDocument(
            documentTitle = finalTitle,
            documentMeta = finalMeta,
            purposeSummary = purposeSummary,
            sections = sections.ifEmpty {
                listOf(
                    ExtractedSection(
                        heading = "Isi Teks",
                        style = ExtractedSectionStyle.PARAGRAPH,
                        items = mergedRows
                    )
                )
            }
        )
    }

    /**
     * Groups ML Kit lines that share the same horizontal visual row (y-coordinate within tolerance)
     * and joins them left-to-right so text on the same line isn't fragmented.
     */
    private fun mergeVisualRows(lines: List<OcrLine>, avgLineHeight: Int): List<String> {
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.sortedWith(compareBy<OcrLine> { it.centerY }.thenBy { it.box.left })
        val rows = mutableListOf<MutableList<OcrLine>>()
        val yTolerance = max(10, (avgLineHeight * 0.55f).toInt())

        for (line in sorted) {
            val matchingRow = rows.lastOrNull { row ->
                val rowY = row.map { it.centerY }.average()
                abs(line.centerY - rowY) <= yTolerance
            }
            if (matchingRow != null) {
                matchingRow.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }

        return rows.map { row ->
            row.sortedBy { it.box.left }
                .joinToString(" ") { it.text }
                .replace(Regex("\\s{2,}"), " ")
                .trim()
        }.filter { it.isNotEmpty() }
    }

    /**
     * Intelligently joins wrapped lines into clean paragraphs or numbered/bulleted steps,
     * preserving nested sub-points (a., b., 1), 2)) neatly under their parent step.
     */
    private fun assembleStructuredItems(
        rawLines: List<String>,
        preferredHeading: String = ""
    ): Pair<ExtractedSectionStyle, List<String>> {
        if (rawLines.isEmpty()) return ExtractedSectionStyle.PARAGRAPH to emptyList()

        val numberedTopRegex = Regex("^(\\d{1,2})[.)]\\s+(.+)$")
        val subLetterRegex = Regex("^([a-zA-Z])[.)]\\s+(.+)$")
        val subParenNumRegex = Regex("^(\\d{1,2})\\)\\s+(.+)$")
        val bulletRegex = Regex("^[•\\-*▸▪►]\\s+(.+)$")

        var topNumberCount = 0
        var bulletCount = 0

        val items = mutableListOf<String>()
        var currentItem = StringBuilder()

        fun flushItem() {
            val text = polishIndonesianSentence(currentItem.toString())
            if (text.isNotEmpty()) items.add(text)
            currentItem = StringBuilder()
        }

        for (rawLine in rawLines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val subParenMatch = subParenNumRegex.matchEntire(line)
            val subLetterMatch = subLetterRegex.matchEntire(line)
            val topNumMatch = numberedTopRegex.matchEntire(line)
            val bulletMatch = bulletRegex.matchEntire(line)

            when {
                // Sub-number like "1) Sapa pengunjung..." belongs indented under current parent step
                subParenMatch != null && items.isNotEmpty() || (subParenMatch != null && currentItem.isNotEmpty()) -> {
                    if (currentItem.isEmpty()) {
                        topNumberCount++
                        currentItem.append("${subParenMatch.groupValues[1]}) ${subParenMatch.groupValues[2]}")
                    } else {
                        currentItem.append("\n      ${subParenMatch.groupValues[1]}) ${subParenMatch.groupValues[2]}")
                    }
                }

                // Sub-letter like "a. Bila didapati..." belongs indented under current numbered step
                subLetterMatch != null && currentItem.isNotEmpty() -> {
                    currentItem.append("\n   ${subLetterMatch.groupValues[1].lowercase()}. ${subLetterMatch.groupValues[2]}")
                }

                // Top-level numbered step like "1. Petugas keamanan..."
                topNumMatch != null -> {
                    flushItem()
                    topNumberCount++
                    currentItem.append(topNumMatch.groupValues[2].trim())
                }

                // Bullet item
                bulletMatch != null -> {
                    flushItem()
                    bulletCount++
                    currentItem.append(bulletMatch.groupValues[1].trim())
                }

                // Continuation line: join smoothly with previous text
                else -> {
                    if (currentItem.isEmpty()) {
                        currentItem.append(line)
                    } else {
                        val existing = currentItem.toString()
                        if (existing.endsWith("-")) {
                            currentItem.setLength(currentItem.length - 1)
                            currentItem.append(line)
                        } else {
                            currentItem.append(" ").append(line)
                        }
                    }
                }
            }
        }
        flushItem()

        val style = when {
            topNumberCount >= 1 -> ExtractedSectionStyle.NUMBERED_LIST
            bulletCount >= 1 -> ExtractedSectionStyle.BULLET_LIST
            preferredHeading.equals("Kebijakan", ignoreCase = true) -> ExtractedSectionStyle.CALLOUT
            preferredHeading.equals("Catatan Penting", ignoreCase = true) -> ExtractedSectionStyle.CALLOUT
            else -> ExtractedSectionStyle.PARAGRAPH
        }
        return style to items
    }

    private fun extractHeaderTitleAndMeta(
        headerLines: List<OcrLine>,
        fallbackTitle: String
    ): Pair<String, String> {
        if (headerLines.isEmpty()) return fallbackTitle to ""

        val texts = headerLines.map { it.text.trim() }.filter { it.isNotEmpty() }
        val metaParts = mutableListOf<String>()
        var title = ""

        var i = 0
        while (i < texts.size) {
            val line = texts[i]
            val lower = line.lowercase()
            when {
                lower.contains("no. dokumen") || lower.contains("no dokumen") -> {
                    val value = extractFollowingValue(texts, i, line)
                    if (value.isNotBlank()) metaParts.add("No. Dokumen: $value")
                }
                lower.contains("no. revisi") || lower.contains("revisi") -> {
                    val value = extractFollowingValue(texts, i, line)
                    if (value.isNotBlank()) metaParts.add("Revisi: $value")
                }
                lower.contains("tanggal terbit") || lower.contains("tgl terbit") -> {
                    val value = extractFollowingValue(texts, i, line)
                    if (value.isNotBlank()) metaParts.add("Terbit: $value")
                }
                lower.contains("halaman") -> {
                    val value = extractFollowingValue(texts, i, line)
                    if (value.isNotBlank()) metaParts.add("Halaman: $value")
                }
                lower.contains("standar prosedur") ||
                    lower.contains("operasional") ||
                    lower.contains("mitra plumbon") ||
                    lower.contains("jl.") ||
                    lower.contains("blok ") ||
                    lower.contains("ditetapkan") ||
                    lower.contains("direktur") ||
                    lower.startsWith("dr.") -> Unit

                title.isEmpty() && isLikelyTitleLine(line) -> {
                    title = line
                }
            }
            i++
        }

        val finalTitle = title.ifBlank { fallbackTitle }
        val finalMeta = metaParts.distinct().joinToString(" • ")
        return finalTitle to finalMeta
    }

    private fun extractFollowingValue(lines: List<String>, index: Int, currentLine: String): String {
        val afterColon = currentLine.substringAfter(':', "").trim()
        if (afterColon.isNotEmpty() && afterColon != currentLine) return afterColon
        val next = lines.getOrNull(index + 1)?.trim().orEmpty()
        if (next.isEmpty()) return ""
        val nextLower = next.lowercase()
        val isAnotherLabel = nextLower.contains("no.") ||
            nextLower.contains("revisi") ||
            nextLower.contains("halaman") ||
            nextLower.contains("tanggal") ||
            nextLower.contains("ditetapkan") ||
            nextLower.contains("standar")
        return if (isAnotherLabel) "" else next
    }

    private fun buildOfflinePurposeSummary(
        title: String,
        sections: List<ExtractedSection>
    ): String {
        val pengertian = sections.firstOrNull {
            it.heading.equals("Pengertian", ignoreCase = true) ||
                it.heading.equals("Definisi", ignoreCase = true)
        }?.items?.firstOrNull().orEmpty()

        val tujuan = sections.firstOrNull {
            it.heading.equals("Tujuan", ignoreCase = true)
        }?.items?.joinToString(" ").orEmpty()

        return when {
            pengertian.isNotBlank() && tujuan.isNotBlank() -> {
                val cleanTujuan = tujuan.replace(Regex("\\s+"), " ").take(260)
                "$pengertian Tujuan utama: $cleanTujuan"
            }
            tujuan.isNotBlank() -> {
                "Dokumen \"$title\" bertujuan: ${tujuan.replace(Regex("\\s+"), " ").take(320)}"
            }
            pengertian.isNotBlank() -> {
                pengertian.take(320)
            }
            else -> {
                val firstSnippet = sections
                    .flatMap { it.items }
                    .firstOrNull { it.length > 15 }
                    ?.replace(Regex("\\s+"), " ")
                    ?.take(240)
                    .orEmpty()
                if (firstSnippet.isNotBlank()) {
                    "Ringkasan inti dokumen \"$title\": $firstSnippet"
                } else {
                    "Teks dokumen \"$title\" telah diekstrak dan dirapikan secara offline."
                }
            }
        }
    }

    private fun matchCanonicalSpoHeading(raw: String): String? {
        val normalized = raw
            .lowercase()
            .replace(Regex("[^a-z\\s-]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.length !in 4..28) return null

        return when {
            normalized == "pengertian" || normalized == "pengertan" -> "Pengertian"
            normalized == "definisi" -> "Definisi"
            normalized == "tujuan" || normalized == "tuuan" -> "Tujuan"
            normalized == "kebijakan" || normalized == "kebjakan" -> "Kebijakan"
            normalized == "prosedur" || normalized == "prosedure" || normalized == "prosedural" -> "Prosedur"
            normalized == "langkah" || normalized == "langkah-langkah" || normalized == "langkah kerja" -> "Langkah-Langkah"
            normalized == "unit terkait" || normalized == "unit terkat" || normalized == "bagian terkait" -> "Unit Terkait"
            normalized == "ruang lingkup" -> "Ruang Lingkup"
            normalized == "dasar hukum" -> "Dasar Hukum"
            normalized == "referensi" || normalized == "daftar pustaka" -> "Referensi"
            normalized == "ketentuan" || normalized == "ketentuan umum" -> "Ketentuan"
            normalized == "tata tertib" || normalized == "peraturan" -> "Peraturan & Tata Tertib"
            normalized == "tugas pokok" || normalized == "uraian tugas" -> "Tugas Pokok"
            normalized == "tanggung jawab" -> "Tanggung Jawab"
            normalized == "wewenang" -> "Wewenang"
            normalized == "catatan" || normalized == "catatan penting" || normalized == "perhatian" -> "Catatan Penting"
            else -> null
        }
    }

    private fun isMetaLine(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("no. dokumen") ||
            lower.contains("no dokumen") ||
            lower.contains("no. revisi") ||
            lower.contains("tanggal terbit") ||
            lower.contains("halaman ") ||
            lower.startsWith("nomor:")
    }

    private fun isLikelyTitleLine(text: String): Boolean {
        val cleaned = text.trim()
        if (cleaned.length !in 4..60) return false
        if (cleaned.first().isDigit()) return false
        val letters = cleaned.filter { it.isLetter() }
        if (letters.length < 4) return false
        val uppercaseRatio = letters.count { it.isUpperCase() }.toFloat() / letters.length
        return uppercaseRatio >= 0.7f
    }

    private fun formatTitleCaseIfNeeded(text: String): String = text.trim()

    private fun isNoiseWatermark(text: String): Boolean {
        val upper = text.trim().uppercase()
        return upper in setOf("ASLI", "COPY", "SALINAN", "TERKENDALI", "DOKUMEN TERKENDALI", "|", "_", "-")
    }

    private fun cleanSingleOcrLine(raw: String): String {
        return raw
            .replace('\u00A0', ' ')
            .replace("|", " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    private fun polishIndonesianSentence(raw: String): String {
        return raw
            .replace(Regex("[ \\t]+([,.;:?])"), "$1")
            .replace(Regex("\\bare pelayanan\\b", RegexOption.IGNORE_CASE), "area pelayanan")
            .replace(Regex("\\bRumah Sakil\\b", RegexOption.IGNORE_CASE), "Rumah Sakit")
            .replace(Regex("\\bkeamanannya\\b", RegexOption.IGNORE_CASE), "keamanannya")
            .replace(Regex(" {2,}"), " ")
            .trim()
    }

    private companion object {
        const val TAG = "OfflinePhotoExtractor"
    }
}
