package com.example.data

import android.content.Context
import com.example.data.local.MemoryL1Cache
import com.example.data.local.SevenLayerEngine
import com.example.data.local.SevenLayerHealthReport
import com.example.data.repo.EmergencyContactRepositoryDelegate
import com.example.data.repo.FireAlarmRepositoryDelegate
import com.example.data.repo.PocketBookRepositoryDelegate
import com.example.data.repo.RepoContext
import com.example.data.repo.SecurityArchiveRepositoryDelegate
import com.example.data.repo.UnitsSignaturesAccessDelegate
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn

/**
 * Facade repository coordinating the 7-layer cache engine and focused domain delegates:
 * - [PocketBookRepositoryDelegate] (SOP / Buku Saku)
 * - [FireAlarmRepositoryDelegate] (Zona Fire Alarm)
 * - [SecurityArchiveRepositoryDelegate] (Arsip Unit Keamanan)
 * - [UnitsSignaturesAccessDelegate] (Akses Akun, TTD Pengesahan, Unit Operasional)
 */
class SatpamRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localEngine: SevenLayerEngine? = null
) {
    constructor(context: Context) : this(
        db = SevenLayerEngine.getConfiguredFirestore(context),
        localEngine = SevenLayerEngine(context)
    )

    private val repoContext = RepoContext(db = db, auth = auth, localEngine = localEngine)
    private val pocketBookDelegate = PocketBookRepositoryDelegate(repoContext)
    private val fireAlarmDelegate = FireAlarmRepositoryDelegate(repoContext)
    private val emergencyContactDelegate = EmergencyContactRepositoryDelegate(repoContext)
    private val securityArchiveDelegate = SecurityArchiveRepositoryDelegate(repoContext)
    private val unitsSignaturesAccessDelegate = UnitsSignaturesAccessDelegate(repoContext)

    // --- 7-LAYER LOCAL ENGINE LIFECYCLE & TELEMETRY ---

    suspend fun initializeSevenLayerSession(userUid: String) {
        if (userUid.isBlank()) return
        localEngine?.ensureSessionIsolation(userUid)
    }

    suspend fun clearSessionCachesOnSignOut() {
        MemoryL1Cache.clearAll()
        localEngine?.clearSessionOnSignOut()
    }

    suspend fun collectSevenLayerHealth(): SevenLayerHealthReport {
        return localEngine?.collectHealthReport() ?: SevenLayerHealthReport(
            l1RamEntries = MemoryL1Cache.totalCachedEntries(),
            l1RamHits = MemoryL1Cache.hitCount()
        )
    }

    suspend fun cleanTemporaryCaches(): Long {
        return localEngine?.cleanTemporaryCaches() ?: run {
            MemoryL1Cache.clearAll()
            0L
        }
    }

    fun observePendingSyncCount(): Flow<Int> {
        val engine = localEngine ?: return flowOf(0)
        return flow {
            emitAll(engine.dao.observePendingSyncCount())
        }.flowOn(Dispatchers.IO)
    }

    // --- ACCESS CONTROL & ROLES ---

    fun observeUserAccessProfile(userUid: String, userEmail: String?): Flow<UserAccessProfile> =
        unitsSignaturesAccessDelegate.observeUserAccessProfile(userUid, userEmail)

    fun observeAuthorizedControllers(userUid: String, userEmail: String?): Flow<List<AuthorizedController>> =
        unitsSignaturesAccessDelegate.observeAuthorizedControllers(userUid, userEmail)

    suspend fun grantControllerAccess(
        emailRaw: String,
        displayNameRaw: String,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
        canEdit: Boolean = false
    ): Result<Unit> = unitsSignaturesAccessDelegate.grantControllerAccess(
        emailRaw = emailRaw,
        displayNameRaw = displayNameRaw,
        unitId = unitId,
        canEdit = canEdit
    )

    suspend fun updateControllerUnit(emailKey: String, unitId: String): Result<Unit> =
        unitsSignaturesAccessDelegate.updateControllerUnit(emailKey, unitId)

    suspend fun setControllerCanEdit(emailKey: String, canEdit: Boolean): Result<Unit> =
        unitsSignaturesAccessDelegate.setControllerCanEdit(emailKey, canEdit)

    suspend fun revokeControllerAccess(emailKey: String): Result<Unit> =
        unitsSignaturesAccessDelegate.revokeControllerAccess(emailKey)

    // --- SELF-REGISTRATION QUEUE ---

    fun observeOwnRegistrationRequest(userUid: String, userEmail: String?): Flow<RegistrationRequest?> =
        unitsSignaturesAccessDelegate.observeOwnRegistrationRequest(userUid, userEmail)

    fun observeAllRegistrationRequests(userUid: String, userEmail: String?): Flow<List<RegistrationRequest>> =
        unitsSignaturesAccessDelegate.observeAllRegistrationRequests(userUid, userEmail)

    suspend fun submitRegistrationRequest(
        userEmail: String,
        fullName: String,
        jobTitle: String,
        requestedUnitId: String,
        requestedUnitName: String
    ): Result<Unit> = unitsSignaturesAccessDelegate.submitRegistrationRequest(
        userEmail = userEmail,
        fullName = fullName,
        jobTitle = jobTitle,
        requestedUnitId = requestedUnitId,
        requestedUnitName = requestedUnitName
    )

    suspend fun approveRegistrationRequest(
        request: RegistrationRequest,
        finalUnitId: String,
        finalUnitName: String,
        canEdit: Boolean
    ): Result<Unit> = unitsSignaturesAccessDelegate.approveRegistrationRequest(
        request = request,
        finalUnitId = finalUnitId,
        finalUnitName = finalUnitName,
        canEdit = canEdit
    )

    suspend fun rejectRegistrationRequest(
        emailKey: String,
        reason: String
    ): Result<Unit> = unitsSignaturesAccessDelegate.rejectRegistrationRequest(emailKey, reason)

    // --- POCKET BOOK / SOP ---

    fun observePocketBookSections(userUid: String, accessProfile: UserAccessProfile): Flow<List<PocketBookSection>> =
        pocketBookDelegate.observePocketBookSections(userUid, accessProfile)

    suspend fun backfillLegacySectionUnitIdsIfNeeded() =
        pocketBookDelegate.backfillLegacySectionUnitIdsIfNeeded()

    suspend fun createPocketBookSection(
        title: String,
        subtitle: String,
        category: SectionCategory,
        sortOrder: Long,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
        blocks: List<ContentBlock> = emptyList(),
        customDocId: String? = null
    ): Result<Unit> = pocketBookDelegate.createPocketBookSection(
        title = title,
        subtitle = subtitle,
        category = category,
        sortOrder = sortOrder,
        unitId = unitId,
        blocks = blocks,
        customDocId = customDocId
    )

    suspend fun updatePocketBookSection(
        sectionId: String,
        title: String,
        subtitle: String,
        category: SectionCategory,
        sortOrder: Long,
        blocks: List<ContentBlock>,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM
    ): Result<Unit> = pocketBookDelegate.updatePocketBookSection(
        sectionId = sectionId,
        title = title,
        subtitle = subtitle,
        category = category,
        sortOrder = sortOrder,
        blocks = blocks,
        unitId = unitId
    )

    suspend fun deletePocketBookSection(sectionId: String): Result<Unit> =
        pocketBookDelegate.deletePocketBookSection(sectionId)

    suspend fun seedDefaultPocketBookIfEmpty(unitId: String = DefaultOperationalUnits.UNIT_SATPAM): Result<Unit> =
        pocketBookDelegate.seedDefaultPocketBookIfEmpty(unitId)

    // --- FIRE ALARM ZONES ---

    fun observeFireAlarmFloors(userUid: String): Flow<List<FireAlarmFloor>> =
        fireAlarmDelegate.observeFireAlarmFloors(userUid)

    suspend fun createFireAlarmFloor(
        floorNumber: Long,
        floorName: String,
        description: String,
        zones: List<FireAlarmZone>,
        customDocId: String? = null
    ): Result<Unit> = fireAlarmDelegate.createFireAlarmFloor(
        floorNumber = floorNumber,
        floorName = floorName,
        description = description,
        zones = zones,
        customDocId = customDocId
    )

    suspend fun updateFireAlarmFloor(
        floorId: String,
        floorNumber: Long,
        floorName: String,
        description: String,
        zones: List<FireAlarmZone>
    ): Result<Unit> = fireAlarmDelegate.updateFireAlarmFloor(
        floorId = floorId,
        floorNumber = floorNumber,
        floorName = floorName,
        description = description,
        zones = zones
    )

    suspend fun deleteFireAlarmFloor(floorId: String): Result<Unit> =
        fireAlarmDelegate.deleteFireAlarmFloor(floorId)

    suspend fun seedDefaultFireAlarmIfEmpty(): Result<Unit> =
        fireAlarmDelegate.seedDefaultFireAlarmIfEmpty()

    // --- APPROVAL SIGNATURES ---

    fun observeApprovalSignatures(userUid: String): Flow<List<ApprovalSignature>> =
        unitsSignaturesAccessDelegate.observeApprovalSignatures(userUid)

    suspend fun saveApprovalSignature(signature: ApprovalSignature): Result<Unit> =
        unitsSignaturesAccessDelegate.saveApprovalSignature(signature)

    suspend fun clearApprovalSignature(signature: ApprovalSignature): Result<Unit> =
        unitsSignaturesAccessDelegate.clearApprovalSignature(signature)

    // --- OPERATIONAL UNITS ---

    fun observeOperationalUnits(userUid: String, accessProfile: UserAccessProfile): Flow<List<OperationalUnit>> =
        unitsSignaturesAccessDelegate.observeOperationalUnits(userUid, accessProfile)

    suspend fun createOperationalUnit(
        name: String,
        description: String,
        rules: String,
        sortOrder: Long
    ): Result<Unit> = unitsSignaturesAccessDelegate.createOperationalUnit(name, description, rules, sortOrder)

    suspend fun updateOperationalUnit(
        unitId: String,
        name: String,
        description: String,
        rules: String,
        sortOrder: Long
    ): Result<Unit> = unitsSignaturesAccessDelegate.updateOperationalUnit(unitId, name, description, rules, sortOrder)

    suspend fun deleteOperationalUnit(unitId: String): Result<Unit> =
        unitsSignaturesAccessDelegate.deleteOperationalUnit(unitId)

    // --- SECURITY ARCHIVES (UNIT KEAMANAN) ---

    fun observeSecurityArchives(
        userUid: String,
        accessProfile: UserAccessProfile
    ): Flow<List<SecurityArchive>> =
        securityArchiveDelegate.observeSecurityArchives(userUid, accessProfile)

    suspend fun createSecurityArchive(
        archive: SecurityArchive,
        reporterEmail: String = "",
        reporterUnitName: String = ""
    ): Result<Unit> = securityArchiveDelegate.createSecurityArchive(
        archive = archive,
        reporterEmail = reporterEmail,
        reporterUnitName = reporterUnitName
    )

    suspend fun updateSecurityArchive(
        archive: SecurityArchive,
        previousAttachmentUrl: String = "",
        appContext: Context? = null
    ): Result<Unit> = securityArchiveDelegate.updateSecurityArchive(archive, previousAttachmentUrl, appContext)

    suspend fun markSecurityArchiveReadByAdmin(
        archiveId: String,
        isRead: Boolean
    ): Result<Unit> = securityArchiveDelegate.markIncidentReadByAdmin(archiveId, isRead)

    suspend fun confirmSecurityArchiveByAdmin(
        archiveId: String
    ): Result<Unit> = securityArchiveDelegate.confirmIncidentByAdmin(archiveId)

    suspend fun deleteSecurityArchive(
        archive: SecurityArchive,
        appContext: Context? = null
    ): Result<Unit> = securityArchiveDelegate.deleteSecurityArchive(archive, appContext)

    // --- INCIDENT REPORT TEMPLATES ---

    fun observeIncidentTemplates(
        userUid: String,
        accessProfile: UserAccessProfile
    ): Flow<List<IncidentTemplate>> =
        securityArchiveDelegate.observeIncidentTemplates(userUid, accessProfile)

    suspend fun createIncidentTemplate(template: IncidentTemplate): Result<Unit> =
        securityArchiveDelegate.createIncidentTemplate(template)

    suspend fun updateIncidentTemplate(template: IncidentTemplate): Result<Unit> =
        securityArchiveDelegate.updateIncidentTemplate(template)

    suspend fun deleteIncidentTemplate(templateId: String, templateName: String): Result<Unit> =
        securityArchiveDelegate.deleteIncidentTemplate(templateId, templateName)

    // --- DOCUMENT CATEGORIES ---

    fun observeDocumentCategories(
        userUid: String,
        accessProfile: UserAccessProfile
    ): Flow<List<DocumentCategory>> =
        securityArchiveDelegate.observeDocumentCategories(userUid, accessProfile)

    suspend fun createDocumentCategory(name: String, sortOrder: Long): Result<Unit> =
        securityArchiveDelegate.createDocumentCategory(name, sortOrder)

    suspend fun updateDocumentCategory(categoryId: String, name: String, sortOrder: Long): Result<Unit> =
        securityArchiveDelegate.updateDocumentCategory(categoryId, name, sortOrder)

    suspend fun deleteDocumentCategory(categoryId: String, categoryName: String): Result<Unit> =
        securityArchiveDelegate.deleteDocumentCategory(categoryId, categoryName)

    // --- EMERGENCY & IMPORTANT CONTACTS ---

    fun observeEmergencyContacts(userUid: String): Flow<List<EmergencyContact>> =
        emergencyContactDelegate.observeEmergencyContacts(userUid)

    suspend fun createEmergencyContact(
        name: String,
        phoneNumber: String,
        alternatePhone: String,
        category: EmergencyContactCategory,
        unitOrAgency: String,
        addressOrLocation: String,
        notes: String,
        pinned: Boolean,
        sortOrder: Long,
        customDocId: String? = null
    ): Result<Unit> = emergencyContactDelegate.createEmergencyContact(
        name = name,
        phoneNumber = phoneNumber,
        alternatePhone = alternatePhone,
        category = category,
        unitOrAgency = unitOrAgency,
        addressOrLocation = addressOrLocation,
        notes = notes,
        pinned = pinned,
        sortOrder = sortOrder,
        customDocId = customDocId
    )

    suspend fun updateEmergencyContact(
        contactId: String,
        name: String,
        phoneNumber: String,
        alternatePhone: String,
        category: EmergencyContactCategory,
        unitOrAgency: String,
        addressOrLocation: String,
        notes: String,
        pinned: Boolean,
        sortOrder: Long
    ): Result<Unit> = emergencyContactDelegate.updateEmergencyContact(
        contactId = contactId,
        name = name,
        phoneNumber = phoneNumber,
        alternatePhone = alternatePhone,
        category = category,
        unitOrAgency = unitOrAgency,
        addressOrLocation = addressOrLocation,
        notes = notes,
        pinned = pinned,
        sortOrder = sortOrder
    )

    suspend fun deleteEmergencyContact(contactId: String): Result<Unit> =
        emergencyContactDelegate.deleteEmergencyContact(contactId)

    suspend fun seedDefaultEmergencyContactsIfEmpty(): Result<Unit> =
        emergencyContactDelegate.seedDefaultEmergencyContactsIfEmpty()

    companion object {
        const val COL_AUTHORIZED_CONTROLLERS = "authorized_controllers"
        const val COL_REGISTRATION_REQUESTS = "registration_requests"
        const val COL_POCKET_BOOK_SECTIONS = "pocket_book_sections"
        const val COL_FIRE_ALARM_FLOORS = "fire_alarm_floors"
        const val COL_APPROVAL_SIGNATURES = "approval_signatures"
        const val COL_OPERATIONAL_UNITS = "operational_units"
        const val COL_SECURITY_ARCHIVES = "security_archives"
        const val COL_INCIDENT_TEMPLATES = "incident_templates"
        const val COL_DOCUMENT_CATEGORIES = "document_categories"
        const val COL_EMERGENCY_CONTACTS = "emergency_contacts"
    }
}
