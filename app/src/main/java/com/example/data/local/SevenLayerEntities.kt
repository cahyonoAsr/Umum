package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.ApprovalSignature
import com.example.data.ContentBlock
import com.example.data.EmergencyContact
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import com.example.data.OperationalUnit
import com.example.data.PocketBookSection
import com.example.data.SecurityArchive
import com.example.data.UserAccessProfile
import com.example.data.UserAccessRole
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject

/**
 * LAPIS 2 — Room SQLite Indexed Entities (WAL Mode) & LAPIS 4 — Write-Ahead Sync Journal Entity.
 * Uses Android's built-in org.json for zero-overhead, zero-reflection nested block serialization.
 */

@Entity(tableName = "cached_access_profiles")
data class CachedAccessProfileEntity(
    @PrimaryKey val userUid: String,
    val email: String,
    val roleName: String,
    val isRegistered: Boolean,
    val assignedUnitId: String,
    val updatedAtMs: Long
) {
    fun toDomain(): UserAccessProfile = UserAccessProfile(
        role = UserAccessRole.entries.firstOrNull { it.name == roleName } ?: UserAccessRole.VIEWER,
        isRegistered = isRegistered,
        assignedUnitId = assignedUnitId,
        isLoaded = true
    )

    companion object {
        fun fromDomain(uid: String, email: String, profile: UserAccessProfile): CachedAccessProfileEntity =
            CachedAccessProfileEntity(
                userUid = uid,
                email = email,
                roleName = profile.role.name,
                isRegistered = profile.isRegistered,
                assignedUnitId = profile.assignedUnitId,
                updatedAtMs = System.currentTimeMillis()
            )
    }
}

@Entity(
    tableName = "cached_operational_units",
    indices = [Index(value = ["sortOrder"])]
)
data class CachedOperationalUnitEntity(
    @PrimaryKey val id: String,
    val hospitalCode: String,
    val name: String,
    val description: String,
    val rules: String,
    val sortOrder: Long,
    val createdBy: String,
    val updatedBy: String,
    val createdAtSec: Long,
    val updatedAtSec: Long
) {
    fun toDomain(): OperationalUnit = OperationalUnit(
        id = id,
        hospitalCode = hospitalCode,
        name = name,
        description = description,
        rules = rules,
        sortOrder = sortOrder,
        createdBy = createdBy,
        updatedBy = updatedBy,
        createdAt = if (createdAtSec > 0L) Timestamp(createdAtSec, 0) else null,
        updatedAt = if (updatedAtSec > 0L) Timestamp(updatedAtSec, 0) else null
    )

    companion object {
        fun fromDomain(unit: OperationalUnit): CachedOperationalUnitEntity = CachedOperationalUnitEntity(
            id = unit.id,
            hospitalCode = unit.hospitalCode,
            name = unit.name,
            description = unit.description,
            rules = unit.rules,
            sortOrder = unit.sortOrder,
            createdBy = unit.createdBy,
            updatedBy = unit.updatedBy,
            createdAtSec = unit.createdAt?.seconds ?: 0L,
            updatedAtSec = unit.updatedAt?.seconds ?: 0L
        )
    }
}

@Entity(
    tableName = "cached_pocket_book_sections",
    indices = [
        Index(value = ["unitId", "sortOrder"]),
        Index(value = ["category"])
    ]
)
data class CachedPocketBookSectionEntity(
    @PrimaryKey val id: String,
    val hospitalCode: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val unitId: String,
    val sortOrder: Long,
    val blocksJson: String,
    val createdBy: String,
    val updatedBy: String,
    val createdAtSec: Long,
    val updatedAtSec: Long
) {
    fun toDomain(): PocketBookSection = PocketBookSection(
        id = id,
        hospitalCode = hospitalCode,
        title = title,
        subtitle = subtitle,
        category = category,
        unitId = unitId,
        sortOrder = sortOrder,
        blocks = SevenLayerJsonCodec.decodeBlocks(blocksJson),
        createdBy = createdBy,
        updatedBy = updatedBy,
        createdAt = if (createdAtSec > 0L) Timestamp(createdAtSec, 0) else null,
        updatedAt = if (updatedAtSec > 0L) Timestamp(updatedAtSec, 0) else null
    )

    companion object {
        fun fromDomain(section: PocketBookSection): CachedPocketBookSectionEntity =
            CachedPocketBookSectionEntity(
                id = section.id,
                hospitalCode = section.hospitalCode,
                title = section.title,
                subtitle = section.subtitle,
                category = section.category,
                unitId = section.unitId,
                sortOrder = section.sortOrder,
                blocksJson = SevenLayerJsonCodec.encodeBlocks(section.blocks),
                createdBy = section.createdBy,
                updatedBy = section.updatedBy,
                createdAtSec = section.createdAt?.seconds ?: 0L,
                updatedAtSec = section.updatedAt?.seconds ?: 0L
            )
    }
}

