package com.example.data.repo

import com.example.data.DefaultHospitalSeedData
import com.example.data.EmergencyContact
import com.example.data.EmergencyContactCategory
import com.example.data.HOSPITAL_CODE_RSMPP
import com.example.data.OperationType
import com.example.data.SatpamRepository.Companion.COL_EMERGENCY_CONTACTS
import com.example.data.handleFirestoreError
import com.example.data.local.CachedEmergencyContactEntity
import com.example.data.local.MemoryL1Cache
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

internal class EmergencyContactRepositoryDelegate(
    private val ctx: RepoContext
) {
    fun observeEmergencyContacts(userUid: String): Flow<List<EmergencyContact>> = flow {
        if (userUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        var emittedLocal = false
        val l1Cached = MemoryL1Cache.getEmergencyContacts(HOSPITAL_CODE_RSMPP)
        if (l1Cached != null) {
            emit(l1Cached)
            emittedLocal = true
        } else if (ctx.localEngine != null) {
            val l2Cached = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.localEngine.dao.getAllEmergencyContacts().map { it.toDomain() }
                }.getOrDefault(emptyList())
            }
            if (l2Cached.isNotEmpty()) {
                MemoryL1Cache.putEmergencyContacts(HOSPITAL_CODE_RSMPP, l2Cached)
                emit(l2Cached)
                emittedLocal = true
            }
        }

        val path = COL_EMERGENCY_CONTACTS
        emitAll(
            ctx.db.collection(COL_EMERGENCY_CONTACTS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseEmergencyContact(doc) }
                        .sortedWith(
                            compareByDescending<EmergencyContact> { it.pinned }
                                .thenBy { it.sortOrder }
                                .thenBy { it.name.lowercase() }
                        )
                }
                .onEach { contacts ->
                    val previous = MemoryL1Cache.getEmergencyContacts(HOSPITAL_CODE_RSMPP)
                    MemoryL1Cache.putEmergencyContacts(HOSPITAL_CODE_RSMPP, contacts)
                    if (previous != contacts) {
                        ctx.localEngine?.let { engine ->
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    engine.dao.replaceAllEmergencyContacts(
                                        contacts.map { CachedEmergencyContactEntity.fromDomain(it) }
                                    )
                                    engine.metadataStore.recordCloudSync("Kontak Penting")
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

    private fun parseEmergencyContact(doc: DocumentSnapshot): EmergencyContact? {
        val data = doc.data ?: return null
        return EmergencyContact(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            name = (data["name"] as? String).orEmpty(),
            phoneNumber = (data["phoneNumber"] as? String).orEmpty(),
            alternatePhone = (data["alternatePhone"] as? String).orEmpty(),
            category = (data["category"] as? String) ?: EmergencyContactCategory.LAINNYA.name,
            unitOrAgency = (data["unitOrAgency"] as? String).orEmpty(),
            addressOrLocation = (data["addressOrLocation"] as? String).orEmpty(),
            notes = (data["notes"] as? String).orEmpty(),
            pinned = (data["pinned"] as? Boolean) ?: false,
            sortOrder = (data["sortOrder"] as? Number)?.toLong() ?: 0L,
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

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
    ): Result<Unit> {
        val docId = customDocId?.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) }
            ?: "contact_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_EMERGENCY_CONTACTS/$docId"
        return try {
            val uid = ctx.requireUserId()
            val cleanName = name.trim().take(80)
            val cleanPhone = phoneNumber.trim().take(40)
            require(cleanName.isNotEmpty()) { "Nama kontak wajib diisi." }
            require(cleanPhone.isNotEmpty()) { "Nomor telepon wajib diisi." }

            val payload = mapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "name" to cleanName,
                "phoneNumber" to cleanPhone,
                "alternatePhone" to alternatePhone.trim().take(40),
                "category" to category.name,
                "unitOrAgency" to unitOrAgency.trim().take(80),
                "addressOrLocation" to addressOrLocation.trim().take(160),
                "notes" to notes.trim().take(300),
                "pinned" to pinned,
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "createdBy" to uid,
                "updatedBy" to ctx.currentEditorLabel().take(128).ifBlank { uid },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_EMERGENCY_CONTACTS, docId, "CREATE", cleanName) {
                ctx.db.collection(COL_EMERGENCY_CONTACTS).document(docId).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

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
    ): Result<Unit> {
        val path = "$COL_EMERGENCY_CONTACTS/$contactId"
        return try {
            val uid = ctx.requireUserId()
            require(contactId.isNotBlank()) { "ID kontak tidak valid." }
            val cleanName = name.trim().take(80)
            val cleanPhone = phoneNumber.trim().take(40)
            require(cleanName.isNotEmpty()) { "Nama kontak wajib diisi." }
            require(cleanPhone.isNotEmpty()) { "Nomor telepon wajib diisi." }

            ctx.runJournaledMutation(COL_EMERGENCY_CONTACTS, contactId, "UPDATE", cleanName) {
                ctx.db.collection(COL_EMERGENCY_CONTACTS)
                    .document(contactId)
                    .update(
                        mapOf(
                            "name" to cleanName,
                            "phoneNumber" to cleanPhone,
                            "alternatePhone" to alternatePhone.trim().take(40),
                            "category" to category.name,
                            "unitOrAgency" to unitOrAgency.trim().take(80),
                            "addressOrLocation" to addressOrLocation.trim().take(160),
                            "notes" to notes.trim().take(300),
                            "pinned" to pinned,
                            "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                            "updatedBy" to ctx.currentEditorLabel().take(128).ifBlank { uid },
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

    suspend fun deleteEmergencyContact(contactId: String): Result<Unit> {
        val path = "$COL_EMERGENCY_CONTACTS/$contactId"
        return try {
            ctx.requireUserId()
            require(contactId.isNotBlank()) { "ID kontak tidak valid." }
            ctx.runJournaledMutation(COL_EMERGENCY_CONTACTS, contactId, "DELETE", contactId) {
                ctx.db.collection(COL_EMERGENCY_CONTACTS).document(contactId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultEmergencyContactsIfEmpty(): Result<Unit> {
        return try {
            val uid = ctx.requireUserId()
            val editor = ctx.currentEditorLabel().take(128).ifBlank { uid }
            val existing = ctx.db.collection(COL_EMERGENCY_CONTACTS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) return Result.success(Unit)

            val batch = ctx.db.batch()
            DefaultHospitalSeedData.defaultEmergencyContacts().forEach { contact ->
                val ref = ctx.db.collection(COL_EMERGENCY_CONTACTS).document(contact.id)
                batch.set(
                    ref,
                    mapOf(
                        "hospitalCode" to HOSPITAL_CODE_RSMPP,
                        "name" to contact.name.take(80),
                        "phoneNumber" to contact.phoneNumber.take(40),
                        "alternatePhone" to contact.alternatePhone.take(40),
                        "category" to contact.parsedCategory.name,
                        "unitOrAgency" to contact.unitOrAgency.take(80),
                        "addressOrLocation" to contact.addressOrLocation.take(160),
                        "notes" to contact.notes.take(300),
                        "pinned" to contact.pinned,
                        "sortOrder" to contact.sortOrder.coerceIn(0L, 1000L),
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
            handleFirestoreError(e, OperationType.CREATE, COL_EMERGENCY_CONTACTS)
            Result.failure(e)
        }
    }
}
