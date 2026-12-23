package com.example.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders the Fire Alarm "LOKASI KEBAKARAN TERDETEKSI" alert card into a high-resolution PNG
 * bitmap and shares it directly to WhatsApp (regular or Business, with system share fallback)
 * using app-private FileProvider cache (zero storage permissions needed).
 */
object FireAlarmAlertImageGenerator {

    private const val IMAGE_WIDTH = 1080
    private const val OUTER_MARGIN = 36f
    private const val CARD_PADDING = 44f
    private const val CARD_RADIUS = 38f

    private val indonesianLocale = Locale.forLanguageTag("id-ID")

    fun buildCaption(floor: FireAlarmFloor, zone: FireAlarmZone): String = buildString {
        appendLine("*ALERT FIRE ALARM — RS MITRA PLUMBON PATROL*")
        appendLine("*${floor.floorName} • ${zone.zoneLabel}*")
        if (zone.rooms.isNotEmpty()) {
            appendLine("Ruangan: ${zone.rooms.joinToString(", ")}")
        }
        appendLine("APAR: ${zone.safeAparCount} | Hidran: ${zone.safeHydrantCount} | Evakuasi: ${zone.safeEvacuationRouteCount}")
        if (zone.notes.isNotBlank()) {
            appendLine("Catatan:")
            appendLine(zone.notes.trim())
        }
    }.trim()

    fun renderAlertCardBitmap(
        floor: FireAlarmFloor,
        zone: FireAlarmZone,
        timestampLabel: String = currentTimestampLabel()
    ): Bitmap {
        val cardLeft = OUTER_MARGIN
        val cardRight = IMAGE_WIDTH - OUTER_MARGIN
        val contentLeft = cardLeft + CARD_PADDING
        val contentRight = cardRight - CARD_PADDING
        val contentWidth = (contentRight - contentLeft).toInt().coerceAtLeast(320)

        // Paints
        val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val timestampPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 255, 255, 255)
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val alertLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE68A")
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val roomTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B2545")
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val counterTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val notesTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE68A")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val notesTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 255, 255, 255)
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        // Pre-measure flowing room chips
        val rooms = zone.rooms.ifEmpty { listOf("Belum ada ruangan terdaftar") }
        val chipPadH = 26f
        val chipIconSpace = 28f
        val chipHeight = 64f
        val chipGapX = 16f
        val chipGapY = 16f

        data class RoomChipLayout(val label: String, val x: Float, val y: Float, val width: Float)
        val roomChips = mutableListOf<RoomChipLayout>()
        var curX = 0f
        var curY = 0f
        val maxChipWidth = contentWidth.toFloat()
        val maxChipTextWidth = (maxChipWidth - chipPadH * 2f - chipIconSpace).coerceAtLeast(120f)
        rooms.forEach { room ->
            val fittedLabel = TextUtils.ellipsize(
                room,
                roomTextPaint,
                maxChipTextWidth,
                TextUtils.TruncateAt.END
            ).toString()
            val textW = roomTextPaint.measureText(fittedLabel)
            val chipW = (chipPadH * 2f + chipIconSpace + textW).coerceAtMost(maxChipWidth)
            if (curX > 0f && curX + chipW > maxChipWidth) {
                curX = 0f
                curY += chipHeight + chipGapY
            }
            roomChips += RoomChipLayout(fittedLabel, curX, curY, chipW)
            curX += chipW + chipGapX
        }
        val roomsTotalHeight = curY + chipHeight

        // Pre-measure title & floor/zone badge (stack cleanly if combined width exceeds row)
        val alertTitleText = "LOKASI KEBAKARAN TERDETEKSI"
        val floorZoneLabel = TextUtils.ellipsize(
            "${floor.floorName} • ${zone.zoneLabel}",
            badgeTextPaint,
            (contentWidth - 40f).coerceAtLeast(160f),
            TextUtils.TruncateAt.END
        ).toString()
        val alertTitleW = alertLabelPaint.measureText(alertTitleText)
        val badgeTextW = badgeTextPaint.measureText(floorZoneLabel)
        val badgeW = (badgeTextW + 38f).coerceAtMost(contentWidth.toFloat())
        val badgeH = 54f
        val stackHeaderBadge = (alertTitleW + 24f + badgeW) > contentWidth