@Entity(
    tableName = "cached_fire_alarm_floors",
    indices = [Index(value = ["floorNumber"])]
)
data class CachedFireAlarmFloorEntity(
    @PrimaryKey val id: String,
    val hospitalCode: String,
    val floorNumber: Long,
    val floorName: String,
    val description: String,
    val zonesJson: String,
    val createdBy: String,
    val updatedBy: String,
    val createdAtSec: Long,
    val updatedAtSec: Long
) {
    fun toDomain(): FireAlarmFloor = FireAlarmFloor(
        id = id,
        hospitalCode = hospitalCode,
        floorNumber = floorNumber,
        floorName = floorName,
        description = description,
        zones = SevenLayerJsonCodec.decodeZones(zonesJson),
        createdBy = createdBy,
        updatedBy = updatedBy,
        createdAt = if (createdAtSec > 0L) Timestamp(createdAtSec, 0) else null,
        updatedAt = if (updatedAtSec > 0L) Timestamp(updatedAtSec, 0) else null
    )

    companion object {
        fun fromDomain(floor: FireAlarmFloor): CachedFireAlarmFloorEntity = CachedFireAlarmFloorEntity(
            id = floor.id,
            hospitalCode = floor.hospitalCode,
            floorNumber = floor.floorNumber,
            floorName = floor.floorName,
            description = floor.description,
            zonesJson = SevenLayerJsonCodec.encodeZones(floor.zones),
            createdBy = floor.createdBy,
            updatedBy = floor.updatedBy,
            createdAtSec = floor.createdAt?.seconds ?: 0L,
            updatedAtSec = floor.updatedAt?.seconds ?: 0L
        )
    }
}

@Entity(
    tableName = "cached_approval_signatures",
    indices = [Index(value = ["rank"])]
)
data class CachedApprovalSignatureEntity(
    @PrimaryKey val id: String,
    val hospitalCode: String,
    val rank: Long,
    val roleTitle: String,
    val signerName: String,
    val nipOrTitle: String,
    val signatureDataUrl: String,
    val signedDate: String,
    val status: String,
    val notes: String,
    val createdBy: String,
    val updatedBy: String,
    val createdAtSec: Long,
    val updatedAtSec: Long
) {
    fun toDomain(): ApprovalSignature = ApprovalSignature(
        id = id,
        hospitalCode = hospitalCode,
        rank = rank,
        roleTitle = roleTitle,
        signerName = signerName,
        nipOrTitle = nipOrTitle,
        signatureDataUrl = signatureDataUrl,
        signedDate = signedDate,
        status = status,
        notes = notes,
        createdBy = createdBy,
        updatedBy = updatedBy,
        createdAt = if (createdAtSec > 0L) Timestamp(createdAtSec, 0) else null,
        updatedAt = if (updatedAtSec > 0L) Timestamp(updatedAtSec, 0) else null
    )

    companion object {
        fun fromDomain(sig: ApprovalSignature): CachedApprovalSignatureEntity =
            CachedApprovalSignatureEntity(
                id = sig.id,
                hospitalCode = sig.hospitalCode,
                rank = sig.rank,
                roleTitle = sig.roleTitle,
                signerName = sig.signerName,
                nipOrTitle = sig.nipOrTitle,
                signatureDataUrl = sig.signatureDataUrl,
                signedDate = sig.signedDate,
                status = sig.status,
                notes = sig.notes,
                createdBy = sig.createdBy,
                updatedBy = sig.updatedBy,
                createdAtSec = sig.createdAt?.seconds ?: 0L,
                updatedAtSec = sig.updatedAt?.seconds ?: 0L
            )
    }
}

