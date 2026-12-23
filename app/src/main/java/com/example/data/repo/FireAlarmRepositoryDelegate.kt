package com.example.data.repo

import com.example.data.DefaultHospitalSeedData
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import com.example.data.HOSPITAL_CODE_RSMPP
import com.example.data.OperationType
import com.example.data.SatpamRepository.Companion.COL_FIRE_ALARM_FLOORS
import com.example.data.handleFirestoreError
import com.example.data.local.CachedFireAlarmFloorEntity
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

internal class FireAlarmRepositoryDelegate(
    private val ctx: RepoContext
) {
    fun observeFireAlarmFloors(userUid: String): Flow<List<FireAlarmFloor>> = flow {
        if (userUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        var emittedLocal = false
        val l1Cached = MemoryL1Cache.getFireAlarmFloors(HOSPITAL_CODE_RSMPP)
        if (l1Cached != null) {
            emit(l1Cached)
            emittedLocal = true
        } else if (ctx.localEngine != null) {
            val l2Cached = withContext(Dispatchers.IO) {
                runCatching { ctx.localEngine.dao.getAllFireAlarmFloors().map { it.toDomain() } }.getOrDefault(emptyList())
            }
            if (l2Cached.isNotEmpty()) {
                MemoryL1Cache.putFireAlarmFloors(HOSPITAL_CODE_RSMPP, l2Cached)
                emit(l2Cached)
                emittedLocal = true
            }
        }

        val path = COL_FIRE_ALARM_FLOORS
        emitAll(
            ctx.db.collection(COL_FIRE_ALARM_FLOORS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseFireAlarmFloor(doc) }
                        .sortedWith(
                            compareBy<FireAlarmFloor> { it.floorNumber }
                                .thenBy { it.floorName }
                        )
                }
                .onEach { floors ->
                    val previous = MemoryL1Cache.getFireAlarmFloors(HOSPITAL_CODE_RSMPP)
                    MemoryL1Cache.putFireAlarmFloors(HOSPITAL_CODE_RSMPP, floors)
                    if (previous != floors) {
                        ctx.localEngine?.let { engine ->
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    engine.dao.replaceAllFireAlarmFloors(
                                        floors.map { CachedFireAlarmFloorEntity.fromDomain(it) }
                                    )
                                    engine.metadataStore.recordCloudSync("Fire Alarm")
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

    private fun parseFireAlarmFloor(doc: DocumentSnapshot): FireAlarmFloor? {
        val data = doc.data ?: return null
        val rawZones = (data["zones"] as? List<*>)?.mapNotNull { entry ->
            @Suppress("UNCHECKED_CAST")
            (entry as? Map<String, Any?>)?.let { FireAlarmZone.fromMap(it) }
        }?.sortedBy { it.zoneNumber } ?: emptyList()

        return FireAlarmFloor(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            floorNumber = (data["floorNumber"] as? Number)?.toLong() ?: 1L,
            floorName = (data["floorName"] as? String).orEmpty(),
            description = (data["description"] as? String).orEmpty(),
            zones = rawZones,
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    suspend fun createFireAlarmFloor(
        floorNumber: Long,
        floorName: String,
        description: String,
        zones: List<FireAlarmZone>,
        customDocId: String? = null
    ): Result<Unit> {
        val docId = customDocId?.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) }
            ?: "floor_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_FIRE_ALARM_FLOORS/$docId"
        return try {
            val uid = ctx.requireUserId()
            val cleanName = floorName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nama lantai wajib diisi." }
            val payload = mapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "floorNumber" to floorNumber.coerceIn(-5L, 100L),
                "floorName" to cleanName,
                "description" to description.trim().take(200),
                "zones" to zones.sortedBy { it.zoneNumber }.take(50).map { it.toFirestoreMap() },
                "createdBy" to uid,
                "updatedBy" to ctx.currentEditorLabel(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.runJournaledMutation(COL_FIRE_ALARM_FLOORS, docId, "CREATE", cleanName) {
                ctx.db.collection(COL_FIRE_ALARM_FLOORS).document(docId).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFireAlarmFloor(
        floorId: String,
        floorNumber: Long,
        floorName: String,
        description: String,
        zones: List<FireAlarmZone>
    ): Result<Unit> {
        val path = "$COL_FIRE_ALARM_FLOORS/$floorId"
        return try {
            ctx.requireUserId()
            require(floorId.isNotBlank()) { "ID lantai tidak valid." }
            val cleanName = floorName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nama lantai wajib diisi." }

            ctx.runJournaledMutation(COL_FIRE_ALARM_FLOORS, floorId, "UPDATE", cleanName) {
                ctx.db.collection(COL_FIRE_ALARM_FLOORS)
                    .document(floorId)
                    .update(
                        mapOf(
                            "floorNumber" to floorNumber.coerceIn(-5L, 100L),
                            "floorName" to cleanName,
                            "description" to description.trim().take(200),
                            "zones" to zones.sortedBy { it.zoneNumber }.take(50).map { it.toFirestoreMap() },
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

    suspend fun deleteFireAlarmFloor(floorId: String): Result<Unit> {
        val path = "$COL_FIRE_ALARM_FLOORS/$floorId"
        return try {
            ctx.requireUserId()
            require(floorId.isNotBlank()) { "ID lantai tidak valid." }
            ctx.runJournaledMutation(COL_FIRE_ALARM_FLOORS, floorId, "DELETE", floorId) {
                ctx.db.collection(COL_FIRE_ALARM_FLOORS).document(floorId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultFireAlarmIfEmpty(): Result<Unit> {
        return try {
            val uid = ctx.requireUserId()
            val editor = ctx.currentEditorLabel()
            val existing = ctx.db.collection(COL_FIRE_ALARM_FLOORS)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) return Result.success(Unit)

            val batch = ctx.db.batch()
            DefaultHospitalSeedData.defaultFireAlarmFloors().forEach { floor ->
                val ref = ctx.db.collection(COL_FIRE_ALARM_FLOORS).document(floor.id)
                batch.set(
                    ref,
                    mapOf(
                        "hospitalCode" to HOSPITAL_CODE_RSMPP,
                        "floorNumber" to floor.floorNumber,
                        "floorName" to floor.floorName,
                        "description" to floor.description,
                        "zones" to floor.zones.map { it.toFirestoreMap() },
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
            handleFirestoreError(e, OperationType.CREATE, COL_FIRE_ALARM_FLOORS)
            Result.failure(e)
        }
    }
}
