package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MerriweatherFontFamily
import com.example.ui.theme.MontserratFontFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SUPER_ADMIN_EMAIL = "saputragadel@gmail.com"
const val HOSPITAL_CODE_RSMPP = "RSMPP"
const val UNIT_ALL_ACCESS = "ALL"

fun normalizeEmailToKey(email: String): String {
    return email.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")
}

enum class UserAccessRole {
    SUPER_ADMIN,
    AUTHORIZED_CONTROLLER,
    VIEWER;

    val canModifyData: Boolean
        get() = this == SUPER_ADMIN || this == AUTHORIZED_CONTROLLER

    val canManageAccess: Boolean
        get() = this == SUPER_ADMIN
}

data class UserAccessProfile(
    val role: UserAccessRole = UserAccessRole.VIEWER,
    val isRegistered: Boolean = false,
    val assignedUnitId: String = "",
    val isLoaded: Boolean = false
) {
    val canModifyData: Boolean
        get() = role.canModifyData

    val canManageAccess: Boolean
        get() = role.canManageAccess

    val hasAllUnitsAccess: Boolean
        get() = role == UserAccessRole.SUPER_ADMIN || (isRegistered && assignedUnitId == UNIT_ALL_ACCESS)

    /**
     * Dokumen Keamanan read/download access: ALL registered RSMPP accounts can view & download;
     * uploading, editing, deleting, and managing document categories remain EXCLUSIVE to Super Admin.
     */
    val hasSecurityDocumentAccess: Boolean
        get() = isRegistered

    /**
     * Every registered account can open Arsip to submit and view their own isolated Laporan Kejadian.
     */
    val hasSecurityArchiveAccess: Boolean
        get() = isRegistered

    val canCreateIncidentReports: Boolean
        get() = isRegistered

    /**
     * View ALL accounts' reports, upload Dokumen Keamanan, Edit / Delete / Mark Read / Confirm is EXCLUSIVE to Super Admin (saputragadel@gmail.com).
     */
    val canManageSecurityArchives: Boolean
        get() = role == UserAccessRole.SUPER_ADMIN
}

enum class SectionCategory(val label: String) {
    AREA_KHUSUS("Area Khusus"),
    LANTAI("Lantai Gedung");

    companion object {
        fun fromRaw(raw: String?): SectionCategory =
            entries.firstOrNull { it.name == raw } ?: LANTAI
    }
}

enum class RichBlockType {
    TEXT,
    IMAGE,
    VIDEO;