@Entity(
    tableName = "cached_security_archives",
    indices = [
        Index(value = ["eventDate", "eventTime"]),
        Index(value = ["archiveType", "eventDate"]),
        Index(value = ["status"])
    ]
)
data class CachedSecurityArchiveEntity(
    @PrimaryKey val id: String,
    val hospitalCode: String,
    val unitId: String,
    val archiveType: String,
    val title: String,
    val eventDate: String,
    val eventTime: String,
    val location: String,
    val documentNumber: String,
    val documentSubCategory: String,
    val officerName: String,
    val status: String,
    val description: String,
    val attachmentUrl: String,
    val attachmentFileName: String,
    val attachmentMimeType: String,
    val attachmentByteSize: Long,
    val attachmentRotationDegrees: Int,
    val reporterEmail: String = "",
    val reporterUnitName: String = "",
    val readByAdmin: Boolean = false,
    val adminReadBy: String = "",
    val adminConfirmed: Boolean = false,
    val adminConfirmedBy: String = "",
    val createdBy: String,
    val updatedBy: String,
    val createdAtSec: Long,
    val updatedAtSec: Long
) {
    fun toDomain(): SecurityArchive = SecurityArchive(
        id = id,
        hospitalCode = hospitalCode,
        unitId = unitId,
        archiveType = archiveType,
        title = title,
        eventDate = eventDate,
        eventTime = eventTime,
        location = location,
        documentNumber = documentNumber,
        documentSubCategory = documentSubCategory,
        officerName = officerName,
        status = status,
        description = description,
        attachmentUrl = attachmentUrl,
        attachmentFileName = attachmentFileName,
        attachmentMimeType = attachmentMimeType,
        attachmentByteSize = attachmentByteSize,
        attachmentRotationDegrees = attachmentRotationDegrees,
        reporterEmail = reporterEmail,
        reporterUnitName = reporterUnitName,
        readByAdmin = readByAdmin,
        adminReadBy = adminReadBy,
        adminConfirmed = adminConfirmed,
        adminConfirmedBy = adminConfirmedBy,
        createdBy = createdBy,
        updatedBy = updatedBy,
        createdAt = if (createdAtSec > 0L) Timestamp(createdAtSec, 0) else null,
        updatedAt = if (updatedAtSec > 0L) Timestamp(updatedAtSec, 0) else null
    )

    companion object {
        fun fromDomain(item: SecurityArchive): CachedSecurityArchiveEntity =
            CachedSecurityArchiveEntity(
                id = item.id,
                hospitalCode = item.hospitalCode,
                unitId = item.unitId,
                archiveType = item.archiveType,
                title = item.title,
                eventDate = item.eventDate,
                eventTime = item.eventTime,
                location = item.location,
                documentNumber = item.documentNumber,
                documentSubCategory = item.documentSubCategory,
                officerName = item.officerName,
                status = item.status,
                description = item.description,
                attachmentUrl = item.attachmentUrl,
                attachmentFileName = item.attachmentFileName,
                attachmentMimeType = item.attachmentMimeType,
                attachmentByteSize = item.attachmentByteSize,
                attachmentRotationDegrees = item.attachmentRotationDegrees,
                reporterEmail = item.reporterEmail,
                reporterUnitName = item.reporterUnitName,
                readByAdmin = item.readByAdmin,
                adminReadBy = item.adminReadBy,
                adminConfirmed = item.adminConfirmed,
                adminConfirmedBy = item.adminConfirmedBy,
                createdBy = item.createdBy,
                updatedBy = item.updatedBy,
                createdAtSec = item.createdAt?.seconds ?: 0L,
                updatedAtSec = item.updatedAt?.seconds ?: 0L
            )
    }
}

@Entity(
    tableName = "cached_emergency_contacts",
    indices = [
        Index(value = ["pinned", "sortOrder", "name"]),
        Index(value = ["category"])
    ]
)
data class CachedEmergencyContactEntity(
    @PrimaryKey val id: String,
    val hospitalCode: String,
    val name: String,
    val phoneNumber: String,
    val alternatePhone: String,
    val category: String,
    val unitOrAgency: String,
    val addressOrLocation: String,
    val notes: String,
    val pinned: Boolean,
    val sortOrder: Long,
    val createdBy: String,
    val updatedBy: String,
    val createdAtSec: Long,
    val updatedAtSec: Long
) {
    fun toDomain(): EmergencyContact = EmergencyContact(
        id = id,
        hospitalCode = hospitalCode,
        name = name,
        phoneNumber = phoneNumber,
        alternatePhone = alternatePhone,
        category = category,
        unitOrAgency = unitOrAgency,
        addressOrLocation = addressOrLocation,
        notes = notes,
        pinned = pinned,
        sortOrder = sortOrder,
        createdBy = createdBy,
        updatedBy = updatedBy,
        createdAt = if (createdAtSec > 0L) Timestamp(createdAtSec, 0) else null,
        updatedAt = if (updatedAtSec > 0L) Timestamp(updatedAtSec, 0) else null
    )

    companion object {
        fun fromDomain(item: EmergencyContact): CachedEmergencyContactEntity =
            CachedEmergencyContactEntity(
                id = item.id,
                hospitalCode = item.hospitalCode,
                name = item.name,
                phoneNumber = item.phoneNumber,
                alternatePhone = item.alternatePhone,
                category = item.category,
                unitOrAgency = item.unitOrAgency,
                addressOrLocation = item.addressOrLocation,
                notes = item.notes,
                pinned = item.pinned,
                sortOrder = item.sortOrder,
                createdBy = item.createdBy,
                updatedBy = item.updatedBy,
                createdAtSec = item.createdAt?.seconds ?: 0L,
                updatedAtSec = item.updatedAt?.seconds ?: 0L
            )
    }
}

