package com.example.data.repo

import android.content.Context
import com.example.data.DefaultOperationalUnits
import com.example.data.DocumentCategory
import com.example.data.HOSPITAL_CODE_RSMPP
import com.example.data.IncidentTemplate
import com.example.data.OperationType
import com.example.data.OriginalPhotoStore
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.SatpamRepository.Companion.COL_DOCUMENT_CATEGORIES
import com.example.data.SatpamRepository.Companion.COL_INCIDENT_TEMPLATES
import com.example.data.SatpamRepository.Companion.COL_SECURITY_ARCHIVES
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveStatus
import com.example.data.SecurityArchiveType
import com.example.data.UserAccessProfile
import com.example.data.handleFirestoreError
import com.example.data.local.CachedSecurityArchiveEntity
import com.example.data.local.MemoryL1Cache
import com.example.util.ArchiveFileManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

internal class SecurityArchiveRepositoryDelegate(
    private val ctx: RepoContext
) {
    private val archiveComparator = compareByDescending<SecurityArchive> { it.eventDate }
        .thenByDescending { it.eventTime }
        .thenByDescending { it.createdAt ?: Timestamp(0, 0) }

    fun observeSecurityArchives(
        userUid: String,
        accessProfile: UserAccessProfile
    ): Flow<List<SecurityArchive>> = flow {
        if (userUid.isBlank() || !accessProfile.hasSecurityArchiveAccess) {
            emit(emptyList())
            return@flow
        }
        val cacheScopeKey = if (accessProfile.canManageSecurityArchives) {
            "ADMIN_ALL"
        } else {
            "USER_${userUid}_DOC_${accessProfile.hasSecurityDocumentAccess}"
        }
        var emittedLocal = false
        val l1Cached = MemoryL1Cache.getSecurityArchives(cacheScopeKey)
        if (l1Cached != null) {
            emit(l1Cached)
            emittedLocal = true
        } else if (ctx.localEngine != null) {
            val l2Cached = withContext(Dispatchers.IO) {
                runCatching {
                    val entities = if (accessProfile.canManageSecurityArchives) {
                        ctx.localEngine.dao.getAllSecurityArchives()
                    } else {
                        ctx.localEngine.dao.getIsolatedSecurityArchives(
                            userUid = userUid,
                            includeSecurityDocuments = accessProfile.hasSecurityDocumentAccess
                        )
                    }
                    entities.map { it.toDomain() }
                }.getOrDefault(emptyList())
            }
            if (l2Cached.isNotEmpty()) {
                MemoryL1Cache.putSecurityArchives(cacheScopeKey, l2Cached)
                emit(l2Cached)
                emittedLocal = true
            }
        }

        val path = COL_SECURITY_ARCHIVES
        val cloudFlow: Flow<List<SecurityArchive>> = if (accessProfile.canManageSecurityArchives) {
            // ONLY saputragadel@gmail.com sees ALL accounts' incident reports + all security documents
            ctx.db.collection(COL_SECURITY_ARCHIVES)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseSecurityArchive(doc) }
                        .sortedWith(archiveComparator)
                }
        } else {
            // Registered non-admin accounts see ONLY their own submitted INCIDENT_REPORTs (strict isolation)
            // plus shared SECURITY_DOCUMENTs if belonging to Unit Keamanan.
            val ownIncidentsFlow = ctx.db.collection(COL_SECURITY_ARCHIVES)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .whereEqualTo("archiveType", SecurityArchiveType.INCIDENT_REPORT.name)
                .whereEqualTo("createdBy", userUid)
                .snapshots()
                .map { snapshot -> snapshot.documents.mapNotNull { doc -> parseSecurityArchive(doc) } }

            val docsFlow = if (accessProfile.hasSecurityDocumentAccess) {
                ctx.db.collection(COL_SECURITY_ARCHIVES)
                    .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                    .whereEqualTo("archiveType", SecurityArchiveType.SECURITY_DOCUMENT.name)
                    .whereEqualTo("unitId", DefaultOperationalUnits.UNIT_SATPAM)
                    .snapshots()
                    .map { snapshot -> snapshot.documents.mapNotNull { doc -> parseSecurityArchive(doc) } }
            } else {
                flowOf(emptyList())
            }

            combine(ownIncidentsFlow, docsFlow) { incidents, docs ->
                (incidents + docs).distinctBy { it.id }.sortedWith(archiveComparator)
            }
        }

        emitAll(
            cloudFlow
                .onEach { archives ->
                    val previous = MemoryL1Cache.getSecurityArchives(cacheScopeKey)
                    MemoryL1Cache.putSecurityArchives(cacheScopeKey, archives)
                    if (previous != archives) {
                        ctx.localEngine?.let { engine ->
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    engine.dao.replaceAllSecurityArchives(
                                        archives.map { CachedSecurityArchiveEntity.fromDomain(it) }
                                    )
                                    engine.metadataStore.recordCloudSync("Arsip Keamanan")
                                }
                            }
                        }
                    }
                }
                .catch { error ->
                    ctx.logStreamErrorIfActive(error, userUid, OperationType.LIST, path)
                    if (!emittedLocal) throw error
                }
        )
    }.distinctUntilChanged()

    private fun parseSecurityArchive(doc: DocumentSnapshot): SecurityArchive? {
        val data = doc.data ?: return null
        val rawRot = (data["attachmentRotationDegrees"] as? Number)?.toInt() ?: 0
        val cleanRot = ((rawRot % 360) + 360) % 360
        val archiveType = (data["archiveType"] as? String) ?: SecurityArchiveType.INCIDENT_REPORT.name
        val isLegacyDoc = archiveType == SecurityArchiveType.SECURITY_DOCUMENT.name
        return SecurityArchive(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            unitId = (data["unitId"] as? String) ?: DefaultOperationalUnits.UNIT_SATPAM,
            archiveType = archiveType,
            title = (data["title"] as? String).orEmpty(),
            eventDate = (data["eventDate"] as? String).orEmpty(),
            eventTime = (data["eventTime"] as? String).orEmpty(),
            location = (data["location"] as? String).orEmpty(),
            documentNumber = (data["documentNumber"] as? String).orEmpty(),
            documentSubCategory = (data["documentSubCategory"] as? String).orEmpty(),
            officerName = (data["officerName"] as? String).orEmpty(),
            status = (data["status"] as? String) ?: SecurityArchiveStatus.SELESAI.name,
            description = (data["description"] as? String).orEmpty(),
            attachmentUrl = (data["attachmentUrl"] as? String).orEmpty(),
            attachmentFileName = (data["attachmentFileName"] as? String).orEmpty(),
            attachmentMimeType = (data["attachmentMimeType"] as? String).orEmpty(),
            attachmentByteSize = (data["attachmentByteSize"] as? Number)?.toLong() ?: 0L,
            attachmentRotationDegrees = if (cleanRot in listOf(0, 90, 180, 270)) cleanRot else 0,
            reporterEmail = (data["reporterEmail"] as? String).orEmpty(),
            reporterUnitName = (data["reporterUnitName"] as? String).orEmpty(),
            readByAdmin = (data["readByAdmin"] as? Boolean) ?: isLegacyDoc,
            adminReadBy = (data["adminReadBy"] as? String).orEmpty(),
            adminConfirmed = (data["adminConfirmed"] as? Boolean) ?: isLegacyDoc,
            adminConfirmedBy = (data["adminConfirmedBy"] as? String).orEmpty(),
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun normalizeArchiveIsoDate(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            trimmed
        } else {
            ArchiveFileManager.todayIsoDate()
        }
    }

    private fun normalizeRotationDegrees(raw: Int): Int {
        val norm = ((raw % 360) + 360) % 360
        return if (norm in listOf(0, 90, 180, 270)) norm else 0
    }

    suspend fun createSecurityArchive(
        archive: SecurityArchive,
        reporterEmail: String = "",
        reporterUnitName: String = ""
    ): Result<Unit> {
        val docId = "arc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_SECURITY_ARCHIVES/$docId"
        return try {
            val uid = ctx.requireUserId()
            val cleanTitle = archive.title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Judul laporan/dokumen wajib diisi." }

            val cleanReporterEmail = reporterEmail.trim().lowercase().ifBlank { ctx.currentEditorLabel() }.take(120)
            val isAdminSubmitter = ctx.isCurrentUserSuperAdmin(cleanReporterEmail)
            val cleanUnitName = reporterUnitName.trim().ifBlank {
                if (isAdminSubmitter) "SEMUA UNIT" else "SATPAM"
            }.take(60)

            val isIncidentReport = archive.parsedType == SecurityArchiveType.INCIDENT_REPORT
            val payload = mapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "unitId" to DefaultOperationalUnits.UNIT_SATPAM,
                "archiveType" to archive.parsedType.name,
                "title" to cleanTitle,
                "eventDate" to normalizeArchiveIsoDate(archive.eventDate),
                "eventTime" to archive.eventTime.trim().take(30),
                "location" to archive.location.trim().take(120),
                "documentNumber" to archive.documentNumber.trim().take(80),
                "documentSubCategory" to archive.documentSubCategory.trim().take(60),
                "officerName" to archive.officerName.trim().take(100),
                "status" to archive.parsedStatus.name,
                "description" to archive.description.trim().take(6000),
                "attachmentUrl" to if (isIncidentReport) "" else archive.attachmentUrl.trim().take(240_000),
                "attachmentFileName" to if (isIncidentReport) "" else archive.attachmentFileName.trim().take(180),
                "attachmentMimeType" to if (isIncidentReport) "" else archive.attachmentMimeType.trim().take(128),
                "attachmentByteSize" to if (isIncidentReport) 0L else archive.attachmentByteSize.coerceIn(0L, 25_000_000L),
                "attachmentRotationDegrees" to if (isIncidentReport) 0 else normalizeRotationDegrees(archive.attachmentRotationDegrees),
                "reporterEmail" to cleanReporterEmail,
                "reporterUnitName" to cleanUnitName,
                "readByAdmin" to isAdminSubmitter,
                "adminReadBy" to if (isAdminSubmitter) SUPER_ADMIN_EMAIL else "",
                "adminConfirmed" to isAdminSubmitter,
                "adminConfirmedBy" to if (isAdminSubmitter) SUPER_ADMIN_EMAIL else "",
                "createdBy" to uid,
                "updatedBy" to ctx.currentEditorLabel(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_SECURITY_ARCHIVES, docId, "CREATE", cleanTitle) {
                ctx.db.collection(COL_SECURITY_ARCHIVES).document(docId).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSecurityArchive(
        archive: SecurityArchive,
        previousAttachmentUrl: String = "",
        appContext: Context? = null
    ): Result<Unit> {
        val docId = archive.id.trim()
        val path = "$COL_SECURITY_ARCHIVES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID arsip tidak valid." }
            val cleanTitle = archive.title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Judul laporan/dokumen wajib diisi." }

            val isIncidentReport = archive.parsedType == SecurityArchiveType.INCIDENT_REPORT
            val newUrl = if (isIncidentReport) "" else archive.attachmentUrl.trim().take(240_000)
            ctx.runJournaledMutation(COL_SECURITY_ARCHIVES, docId, "UPDATE", cleanTitle) {
                ctx.db.collection(COL_SECURITY_ARCHIVES)
                    .document(docId)
                    .update(
                        mapOf(
                            "archiveType" to archive.parsedType.name,
                            "title" to cleanTitle,
                            "eventDate" to normalizeArchiveIsoDate(archive.eventDate),
                            "eventTime" to archive.eventTime.trim().take(30),
                            "location" to archive.location.trim().take(120),
                            "documentNumber" to archive.documentNumber.trim().take(80),
                            "documentSubCategory" to archive.documentSubCategory.trim().take(60),
                            "officerName" to archive.officerName.trim().take(100),
                            "status" to archive.parsedStatus.name,
                            "description" to archive.description.trim().take(6000),
                            "attachmentUrl" to newUrl,
                            "attachmentFileName" to if (isIncidentReport) "" else archive.attachmentFileName.trim().take(180),
                            "attachmentMimeType" to if (isIncidentReport) "" else archive.attachmentMimeType.trim().take(128),
                            "attachmentByteSize" to if (isIncidentReport) 0L else archive.attachmentByteSize.coerceIn(0L, 25_000_000L),
                            "attachmentRotationDegrees" to if (isIncidentReport) 0 else normalizeRotationDegrees(archive.attachmentRotationDegrees),
                            "updatedBy" to ctx.currentEditorLabel(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            if (appContext != null && previousAttachmentUrl.isNotBlank() && previousAttachmentUrl != newUrl) {
                OriginalPhotoStore.deleteOriginalAssetBestEffort(appContext, previousAttachmentUrl)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markIncidentReadByAdmin(archiveId: String, isRead: Boolean): Result<Unit> {
        val docId = archiveId.trim()
        val path = "$COL_SECURITY_ARCHIVES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID laporan tidak valid." }
            ctx.db.collection(COL_SECURITY_ARCHIVES)
                .document(docId)
                .update(
                    mapOf(
                        "readByAdmin" to isRead,
                        "adminReadBy" to if (isRead) SUPER_ADMIN_EMAIL else "",
                        "updatedBy" to ctx.currentEditorLabel(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmIncidentByAdmin(archiveId: String): Result<Unit> {
        val docId = archiveId.trim()
        val path = "$COL_SECURITY_ARCHIVES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID laporan tidak valid." }
            ctx.db.collection(COL_SECURITY_ARCHIVES)
                .document(docId)
                .update(
                    mapOf(
                        "readByAdmin" to true,
                        "adminReadBy" to SUPER_ADMIN_EMAIL,
                        "adminConfirmed" to true,
                        "adminConfirmedBy" to SUPER_ADMIN_EMAIL,
                        "updatedBy" to ctx.currentEditorLabel(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSecurityArchive(
        archive: SecurityArchive,
        appContext: Context? = null
    ): Result<Unit> {
        val docId = archive.id.trim()
        val path = "$COL_SECURITY_ARCHIVES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.isNotBlank()) { "ID arsip tidak valid." }
            ctx.runJournaledMutation(COL_SECURITY_ARCHIVES, docId, "DELETE", archive.title) {
                ctx.db.collection(COL_SECURITY_ARCHIVES).document(docId).delete().await()
            }
            ctx.localEngine?.let { engine ->
                withContext(Dispatchers.IO) { runCatching { engine.dao.deleteSecurityArchiveById(docId) } }
            }
            if (appContext != null && archive.attachmentUrl.isNotBlank()) {
                OriginalPhotoStore.deleteOriginalAssetBestEffort(appContext, archive.attachmentUrl)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- INCIDENT TEMPLATES (ADMIN DEFINED, ALL REGISTERED USERS CAN APPLY) ---

    private val templateComparator = compareBy<IncidentTemplate> { it.sortOrder }
        .thenBy { it.templateName.lowercase() }

    fun observeIncidentTemplates(
        userUid: String,
        accessProfile: UserAccessProfile
    ): Flow<List<IncidentTemplate>> = flow {
        if (userUid.isBlank() || !accessProfile.isRegistered) {
            emit(emptyList())
            return@flow
        }
        val path = COL_INCIDENT_TEMPLATES
        emitAll(
            ctx.db.collection(COL_INCIDENT_TEMPLATES)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseIncidentTemplate(doc) }
                        .sortedWith(templateComparator)
                }
                .catch { error ->
                    ctx.logStreamErrorIfActive(error, userUid, OperationType.LIST, path)
                    throw error
                }
        )
    }.distinctUntilChanged()

    private fun parseIncidentTemplate(doc: DocumentSnapshot): IncidentTemplate? {
        val data = doc.data ?: return null
        return IncidentTemplate(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            templateName = (data["templateName"] as? String).orEmpty(),
            category = (data["category"] as? String).orEmpty(),
            defaultTitle = (data["defaultTitle"] as? String).orEmpty(),
            defaultLocation = (data["defaultLocation"] as? String).orEmpty(),
            defaultStatus = (data["defaultStatus"] as? String) ?: SecurityArchiveStatus.SELESAI.name,
            bodyTemplate = (data["bodyTemplate"] as? String).orEmpty(),
            sortOrder = (data["sortOrder"] as? Number)?.toLong() ?: 0L,
            active = (data["active"] as? Boolean) ?: true,
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    suspend fun createIncidentTemplate(template: IncidentTemplate): Result<Unit> {
        val docId = "tpl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_INCIDENT_TEMPLATES/$docId"
        return try {
            val uid = ctx.requireUserId()
            val cleanName = template.templateName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Nama templet wajib diisi." }
            val cleanBody = template.bodyTemplate.trim().take(6000)
            require(cleanBody.isNotEmpty()) { "Isi format templet laporan wajib diisi." }

            val payload = mapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "templateName" to cleanName,
                "category" to template.category.trim().take(60),
                "defaultTitle" to template.defaultTitle.trim().take(140),
                "defaultLocation" to template.defaultLocation.trim().take(120),
                "defaultStatus" to template.parsedDefaultStatus.name,
                "bodyTemplate" to cleanBody,
                "sortOrder" to template.sortOrder.coerceIn(0L, 1000L),
                "active" to template.active,
                "createdBy" to uid,
                "updatedBy" to ctx.currentEditorLabel(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_INCIDENT_TEMPLATES, docId, "CREATE", cleanName) {
                ctx.db.collection(COL_INCIDENT_TEMPLATES).document(docId).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateIncidentTemplate(template: IncidentTemplate): Result<Unit> {
        val docId = template.id.trim()
        val path = "$COL_INCIDENT_TEMPLATES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID templet tidak valid." }
            val cleanName = template.templateName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Nama templet wajib diisi." }
            val cleanBody = template.bodyTemplate.trim().take(6000)
            require(cleanBody.isNotEmpty()) { "Isi format templet laporan wajib diisi." }

            val payload = mapOf(
                "templateName" to cleanName,
                "category" to template.category.trim().take(60),
                "defaultTitle" to template.defaultTitle.trim().take(140),
                "defaultLocation" to template.defaultLocation.trim().take(120),
                "defaultStatus" to template.parsedDefaultStatus.name,
                "bodyTemplate" to cleanBody,
                "sortOrder" to template.sortOrder.coerceIn(0L, 1000L),
                "active" to template.active,
                "updatedBy" to ctx.currentEditorLabel(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_INCIDENT_TEMPLATES, docId, "UPDATE", cleanName) {
                ctx.db.collection(COL_INCIDENT_TEMPLATES).document(docId).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteIncidentTemplate(templateId: String, templateName: String): Result<Unit> {
        val docId = templateId.trim()
        val path = "$COL_INCIDENT_TEMPLATES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID templet tidak valid." }
            ctx.runJournaledMutation(COL_INCIDENT_TEMPLATES, docId, "DELETE", templateName) {
                ctx.db.collection(COL_INCIDENT_TEMPLATES).document(docId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- DOCUMENT CATEGORIES (SUPER ADMIN ADD/EDIT/DELETE, ALL REGISTERED READ) ---

    private val documentCategoryComparator = compareBy<DocumentCategory> { it.sortOrder }
        .thenBy { it.name.lowercase() }

    fun observeDocumentCategories(
        userUid: String,
        accessProfile: UserAccessProfile
    ): Flow<List<DocumentCategory>> = flow {
        if (userUid.isBlank() || !accessProfile.isRegistered) {
            emit(emptyList())
            return@flow
        }
        val path = COL_DOCUMENT_CATEGORIES
        emitAll(
            ctx.db.collection(COL_DOCUMENT_CATEGORIES)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseDocumentCategory(doc) }
                        .sortedWith(documentCategoryComparator)
                }
                .catch { error ->
                    ctx.logStreamErrorIfActive(error, userUid, OperationType.LIST, path)
                    throw error
                }
        )
    }.distinctUntilChanged()

    private fun parseDocumentCategory(doc: DocumentSnapshot): DocumentCategory? {
        val data = doc.data ?: return null
        return DocumentCategory(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            name = (data["name"] as? String).orEmpty(),
            sortOrder = (data["sortOrder"] as? Number)?.toLong() ?: 0L,
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    suspend fun createDocumentCategory(name: String, sortOrder: Long): Result<Unit> {
        val docId = "cat_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_DOCUMENT_CATEGORIES/$docId"
        return try {
            val uid = ctx.requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nama kategori dokumen wajib diisi." }
            val payload = mapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "name" to cleanName,
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "createdBy" to uid,
                "updatedBy" to ctx.currentEditorLabel(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_DOCUMENT_CATEGORIES, docId, "CREATE", cleanName) {
                ctx.db.collection(COL_DOCUMENT_CATEGORIES).document(docId).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentCategory(categoryId: String, name: String, sortOrder: Long): Result<Unit> {
        val docId = categoryId.trim()
        val path = "$COL_DOCUMENT_CATEGORIES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID kategori tidak valid." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nama kategori dokumen wajib diisi." }
            val payload = mapOf(
                "name" to cleanName,
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "updatedBy" to ctx.currentEditorLabel(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_DOCUMENT_CATEGORIES, docId, "UPDATE", cleanName) {
                ctx.db.collection(COL_DOCUMENT_CATEGORIES).document(docId).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocumentCategory(categoryId: String, categoryName: String): Result<Unit> {
        val docId = categoryId.trim()
        val path = "$COL_DOCUMENT_CATEGORIES/$docId"
        return try {
            ctx.requireUserId()
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID kategori tidak valid." }
            ctx.runJournaledMutation(COL_DOCUMENT_CATEGORIES, docId, "DELETE", categoryName) {
                ctx.db.collection(COL_DOCUMENT_CATEGORIES).document(docId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