    companion object {
        fun fromRaw(raw: String?): RichBlockType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class RichFontFamily(val label: String, val composeFamily: FontFamily) {
    DEFAULT("Inter (Standar)", InterFontFamily),
    SANS("Plus Jakarta (Modern)", PlusJakartaSansFamily),
    SERIF("Merriweather (Formal)", MerriweatherFontFamily),
    MONO("JetBrains Mono (Kode)", JetBrainsMonoFontFamily),
    MODERN("Montserrat (Judul)", MontserratFontFamily);

    companion object {
        fun fromRaw(raw: String?): RichFontFamily =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

enum class RichTextAlign(val label: String, val composeAlign: TextAlign) {
    LEFT("Rata Kiri", TextAlign.Start),
    CENTER("Tengah", TextAlign.Center),
    RIGHT("Rata Kanan", TextAlign.End),
    JUSTIFY("Rata Kanan-Kiri", TextAlign.Justify);

    companion object {
        fun fromRaw(raw: String?): RichTextAlign =
            entries.firstOrNull { it.name == raw } ?: LEFT
    }
}

enum class RichBulletStyle(val label: String) {
    NONE("Paragraf"),
    BULLET("Poin (•)"),
    NUMBERED("Bernomor"),
    CALLOUT("Kotak Penting");

    companion object {
        fun fromRaw(raw: String?): RichBulletStyle =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class AuthorizedController(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val canEdit: Boolean = false,
    val unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
    val grantedBy: String = SUPER_ADMIN_EMAIL,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentBlock(
    val blockId: String = "",
    val type: String = RichBlockType.TEXT.name,
    val text: String = "",
    val fontFamily: String = RichFontFamily.DEFAULT.name,
    val fontSizeSp: Long = 15L,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underlined: Boolean = false,
    val alignment: String = RichTextAlign.LEFT.name,
    val textColorHex: String = "#0F172A",
    val highlightHex: String = "",
    val bulletStyle: String = RichBulletStyle.NONE.name,
    val mediaUrl: String = "",
    val caption: String = "",
    val rotationDegrees: Long = 0L
) {
    val blockType: RichBlockType get() = RichBlockType.fromRaw(type)
    val parsedFontFamily: RichFontFamily get() = RichFontFamily.fromRaw(fontFamily)
    val parsedAlignment: RichTextAlign get() = RichTextAlign.fromRaw(alignment)
    val parsedBulletStyle: RichBulletStyle get() = RichBulletStyle.fromRaw(bulletStyle)
    val normalizedRotationDegrees: Int
        get() {
            val snapped = ((((rotationDegrees.toInt() % 360) + 360) % 360) / 90) * 90
            return when (snapped) {
                90, 180, 270 -> snapped
                else -> 0
            }
        }

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "blockId" to blockId,
        "type" to type,
        "text" to text.take(4000),
        "fontFamily" to fontFamily,
        "fontSizeSp" to fontSizeSp.coerceIn(12L, 32L),
        "bold" to bold,
        "italic" to italic,
        "underlined" to underlined,
        "alignment" to alignment,
        "textColorHex" to textColorHex,
        "highlightHex" to highlightHex,
        "bulletStyle" to bulletStyle,
        "mediaUrl" to mediaUrl.take(220_000),
        "caption" to caption.take(250),
        "rotationDegrees" to normalizedRotationDegrees.toLong()
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ContentBlock = ContentBlock(
            blockId = (map["blockId"] as? String).orEmpty(),
            type = (map["type"] as? String) ?: RichBlockType.TEXT.name,
            text = (map["text"] as? String).orEmpty(),
            fontFamily = (map["fontFamily"] as? String) ?: RichFontFamily.DEFAULT.name,
            fontSizeSp = (map["fontSizeSp"] as? Number)?.toLong() ?: 15L,
            bold = (map["bold"] as? Boolean) ?: false,
            italic = (map["italic"] as? Boolean) ?: false,
            underlined = (map["underlined"] as? Boolean) ?: false,
            alignment = (map["alignment"] as? String) ?: RichTextAlign.LEFT.name,
            textColorHex = (map["textColorHex"] as? String) ?: "#0F172A",
            highlightHex = (map["highlightHex"] as? String).orEmpty(),
            bulletStyle = (map["bulletStyle"] as? String) ?: RichBulletStyle.NONE.name,
            mediaUrl = (map["mediaUrl"] as? String).orEmpty(),
            caption = (map["caption"] as? String).orEmpty(),
            rotationDegrees = (map["rotationDegrees"] as? Number)?.toLong() ?: 0L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PocketBookSection(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val title: String = "",
    val subtitle: String = "",
    val category: String = SectionCategory.LANTAI.name,
    val unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
    val sortOrder: Long = 0L,
    val blocks: List<ContentBlock> = emptyList(),
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: SectionCategory get() = SectionCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class FireAlarmZone(
    val zoneId: String = "",
    val zoneNumber: Long = 1L,
    val zoneLabel: String = "ZONA 1",
    val rooms: List<String> = emptyList(),
    val notes: String = "",
    val aparCount: Long = 0L,
    val hydrantCount: Long = 0L,
    val evacuationRouteCount: Long = 0L
) {
    val safeAparCount: Long get() = aparCount.coerceIn(0L, 999L)
    val safeHydrantCount: Long get() = hydrantCount.coerceIn(0L, 999L)
    val safeEvacuationRouteCount: Long get() = evacuationRouteCount.coerceIn(0L, 999L)
    val totalSafetyAssets: Long get() = safeAparCount + safeHydrantCount + safeEvacuationRouteCount

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "zoneId" to zoneId,
        "zoneNumber" to zoneNumber.coerceIn(1L, 999L),
        "zoneLabel" to zoneLabel.take(60),
        "rooms" to rooms.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(40),
        "notes" to notes.take(300),
        "aparCount" to safeAparCount,
        "hydrantCount" to safeHydrantCount,
        "evacuationRouteCount" to safeEvacuationRouteCount
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): FireAlarmZone {
            val rawRooms = (map["rooms"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val num = (map["zoneNumber"] as? Number)?.toLong() ?: 1L
            return FireAlarmZone(
                zoneId = (map["zoneId"] as? String).orEmpty(),
                zoneNumber = num,
                zoneLabel = (map["zoneLabel"] as? String)?.ifBlank { "ZONA $num" } ?: "ZONA $num",
                rooms = rawRooms,
                notes = (map["notes"] as? String).orEmpty(),
                aparCount = ((map["aparCount"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 999L),
                hydrantCount = ((map["hydrantCount"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 999L),
                evacuationRouteCount = ((map["evacuationRouteCount"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 999L)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FireAlarmFloor(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val floorNumber: Long = 1L,
    val floorName: String = "",
    val description: String = "",
    val zones: List<FireAlarmZone> = emptyList(),
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalAparCount: Long get() = zones.sumOf { it.safeAparCount }
    val totalHydrantCount: Long get() = zones.sumOf { it.safeHydrantCount }
    val totalEvacuationRouteCount: Long get() = zones.sumOf { it.safeEvacuationRouteCount }
    val totalSafetyAssets: Long get() = totalAparCount + totalHydrantCount + totalEvacuationRouteCount
}

data class FireSafetyInventorySummary(
    val floorCount: Int = 0,
    val zoneCount: Int = 0,
    val totalApar: Long = 0L,
    val totalHydrant: Long = 0L,
    val totalEvacuationRoutes: Long = 0L
) {
    val grandTotalAssets: Long get() = totalApar + totalHydrant + totalEvacuationRoutes

    companion object {
        fun fromFloors(floors: List<FireAlarmFloor>): FireSafetyInventorySummary =
            FireSafetyInventorySummary(
                floorCount = floors.size,
                zoneCount = floors.sumOf { it.zones.size },
                totalApar = floors.sumOf { it.totalAparCount },
                totalHydrant = floors.sumOf { it.totalHydrantCount },
                totalEvacuationRoutes = floors.sumOf { it.totalEvacuationRouteCount }
            )
    }
}

enum class ApprovalStatus(val label: String) {
    MENUNGGU("Menunggu TTD"),
    DISAHKAN("Disahkan");

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: MENUNGGU
    }
}

@Keep
@IgnoreExtraProperties
data class ApprovalSignature(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val rank: Long = 1L,
    val roleTitle: String = "",
    val signerName: String = "",
    val nipOrTitle: String = "",
    val signatureDataUrl: String = "",
    val signedDate: String = "",
    val status: String = ApprovalStatus.MENUNGGU.name,
    val notes: String = "",
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: ApprovalStatus get() = ApprovalStatus.fromRaw(status)
}

object DefaultApprovalSlots {
    const val SLOT_DIREKTUR = "ttd_1_direktur"
    const val SLOT_KA_BAG = "ttd_2_ka_bag"
    const val SLOT_KA_SUBAG = "ttd_3_ka_subag"
    const val SLOT_PEMBUAT = "ttd_4_pembuat"

    fun defaults(): List<ApprovalSignature> = listOf(
        ApprovalSignature(
            id = SLOT_DIREKTUR,
            rank = 1L,
            roleTitle = "DIREKTUR",
            signerName = "",
            nipOrTitle = "Direktur RS Mitra Plumbon Patrol",
            status = ApprovalStatus.MENUNGGU.name
        ),
        ApprovalSignature(
            id = SLOT_KA_BAG,
            rank = 2L,
            roleTitle = "KA BAG",
            signerName = "",
            nipOrTitle = "Kepala Bagian Umum & Keamanan",
            status = ApprovalStatus.MENUNGGU.name
        ),
        ApprovalSignature(
            id = SLOT_KA_SUBAG,
            rank = 3L,
            roleTitle = "KA SUBAG",
            signerName = "",
            nipOrTitle = "Kepala Sub Bagian Keamanan / Satpam",
            status = ApprovalStatus.MENUNGGU.name
        ),
        ApprovalSignature(
            id = SLOT_PEMBUAT,
            rank = 4L,
            roleTitle = "PEMBUAT",
            signerName = "",
            nipOrTitle = "Pembuat Dokumen / Sistem SATPAM RSMPP",
            status = ApprovalStatus.MENUNGGU.name
        )
    )
}

@Keep
@IgnoreExtraProperties
data class OperationalUnit(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val name: String = "",
    val description: String = "",
    val rules: String = "",
    val sortOrder: Long = 0L,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object DefaultOperationalUnits {
    const val UNIT_SATPAM = "unit_satpam"
    const val UNIT_PARKIR = "unit_parkir"
    const val UNIT_SUPIR = "unit_supir"

    fun defaults(): List<OperationalUnit> = listOf(
        OperationalUnit(
            id = UNIT_SATPAM,
            name = "SATPAM",
            description = "Pengamanan Gedung, Patroli Lantai & Tanggap Darurat",
            rules = "1. Wajib serah terima piket tepat waktu dengan seragam & atribut lengkap RSMPP.\n" +
                "2. Terapkan 5S (Senyum, Salam, Sapa, Sopan, Santun) kepada pasien, keluarga, dan tamu.\n" +
                "3. Laksanakan patroli rutin setiap 2 jam di seluruh lantai, panel listrik, dan titik APAR/Hydrant.\n" +
                "4. Pastikan jalur IGD, pintu darurat, serta ruang OK/ICU steril dari akses tidak berwenang.\n" +
                "5. Catat setiap kejadian menonjol di buku mutasi dan laporkan segera ke Danru / KA Subag.",
            sortOrder = 0L
        ),
        OperationalUnit(
            id = UNIT_PARKIR,
            name = "PARKIR",
            description = "Pengaturan Parkir, Gerbang & Kelancaran Lalu Lintas",
            rules = "1. Wajib mengenakan rompi reflektor, peluit, dan kartu identitas resmi saat bertugas.\n" +
                "2. Prioritaskan jalur masuk-keluar Ambulans & IGD agar selalu steril dan bebas hambatan.\n" +
                "3. Arahkan kendaraan roda dua, roda empat, dokter, dan tamu sesuai zona parkir resmi.\n" +
                "4. Tertibkan pencatatan/karcis masuk-keluar serta bantu keamanan kendaraan & helm pengunjung.\n" +
                "5. Dilarang melakukan pungutan di luar ketentuan resmi RS Mitra Plumbon Patrol.",
            sortOrder = 1L
        ),
        OperationalUnit(
            id = UNIT_SUPIR,
            name = "SUPIR",
            description = "Pengemudi Ambulans Siaga & Kendaraan Operasional",
            rules = "1. Cek kondisi kendaraan (BBM, rem, ban, rotator, sirine, tabung oksigen) setiap awal shift.\n" +
                "2. Gunakan sirine/strobo secara bijak hanya untuk kondisi darurat & rujukan pasien.\n" +
                "3. Ambulans wajib bersih, siap jalan, dan merespons panggilan IGD maksimal dalam 3 menit.\n" +
                "4. Catat setiap perjalanan (tanggal, tujuan, KM awal-akhir, BBM) pada logbook kendaraan.\n" +
                "5. Dilarang menggunakan kendaraan dinas RSMPP untuk kepentingan pribadi tanpa izin tertulis.",
            sortOrder = 2L
        )
    )
}

enum class SecurityArchiveType(val label: String) {
    INCIDENT_REPORT("Laporan Kejadian"),
    SECURITY_DOCUMENT("Dokumen Keamanan");

    companion object {
        fun fromRaw(raw: String?): SecurityArchiveType =
            entries.firstOrNull { it.name == raw } ?: INCIDENT_REPORT
    }
}

enum class SecurityArchiveStatus(val label: String) {
    SELESAI("Selesai"),
    TINDAK_LANJUT("Tindak Lanjut"),
    DARURAT("Darurat"),
    ARSIP("Arsip Aktif");

    companion object {
        fun fromRaw(raw: String?): SecurityArchiveStatus =
            entries.firstOrNull { it.name == raw } ?: SELESAI
    }
}

object SecurityDocumentCategories {
    val presets: List<String> = listOf(
        "Berita Acara",
        "Surat Tugas",
        "Jadwal Shift",
        "Inventaris",
        "SOP / Kebijakan",
        "Mutasi Jaga",
        "Lainnya"
    )
}

@Keep
@IgnoreExtraProperties
data class SecurityArchive(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
    val archiveType: String = SecurityArchiveType.INCIDENT_REPORT.name,
    val title: String = "",
    val eventDate: String = "",
    val eventTime: String = "",
    val location: String = "",
    val documentNumber: String = "",
    val documentSubCategory: String = "",
    val officerName: String = "",
    val status: String = SecurityArchiveStatus.SELESAI.name,
    val description: String = "",
    val attachmentUrl: String = "",
    val attachmentFileName: String = "",
    val attachmentMimeType: String = "",
    val attachmentByteSize: Long = 0L,
    val attachmentRotationDegrees: Int = 0,
    val reporterEmail: String = "",
    val reporterUnitName: String = "",
    val readByAdmin: Boolean = false,
    val adminReadBy: String = "",
    val adminConfirmed: Boolean = false,
    val adminConfirmedBy: String = "",
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: SecurityArchiveType get() = SecurityArchiveType.fromRaw(archiveType)
    val parsedStatus: SecurityArchiveStatus get() = SecurityArchiveStatus.fromRaw(status)
    val hasAttachment: Boolean get() = attachmentUrl.isNotBlank()
    val plainDescription: String get() = com.example.ui.screens.ArchiveWordDescriptionCodec.stripMetadata(description)
    val needsAdminReview: Boolean
        get() = parsedType == SecurityArchiveType.INCIDENT_REPORT && (!readByAdmin || !adminConfirmed)
    val isImageAttachment: Boolean
        get() = hasAttachment && (
            attachmentMimeType.startsWith("image/", ignoreCase = true) ||
                attachmentUrl.startsWith("data:image", ignoreCase = true) ||
                attachmentFileName.endsWith(".jpg", ignoreCase = true) ||
                attachmentFileName.endsWith(".jpeg", ignoreCase = true) ||
                attachmentFileName.endsWith(".png", ignoreCase = true) ||
                attachmentFileName.endsWith(".webp", ignoreCase = true)
            )

    fun toPlainTextReport(): String = buildString {
        val header = if (parsedType == SecurityArchiveType.INCIDENT_REPORT) {
            "ARSIP LAPORAN KEJADIAN — UNIT KEAMANAN RS MITRA PLUMBON PATROL"
        } else {
            "ARSIP DOKUMEN KEAMANAN — UNIT KEAMANAN RS MITRA PLUMBON PATROL"
        }
        appendLine(header)
        appendLine("==============================================================")
        appendLine("Judul         : $title")
        appendLine("Tanggal       : $eventDate")
        if (eventTime.isNotBlank()) appendLine("Waktu         : $eventTime")
        if (location.isNotBlank()) appendLine("Lokasi        : $location")
        if (documentNumber.isNotBlank()) appendLine("No. Dokumen   : $documentNumber")
        if (documentSubCategory.isNotBlank()) appendLine("Kategori      : $documentSubCategory")
        if (officerName.isNotBlank()) appendLine("Petugas       : $officerName")
        if (reporterEmail.isNotBlank()) appendLine("Email Pelapor : $reporterEmail (${reporterUnitName.ifBlank { "-" }})")
        appendLine("Status        : ${parsedStatus.label}")
        if (parsedType == SecurityArchiveType.INCIDENT_REPORT) {
            appendLine("Status Baca   : ${if (readByAdmin) "Sudah Dibaca Admin" else "Belum Dibaca Admin"}")
            appendLine("Konfirmasi    : ${if (adminConfirmed) "Sudah Dikonfirmasi ($adminConfirmedBy)" else "Menunggu Konfirmasi Admin"}")
        }
        if (attachmentFileName.isNotBlank()) appendLine("Lampiran      : $attachmentFileName")
        appendLine("--------------------------------------------------------------")
        appendLine("Kronologi / Keterangan:")
        appendLine(plainDescription.ifBlank { "-" })
        appendLine("==============================================================")
        if (updatedBy.isNotBlank()) appendLine("Diperbarui oleh: $updatedBy")
    }

    fun toWhatsAppIncidentMessage(): String = buildString {
        appendLine("*LAPORAN KEJADIAN — RS MITRA PLUMBON PATROL*")
        appendLine("━━━━━━━━━━━━━━━━━━━━━━")
        appendLine("*Judul:* ${title.ifBlank { "-" }}")
        appendLine("*Tanggal:* ${com.example.util.ArchiveFileManager.formatIndonesianLongDate(eventDate)}")
        if (eventTime.isNotBlank()) appendLine("*Waktu:* $eventTime WIB")
        if (location.isNotBlank()) appendLine("*Lokasi:* $location")
        appendLine("*Status:* ${parsedStatus.label}")
        if (officerName.isNotBlank()) appendLine("*Petugas:* $officerName")
        if (reporterUnitName.isNotBlank() || reporterEmail.isNotBlank()) {
            val reporterInfo = listOfNotNull(
                reporterUnitName.takeIf { it.isNotBlank() }?.let { "Unit $it" },
                reporterEmail.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            appendLine("*Pelapor:* $reporterInfo")
        }
        appendLine("*Status Admin:* ${if (adminConfirmed) "Sudah Dikonfirmasi" else if (readByAdmin) "Sudah Dibaca" else "Belum Dibaca"}")
        appendLine()
        appendLine("*Kronologi & Tindakan Penanganan:*")
        appendLine(plainDescription.ifBlank { "-" })
        appendLine("━━━━━━━━━━━━━━━━━━━━━━")
        append("_Dikirim oleh Admin Utama RSMPP_")
    }
}

@Keep
@IgnoreExtraProperties
data class IncidentTemplate(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val templateName: String = "",
    val category: String = "",
    val defaultTitle: String = "",
    val defaultLocation: String = "",
    val defaultStatus: String = SecurityArchiveStatus.SELESAI.name,
    val bodyTemplate: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedDefaultStatus: SecurityArchiveStatus
        get() = when (val parsed = SecurityArchiveStatus.fromRaw(defaultStatus)) {
            SecurityArchiveStatus.ARSIP -> SecurityArchiveStatus.SELESAI
            else -> parsed
        }

    val plainBodyTemplate: String
        get() = com.example.ui.screens.ArchiveWordDescriptionCodec.stripMetadata(bodyTemplate)
}

@Keep
@IgnoreExtraProperties
data class DocumentCategory(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val name: String = "",
    val sortOrder: Long = 0L,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class EmergencyContactCategory(val label: String) {
    DARURAT("Darurat & Damkar"),
    KEAMANAN("Polsek / TNI"),
    MEDIS("Medis & Ambulans"),
    UTILITAS("PLN / Utilitas"),
    INTERNAL("Internal RSMPP"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String?): EmergencyContactCategory =
            entries.firstOrNull { it.name == raw } ?: LAINNYA
    }
}

@Keep
@IgnoreExtraProperties
data class EmergencyContact(
    @DocumentId val id: String = "",
    val hospitalCode: String = HOSPITAL_CODE_RSMPP,
    val name: String = "",
    val phoneNumber: String = "",
    val alternatePhone: String = "",
    val category: String = EmergencyContactCategory.DARURAT.name,
    val unitOrAgency: String = "",
    val addressOrLocation: String = "",
    val notes: String = "",
    val pinned: Boolean = false,
    val sortOrder: Long = 0L,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: EmergencyContactCategory
        get() = EmergencyContactCategory.fromRaw(category)

    val dialablePhone: String
        get() = sanitizeDialablePhone(phoneNumber)

    val dialableAlternatePhone: String
        get() = sanitizeDialablePhone(alternatePhone)

    val whatsAppPhone: String
        get() = formatWhatsAppNumber(alternatePhone).ifBlank { formatWhatsAppNumber(phoneNumber) }

    fun toShareText(): String = buildString {
        appendLine("KONTAK PENTING — RS MITRA PLUMBON PATROL")
        appendLine("Nama     : ${name.ifBlank { "-" }}")
        appendLine("Kategori : ${parsedCategory.label}")
        appendLine("Telepon  : ${phoneNumber.ifBlank { "-" }}")
        if (alternatePhone.isNotBlank()) appendLine("Cadangan : $alternatePhone")
        if (unitOrAgency.isNotBlank()) appendLine("Instansi : $unitOrAgency")
        if (addressOrLocation.isNotBlank()) appendLine("Lokasi   : $addressOrLocation")
        if (notes.isNotBlank()) appendLine("Catatan  : $notes")
    }.trim()

    companion object {
        fun sanitizeDialablePhone(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val hasLeadingPlus = trimmed.startsWith("+")
            val digits = trimmed.filter { it.isDigit() }
            if (digits.isEmpty()) return ""
            return if (hasLeadingPlus) "+$digits" else digits
        }

        fun formatWhatsAppNumber(raw: String): String {
            val cleaned = sanitizeDialablePhone(raw).removePrefix("+")
            // Emergency shortcodes (110, 113, 119, 123) or extensions (< 9 digits) are not WhatsApp numbers
            if (cleaned.length < 9) return ""
            return when {
                cleaned.startsWith("62") -> cleaned
                cleaned.startsWith("0") -> "62${cleaned.drop(1)}"
                else -> cleaned
            }
        }
    }
}

enum class RegistrationRequestStatus(val label: String) {
    PENDING("Menunggu Tinjauan"),
    APPROVED("Disetujui Admin"),
    REJECTED("Ditolak Admin");

    companion object {
        fun fromRaw(raw: String?): RegistrationRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class RegistrationRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val jobTitle: String = "",
    val requestedUnitId: String = DefaultOperationalUnits.UNIT_SATPAM,
    val requestedUnitName: String = "SATPAM",
    val status: String = RegistrationRequestStatus.PENDING.name,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RegistrationRequestStatus get() = RegistrationRequestStatus.fromRaw(status)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