        // Pre-measure notes StaticLayout if present
        val notesBoxPadH = 28f
        val notesBoxPadV = 22f
        val cleanNotes = zone.notes.trim()
        val notesLayout: StaticLayout? = if (cleanNotes.isNotEmpty()) {
            val notesInnerWidth = (contentWidth - (notesBoxPadH * 2f).toInt()).coerceAtLeast(200)
            StaticLayout.Builder.obtain(cleanNotes, 0, cleanNotes.length, notesTextPaint, notesInnerWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(8f, 1.0f)
                .setIncludePad(false)
                .build()
        } else {
            null
        }

        // Measure dynamic total height
        val headerBlockH = 44f
        val titleRowH = if (stackHeaderBadge) 114f else 66f
        val counterStripH = 74f
        val notesBlockH = if (notesLayout != null) {
            notesBoxPadV * 2f + 34f + notesLayout.height
        } else {
            0f
        }
        val footerBlockH = 44f

        val cardHeight = CARD_PADDING +
            headerBlockH + 22f +
            titleRowH + 28f +
            roomsTotalHeight + 28f +
            counterStripH +
            (if (notesBlockH > 0f) 24f + notesBlockH else 0f) +
            28f + footerBlockH +
            CARD_PADDING

        val totalHeight = (OUTER_MARGIN * 2f + cardHeight).toInt().coerceAtLeast(480)
        val bitmap = Bitmap.createBitmap(IMAGE_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Subtle clean outer canvas background so card pops in WhatsApp light & dark mode
        canvas.drawColor(Color.parseColor("#F3F6FA"))

        // Red Emergency Card with vertical crimson gradient
        val cardRect = RectF(cardLeft, OUTER_MARGIN, cardRight, totalHeight - OUTER_MARGIN)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, cardRect.top,
                0f, cardRect.bottom,
                Color.parseColor("#DC2626"),
                Color.parseColor("#B91C1C"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, CARD_RADIUS, CARD_RADIUS, cardPaint)

        // Subtle inner highlight border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(65, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, CARD_RADIUS, CARD_RADIUS, borderPaint)

        var y = cardRect.top + CARD_PADDING

        // 1. Hospital header + timestamp
        canvas.drawText("RS MITRA PLUMBON PATROL", contentLeft, y + 26f, headerSubPaint)
        val tsWidth = timestampPaint.measureText(timestampLabel)
        canvas.drawText(timestampLabel, contentRight - tsWidth, y + 26f, timestampPaint)
        y += headerBlockH

        // Thin divider
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 255, 255, 255)
            strokeWidth = 2f
        }
        canvas.drawLine(contentLeft, y, contentRight, y, dividerPaint)
        y += 22f

