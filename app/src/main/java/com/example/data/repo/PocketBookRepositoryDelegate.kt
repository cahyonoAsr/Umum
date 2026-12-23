package com.example.data.repo

import com.example.data.ContentBlock
import com.example.data.DefaultHospitalSeedData
import com.example.data.DefaultOperationalUnits
import com.example.data.HOSPITAL_CODE_RSMPP
import com.example.data.OperationType
import com.example.data.PocketBookSection
import com.example.data.SatpamRepository.Companion.COL_POCKET_BOOK_SECTIONS
import com.example.data.SectionCategory
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UserAccessProfile
import com.example.data.handleFirestoreError
import com.example.data.local.CachedPocketBookSectionEntity
import com.example.data.local.MemoryL1Cache
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

internal class PocketBookRepositoryDelegate(
    private val ctx: RepoContext
) {
    fun observePocketBookSections(userUid: String, accessProfile: UserAccessProfile): Flow<List<PocketBookSection>> = flow {
        if (userUid.isBlank() || !accessProfile.isRegistered) {
            emit(emptyList())
            return@flow
        }
        val scopeKey = if (accessProfile.hasAllUnitsAccess) UNIT_ALL_ACCESS else accessProfile.assignedUnitId
        var emittedLocal = false

        val l1Cached = MemoryL1Cache.getPocketBook(scopeKey)
        if (l1Cached != null) {
            emit(l1Cached)
            emittedLocal = true
        } else if (ctx.localEngine != null) {
            val l2Cached = withContext(Dispatchers.IO) {
                runCatching {
                    val rows = if (accessProfile.hasAllUnitsAccess) {
                        ctx.localEngine.dao.getAllPocketBookSections()
                    } else {
                        ctx.localEngine.dao.getPocketBookSectionsByUnit(accessProfile.assignedUnitId)
                    }
                    rows.map { it.toDomain() }
                }.getOrDefault(emptyList())
            }
            if (l2Cached.isNotEmpty()) {
                MemoryL1Cache.putPocketBook(scopeKey, l2Cached)
                emit(l2Cached)
                emittedLocal = true
            }
        }

        val path = COL_POCKET_BOOK_SECTIONS
        val query = if (accessProfile.hasAllUnitsAccess) {
            ctx.db.collection(COL_POCKET_BOOK_SECTIONS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
        } else {
            ctx.db.collection(COL_POCKET_BOOK_SECTIONS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .whereEqualTo("unitId", accessProfile.assignedUnitId)
        }
        emitAll(
            query
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parsePocketBookSection(doc) }
                        .sortedWith(
                            compareBy<PocketBookSection> { it.sortOrder }
                                .thenBy { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .onEach { items ->
                    val previous = MemoryL1Cache.getPocketBook(scopeKey)
                    MemoryL1Cache.putPocketBook(scopeKey, items)
                    // Skip redundant SQLite rewrites on reconnects when cloud payload is unchanged
                    if (previous != items) {
                        ctx.localEngine?.let { engine ->
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val entities = items.map { CachedPocketBookSectionEntity.fromDomain(it) }
                                    if (accessProfile.hasAllUnitsAccess) {
                                        engine.dao.replaceAllPocketBookSections(entities)
                                    } else {
                                        engine.dao.replacePocketBookSectionsForUnit(accessProfile.assignedUnitId, entities)
                                    }
                                    engine.metadataStore.recordCloudSync("Buku Saku")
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

    suspend fun backfillLegacySectionUnitIdsIfNeeded() {
        try {
            val email = ctx.auth.currentUser?.email
            if (!ctx.isCurrentUserSuperAdmin(email)) return
            val existing = ctx.db.collection(COL_POCKET_BOOK_SECTIONS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .get()
                .await()
            val missing = existing.documents.filter { doc ->
                doc.getString("unitId").isNullOrBlank()
            }
            if (missing.isEmpty()) return
            val batch = ctx.db.batch()
            val editor = ctx.currentEditorLabel()
            missing.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "unitId" to DefaultOperationalUnits.UNIT_SATPAM,
                        "updatedBy" to editor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking best-effort migration
        }
    }

    private fun parsePocketBookSection(doc: DocumentSnapshot): PocketBookSection? {
        val data = doc.data ?: return null
        val rawBlocks = (data["blocks"] as? List<*>)?.mapNotNull { entry ->
            @Suppress("UNCHECKED_CAST")
            (entry as? Map<String, Any?>)?.let { ContentBlock.fromMap(it) }
        } ?: emptyList()

        return PocketBookSection(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            title = (data["title"] as? String).orEmpty(),
            subtitle = (data["subtitle"] as? String).orEmpty(),
            category = (data["category"] as? String) ?: SectionCategory.LANTAI.name,
            unitId = (data["unitId"] as? String)?.ifBlank { DefaultOperationalUnits.UNIT_SATPAM }
                ?: DefaultOperationalUnits.UNIT_SATPAM,
            sortOrder = (data["sortOrder"] as? Number)?.toLong() ?: 0L,
            blocks = rawBlocks,
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    suspend fun createPocketBookSection(
        title: String,
        subtitle: String,
        category: SectionCategory,
        sortOrder: Long,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
        blocks: List<ContentBlock> = emptyList(),
        customDocId: String? = null
    ): Result<Unit> {
        val docId = customDocId?.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) }
            ?: "sec_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_POCKET_BOOK_SECTIONS/$docId"
        return try {
            val uid = ctx.requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Nama bagian/lantai wajib diisi." }
            val cleanUnitId = unitId.trim().ifBlank { DefaultOperationalUnits.UNIT_SATPAM }.take(128)
            val cleanBlocks = blocks.take(30).map { it.toFirestoreMap() }

            val payload = mapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "title" to cleanTitle,
                "subtitle" to subtitle.trim().take(200),
                "category" to category.name,
                "unitId" to cleanUnitId,
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "blocks" to cleanBlocks,
                "createdBy" to uid,
                "updatedBy" to ctx.currentEditorLabel(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_POCKET_BOOK_SECTIONS, docId, "CREATE", cleanTitle) {
                ctx.db.collection(COL_POCKET_BOOK_SECTIONS).document(docId).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePocketBookSection(
        sectionId: String,
        title: String,
        subtitle: String,
        category: SectionCategory,
        sortOrder: Long,
        blocks: List<ContentBlock>,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM
    ): Result<Unit> {
        val path = "$COL_POCKET_BOOK_SECTIONS/$sectionId"
        return try {
            ctx.requireUserId()
            require(sectionId.isNotBlank()) { "ID bagian tidak valid." }
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Nama bagian/lantai wajib diisi." }
            val cleanUnitId = unitId.trim().ifBlank { DefaultOperationalUnits.UNIT_SATPAM }.take(128)

            val totalMediaChars = blocks.sumOf { it.mediaUrl.length + it.text.length }
            require(totalMediaChars <= 720_000) {
                "Ukuran konten gambar/teks di bagian ini terlalu besar. Gunakan URL gambar atau kurangi jumlah gambar."
            }

            ctx.runJournaledMutation(COL_POCKET_BOOK_SECTIONS, sectionId, "UPDATE", cleanTitle) {
                ctx.db.collection(COL_POCKET_BOOK_SECTIONS)
                    .document(sectionId)
                    .update(
                        mapOf(
                            "title" to cleanTitle,
                            "subtitle" to subtitle.trim().take(200),
                            "category" to category.name,
                            "unitId" to cleanUnitId,
                            "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                            "blocks" to blocks.take(30).map { it.toFirestoreMap() },
                            "updatedBy" to ctx.currentEditorLabel(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePocketBookSection(sectionId: String): Result<Unit> {
        val path = "$COL_POCKET_BOOK_SECTIONS/$sectionId"
        return try {
            ctx.requireUserId()
            require(sectionId.isNotBlank()) { "ID bagian tidak valid." }
            ctx.runJournaledMutation(COL_POCKET_BOOK_SECTIONS, sectionId, "DELETE", sectionId) {
                ctx.db.collection(COL_POCKET_BOOK_SECTIONS).document(sectionId).delete().await()
            }
            ctx.localEngine?.let { engine ->
                withContext(Dispatchers.IO) { runCatching { engine.dao.deletePocketBookSectionById(sectionId) } }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultPocketBookIfEmpty(unitId: String = DefaultOperationalUnits.UNIT_SATPAM): Result<Unit> {
        return try {
            val uid = ctx.requireUserId()
            val editor = ctx.currentEditorLabel()
            val templates = DefaultHospitalSeedData.defaultSectionsForUnit(unitId)
            if (templates.isEmpty()) return Result.success(Unit)

            val existing = ctx.db.collection(COL_POCKET_BOOK_SECTIONS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .get()
                .await()
            val alreadyHasUnitSections = existing.documents.any { doc ->
                val docUnit = (doc.getString("unitId"))?.ifBlank { DefaultOperationalUnits.UNIT_SATPAM }
                    ?: DefaultOperationalUnits.UNIT_SATPAM
                docUnit == unitId
            }
            if (alreadyHasUnitSections) return Result.success(Unit)

            val batch = ctx.db.batch()
            templates.forEach { sec ->
                val ref = ctx.db.collection(COL_POCKET_BOOK_SECTIONS).document(sec.id)
                batch.set(
                    ref,
                    mapOf(
                        "hospitalCode" to HOSPITAL_CODE_RSMPP,
                        "title" to sec.title,
                        "subtitle" to sec.subtitle,
                        "category" to sec.category,
                        "unitId" to sec.unitId,
                        "sortOrder" to sec.sortOrder,
                        "blocks" to sec.blocks.map { it.toFirestoreMap() },
                        "createdBy" to uid,
                        "updatedBy" to editor,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, COL_POCKET_BOOK_SECTIONS)
            Result.failure(e)
        }
    }
}
