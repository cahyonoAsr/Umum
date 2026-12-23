package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SevenLayerDao {

    // --- Access Profile ---
    @Query("SELECT * FROM cached_access_profiles WHERE userUid = :userUid LIMIT 1")
    suspend fun getAccessProfile(userUid: String): CachedAccessProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccessProfile(entity: CachedAccessProfileEntity)

    @Query("DELETE FROM cached_access_profiles")
    suspend fun clearAccessProfiles()

    // --- Operational Units ---
    @Query("SELECT * FROM cached_operational_units ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllOperationalUnits(): List<CachedOperationalUnitEntity>

    @Query("SELECT * FROM cached_operational_units WHERE id = :unitId LIMIT 1")
    suspend fun getOperationalUnitById(unitId: String): CachedOperationalUnitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOperationalUnits(items: List<CachedOperationalUnitEntity>)

    @Query("DELETE FROM cached_operational_units")
    suspend fun clearOperationalUnits()

    @Transaction
    suspend fun replaceAllOperationalUnits(items: List<CachedOperationalUnitEntity>) {
        clearOperationalUnits()
        if (items.isNotEmpty()) upsertOperationalUnits(items)
    }

    @Query("SELECT COUNT(*) FROM cached_operational_units")
    suspend fun countOperationalUnits(): Int

    // --- Pocket Book Sections ---
    @Query("SELECT * FROM cached_pocket_book_sections ORDER BY sortOrder ASC, createdAtSec ASC")
    suspend fun getAllPocketBookSections(): List<CachedPocketBookSectionEntity>

    @Query("SELECT * FROM cached_pocket_book_sections WHERE unitId = :unitId ORDER BY sortOrder ASC, createdAtSec ASC")
    suspend fun getPocketBookSectionsByUnit(unitId: String): List<CachedPocketBookSectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPocketBookSections(items: List<CachedPocketBookSectionEntity>)

    @Query("DELETE FROM cached_pocket_book_sections")
    suspend fun clearAllPocketBookSections()

    @Query("DELETE FROM cached_pocket_book_sections WHERE unitId = :unitId")
    suspend fun clearPocketBookSectionsForUnit(unitId: String)

    @Query("DELETE FROM cached_pocket_book_sections WHERE id = :sectionId")
    suspend fun deletePocketBookSectionById(sectionId: String)

    @Transaction
    suspend fun replaceAllPocketBookSections(items: List<CachedPocketBookSectionEntity>) {
        clearAllPocketBookSections()
        if (items.isNotEmpty()) upsertPocketBookSections(items)
    }

    @Transaction
    suspend fun replacePocketBookSectionsForUnit(unitId: String, items: List<CachedPocketBookSectionEntity>) {
        clearPocketBookSectionsForUnit(unitId)
        if (items.isNotEmpty()) upsertPocketBookSections(items)
    }

    @Query("SELECT COUNT(*) FROM cached_pocket_book_sections")
    suspend fun countPocketBookSections(): Int

    // --- Fire Alarm Floors ---
    @Query("SELECT * FROM cached_fire_alarm_floors ORDER BY floorNumber ASC, floorName ASC")
    suspend fun getAllFireAlarmFloors(): List<CachedFireAlarmFloorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFireAlarmFloors(items: List<CachedFireAlarmFloorEntity>)

    @Query("DELETE FROM cached_fire_alarm_floors")
    suspend fun clearFireAlarmFloors()

    @Query("DELETE FROM cached_fire_alarm_floors WHERE id = :floorId")
    suspend fun deleteFireAlarmFloorById(floorId: String)

    @Transaction
    suspend fun replaceAllFireAlarmFloors(items: List<CachedFireAlarmFloorEntity>) {
        clearFireAlarmFloors()
        if (items.isNotEmpty()) upsertFireAlarmFloors(items)
    }

    @Query("SELECT COUNT(*) FROM cached_fire_alarm_floors")
    suspend fun countFireAlarmFloors(): Int

    // --- Approval Signatures ---
    @Query("SELECT * FROM cached_approval_signatures ORDER BY rank ASC")
    suspend fun getAllApprovalSignatures(): List<CachedApprovalSignatureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApprovalSignatures(items: List<CachedApprovalSignatureEntity>)

    @Query("DELETE FROM cached_approval_signatures")
    suspend fun clearApprovalSignatures()

    @Transaction
    suspend fun replaceAllApprovalSignatures(items: List<CachedApprovalSignatureEntity>) {
        clearApprovalSignatures()
        if (items.isNotEmpty()) upsertApprovalSignatures(items)
    }

    @Query("SELECT COUNT(*) FROM cached_approval_signatures")
    suspend fun countApprovalSignatures(): Int

    // --- Security Archives (Unit Keamanan) ---
    @Query("SELECT * FROM cached_security_archives ORDER BY eventDate DESC, eventTime DESC, createdAtSec DESC")
    suspend fun getAllSecurityArchives(): List<CachedSecurityArchiveEntity>

    @Query(
        "SELECT * FROM cached_security_archives " +
            "WHERE (archiveType = 'INCIDENT_REPORT' AND createdBy = :userUid) " +
            "OR (:includeSecurityDocuments = 1 AND archiveType = 'SECURITY_DOCUMENT') " +
            "ORDER BY eventDate DESC, eventTime DESC, createdAtSec DESC"
    )
    suspend fun getIsolatedSecurityArchives(
        userUid: String,
        includeSecurityDocuments: Boolean
    ): List<CachedSecurityArchiveEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSecurityArchives(items: List<CachedSecurityArchiveEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSecurityArchive(item: CachedSecurityArchiveEntity)

    @Query("DELETE FROM cached_security_archives")
    suspend fun clearSecurityArchives()

    @Query("DELETE FROM cached_security_archives WHERE id = :archiveId")
    suspend fun deleteSecurityArchiveById(archiveId: String)

    @Transaction
    suspend fun replaceAllSecurityArchives(items: List<CachedSecurityArchiveEntity>) {
        clearSecurityArchives()
        if (items.isNotEmpty()) upsertSecurityArchives(items)
    }

    @Query("SELECT COUNT(*) FROM cached_security_archives")
    suspend fun countSecurityArchives(): Int

    // --- Emergency Contacts (Kontak Penting) ---
    @Query("SELECT * FROM cached_emergency_contacts ORDER BY pinned DESC, sortOrder ASC, name ASC")
    suspend fun getAllEmergencyContacts(): List<CachedEmergencyContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmergencyContacts(items: List<CachedEmergencyContactEntity>)

    @Query("DELETE FROM cached_emergency_contacts")
    suspend fun clearEmergencyContacts()

    @Query("DELETE FROM cached_emergency_contacts WHERE id = :contactId")
    suspend fun deleteEmergencyContactById(contactId: String)

    @Transaction
    suspend fun replaceAllEmergencyContacts(items: List<CachedEmergencyContactEntity>) {
        clearEmergencyContacts()
        if (items.isNotEmpty()) upsertEmergencyContacts(items)
    }

    @Query("SELECT COUNT(*) FROM cached_emergency_contacts")
    suspend fun countEmergencyContacts(): Int

    // --- Lapis 4: Write-Ahead Sync Journal ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncJournal(entry: SyncJournalEntity): Long

    @Query("UPDATE pending_sync_journal SET status = :status, errorDetail = :errorDetail, updatedAtMs = :updatedAtMs WHERE journalId = :journalId")
    suspend fun updateSyncJournalStatus(
        journalId: Long,
        status: String,
        errorDetail: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("SELECT COUNT(*) FROM pending_sync_journal WHERE status = 'PENDING'")
    fun observePendingSyncCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pending_sync_journal WHERE status = 'PENDING'")
    suspend fun countPendingSyncs(): Int

    @Query("SELECT COUNT(*) FROM pending_sync_journal WHERE status = 'SYNCED'")
    suspend fun countSyncedJournalEntries(): Int

    @Query("DELETE FROM pending_sync_journal WHERE status = 'SYNCED' AND updatedAtMs < :olderThanMs")
    suspend fun pruneOldSyncedJournal(olderThanMs: Long)

    @Query("DELETE FROM pending_sync_journal")
    suspend fun clearSyncJournal()

    @Transaction
    suspend fun clearAllCachedData() {
        clearAccessProfiles()
        clearOperationalUnits()
        clearAllPocketBookSections()
        clearFireAlarmFloors()
        clearApprovalSignatures()
        clearSecurityArchives()
        clearEmergencyContacts()
    }
}