        // 2. Alert Title + Floor/Zone Pill Badge
        val translucentPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(56, 255, 255, 255)
        }
        if (stackHeaderBadge) {
            canvas.drawText(alertTitleText, contentLeft, y + 34f, alertLabelPaint)
            val badgeRect = RectF(contentLeft, y + 52f, contentLeft + badgeW, y + 52f + badgeH)
            canvas.drawRoundRect(badgeRect, 18f, 18f, translucentPillPaint)
            canvas.drawText(
                floorZoneLabel,
                badgeRect.left + (badgeRect.width() - badgeTextW).coerceAtLeast(14f) / 2f,
                badgeRect.centerY() + 10f,
                badgeTextPaint
            )
        } else {
            val badgeRect = RectF(contentRight - badgeW, y + 4f, contentRight, y + 4f + badgeH)
            canvas.drawRoundRect(badgeRect, 18f, 18f, translucentPillPaint)
            canvas.drawText(
                floorZoneLabel,
                badgeRect.left + (badgeRect.width() - badgeTextW).coerceAtLeast(14f) / 2f,
                badgeRect.centerY() + 10f,
                badgeTextPaint
            )
            canvas.drawText(alertTitleText, contentLeft, y + 42f, alertLabelPaint)
        }
        y += titleRowH + 28f

        // 3. Room Pills (white rounded cards with red accent indicator)
        val whitePillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val roomDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D62828") }
        roomChips.forEach { chip ->
            val rect = RectF(
                contentLeft + chip.x,
                y + chip.y,
                contentLeft + chip.x + chip.width,
                y + chip.y + chipHeight
            )
            canvas.drawRoundRect(rect, 20f, 20f, whitePillPaint)
            // Small red door icon badge inside pill
            val doorRect = RectF(rect.left + 20f, rect.centerY() - 12f, rect.left + 36f, rect.centerY() + 12f)
            canvas.drawRoundRect(doorRect, 4f, 4f, roomDotPaint)
            canvas.drawText(
                chip.label,
                rect.left + chipPadH + chipIconSpace,
                rect.centerY() + 11f,
                roomTextPaint
            )
        }
        y += roomsTotalHeight + 28f

        // 4. Safety Counters Strip (APAR, Hidran, Evakuasi)
        val counters = listOf(
            "APAR: ${zone.safeAparCount}",
            "Hidran: ${zone.safeHydrantCount}",
            "Evakuasi: ${zone.safeEvacuationRouteCount}"
        )
        val counterGap = 16f
        val counterW = (contentWidth - counterGap * 2f) / 3f
        val darkPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 0, 0, 0)
        }
        counters.forEachIndexed { index, label ->
            val left = contentLeft + index * (counterW + counterGap)
            val rect = RectF(left, y, left + counterW, y + counterStripH)
            canvas.drawRoundRect(rect, 20f, 20f, darkPillPaint)
            val tw = counterTextPaint.measureText(label)
            canvas.drawText(
                label,
                rect.left + (rect.width() - tw) / 2f,
                rect.centerY() + 9f,
                counterTextPaint
            )
        }
        y += counterStripH

        // 5. Notes Box (when present)
        if (notesLayout != null) {
            y += 24f
            val notesRect = RectF(contentLeft, y, contentRight, y + notesBlockH)
            val notesBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(66, 0, 0, 0)
            }
            canvas.drawRoundRect(notesRect, 22f, 22f, notesBgPaint)
            canvas.drawText("CATATAN TITIK APAR / HIDRAN / EVAKUASI", contentLeft + notesBoxPadH, y + notesBoxPadV + 20f, notesTitlePaint)
            canvas.save()
            canvas.translate(contentLeft + notesBoxPadH, y + notesBoxPadV + 34f)
            notesLayout.draw(canvas)
            canvas.restore()
            y += notesBlockH
        }

        // 6. Footer
        y += 28f
        canvas.drawLine(contentLeft, y, contentRight, y, dividerPaint)
        canvas.drawText(
            "UmumRsmpp • Sistem Tanggap Darurat Kebakaran",
            contentLeft,
            y + 34f,
            footerPaint
        )

        return bitmap
    }

    suspend fun shareAlertPhotoToWhatsApp(
        context: Context,
        floor: FireAlarmFloor,
        zone: FireAlarmZone
    ): Result<Unit> {
        val shareFile = withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = renderAlertCardBitmap(floor = floor, zone = zone)
                val dir = File(context.applicationContext.cacheDir, "rsmpp_share").apply { mkdirs() }
                // Clean up stale shared images older than 24 hours
                val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
                dir.listFiles()?.forEach { old -> if (old.lastModified() < cutoff) old.delete() }

                val rawName = "fire_alarm_${floor.floorName}_${zone.zoneLabel}_${System.currentTimeMillis()}"
                val safeName = ArchiveFileManager.sanitizeFileName(rawName, "image/png", "fire_alarm_alert")
                val targetFile = SafeUrlValidator.resolveConfinedFile(dir, safeName)
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
                bitmap.recycle()
                targetFile
            }
        }.getOrElse { err ->
            return Result.failure(
                IllegalStateException("Gagal membuat foto alarm: ${err.localizedMessage ?: "kesalahan gambar"}")
            )
        }

        val caption = buildCaption(floor, zone)
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )
            val baseIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                clipData = ClipData.newRawUri("Lokasi Fire Alarm", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val waIntent = Intent(baseIntent).apply { setPackage(pkg) }
                try {
                    context.startActivity(waIntent)
                    return@runCatching
                } catch (_: ActivityNotFoundException) {
                    // Try next WhatsApp package or fallback to system chooser
                }
            }

            val chooser = Intent.createChooser(baseIntent, "Kirim Foto Fire Alarm ke WhatsApp").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.recoverCatching { err ->
            throw IllegalStateException(
                "Tidak dapat membuka WhatsApp atau menu berbagi: ${err.localizedMessage ?: "aplikasi tidak ditemukan"}"
            )
        }
    }

    private fun currentTimestampLabel(): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale)
        return "${sdf.format(Date())} WIB"
    }
}