/**
 * LAPIS 4 — Write-Ahead Transaction & Sync Journal Entity.
 * Logs every local mutation and tracks its cloud reconciliation status so crashes or brief
 * signal drops never lose track of an operation.
 */
@Entity(
    tableName = "pending_sync_journal",
    indices = [
        Index(value = ["status", "createdAtMs"]),
        Index(value = ["collectionName", "documentId"])
    ]
)
data class SyncJournalEntity(
    @PrimaryKey(autoGenerate = true) val journalId: Long = 0L,
    val collectionName: String,
    val documentId: String,
    val operation: String, // CREATE, UPDATE, DELETE
    val status: String,    // PENDING, SYNCED, FAILED
    val summary: String,
    val errorDetail: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

internal object SevenLayerJsonCodec {

    fun encodeBlocks(blocks: List<ContentBlock>): String {
        val arr = JSONArray()
        blocks.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("blockId", b.blockId)
                    put("type", b.type)
                    put("text", b.text)
                    put("fontFamily", b.fontFamily)
                    put("fontSizeSp", b.fontSizeSp)
                    put("bold", b.bold)
                    put("italic", b.italic)
                    put("underlined", b.underlined)
                    put("alignment", b.alignment)
                    put("textColorHex", b.textColorHex)
                    put("highlightHex", b.highlightHex)
                    put("bulletStyle", b.bulletStyle)
                    put("mediaUrl", b.mediaUrl)
                    put("caption", b.caption)
                    put("rotationDegrees", b.rotationDegrees)
                }
            )
        }
        return arr.toString()
    }

    fun decodeBlocks(json: String): List<ContentBlock> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                ContentBlock(
                    blockId = obj.optString("blockId", ""),
                    type = obj.optString("type", "TEXT"),
                    text = obj.optString("text", ""),
                    fontFamily = obj.optString("fontFamily", "DEFAULT"),
                    fontSizeSp = obj.optLong("fontSizeSp", 15L),
                    bold = obj.optBoolean("bold", false),
                    italic = obj.optBoolean("italic", false),
                    underlined = obj.optBoolean("underlined", false),
                    alignment = obj.optString("alignment", "LEFT"),
                    textColorHex = obj.optString("textColorHex", "#0F172A"),
                    highlightHex = obj.optString("highlightHex", ""),
                    bulletStyle = obj.optString("bulletStyle", "NONE"),
                    mediaUrl = obj.optString("mediaUrl", ""),
                    caption = obj.optString("caption", ""),
                    rotationDegrees = obj.optLong("rotationDegrees", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeZones(zones: List<FireAlarmZone>): String {
        val arr = JSONArray()
        zones.forEach { z ->
            arr.put(
                JSONObject().apply {
                    put("zoneId", z.zoneId)
                    put("zoneNumber", z.zoneNumber)
                    put("zoneLabel", z.zoneLabel)
                    put("notes", z.notes)
                    put("aparCount", z.safeAparCount)
                    put("hydrantCount", z.safeHydrantCount)
                    put("evacuationRouteCount", z.safeEvacuationRouteCount)
                    val roomsArr = JSONArray()
                    z.rooms.forEach { roomsArr.put(it) }
                    put("rooms", roomsArr)
                }
            )
        }
        return arr.toString()
    }

    fun decodeZones(json: String): List<FireAlarmZone> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val roomsArr = obj.optJSONArray("rooms")
                val rooms = if (roomsArr != null) {
                    List(roomsArr.length()) { rIdx -> roomsArr.optString(rIdx, "") }
                        .filter { it.isNotBlank() }
                } else emptyList()
                val num = obj.optLong("zoneNumber", 1L)
                FireAlarmZone(
                    zoneId = obj.optString("zoneId", ""),
                    zoneNumber = num,
                    zoneLabel = obj.optString("zoneLabel", "ZONA $num").ifBlank { "ZONA $num" },
                    rooms = rooms,
                    notes = obj.optString("notes", ""),
                    aparCount = obj.optLong("aparCount", 0L).coerceIn(0L, 999L),
                    hydrantCount = obj.optLong("hydrantCount", 0L).coerceIn(0L, 999L),
                    evacuationRouteCount = obj.optLong("evacuationRouteCount", 0L).coerceIn(0L, 999L)
                )
            }
        }.getOrDefault(emptyList())
    }
}
