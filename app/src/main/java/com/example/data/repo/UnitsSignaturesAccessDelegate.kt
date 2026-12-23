package com.example.data.repo

import com.example.data.ApprovalSignature
import com.example.data.ApprovalStatus
import com.example.data.AuthorizedController
import com.example.data.DefaultApprovalSlots
import com.example.data.DefaultOperationalUnits
import com.example.data.HOSPITAL_CODE_RSMPP
import com.example.data.OperationType
import com.example.data.OperationalUnit
import com.example.data.RegistrationRequest
import com.example.data.RegistrationRequestStatus
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.SatpamRepository.Companion.COL_APPROVAL_SIGNATURES
import com.example.data.SatpamRepository.Companion.COL_AUTHORIZED_CONTROLLERS
import com.example.data.SatpamRepository.Companion.COL_OPERATIONAL_UNITS
import com.example.data.SatpamRepository.Companion.COL_REGISTRATION_REQUESTS
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UserAccessProfile
import com.example.data.UserAccessRole
import com.example.data.handleFirestoreError
import com.example.data.local.CachedAccessProfileEntity
import com.example.data.local.CachedApprovalSignatureEntity
import com.example.data.local.CachedOperationalUnitEntity
import com.example.data.local.MemoryL1Cache
import com.example.data.normalizeEmailToKey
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

internal class UnitsSignaturesAccessDelegate(
    private val ctx: RepoContext
) {
    // --- ACCESS ROLE & AUTHORIZED CONTROLLERS ---

    fun observeUserAccessProfile(userUid: String, userEmail: String?): Flow<UserAccessProfile> = flow {
        if (userUid.isBlank()) {
            emit(UserAccessProfile(role = UserAccessRole.VIEWER, isRegistered = false, isLoaded = true))
            return@flow
        }
        val normalizedEmail = userEmail?.trim()?.lowercase().orEmpty()
        if (normalizedEmail == SUPER_ADMIN_EMAIL) {
            val adminProfile = UserAccessProfile(
                role = UserAccessRole.SUPER_ADMIN,
                isRegistered = true,
                assignedUnitId = UNIT_ALL_ACCESS,
                isLoaded = true
            )
            MemoryL1Cache.putAccessProfile(userUid, adminProfile)
            emit(adminProfile)
            return@flow
        }
        if (normalizedEmail.isBlank()) {
            emit(UserAccessProfile(role = UserAccessRole.VIEWER, isRegistered = false, isLoaded = true))
            return@flow
        }
        val emailKey = normalizeEmailToKey(normalizedEmail)
        if (emailKey.isBlank()) {
            emit(UserAccessProfile(role = UserAccessRole.VIEWER, isRegistered = false, isLoaded = true))
            return@flow
        }

        var hasCachedProfile = false
        val l1Profile = MemoryL1Cache.getAccessProfile(userUid)
        if (l1Profile != null) {
            emit(l1Profile)
            hasCachedProfile = true
        } else if (ctx.localEngine != null) {
            val l2Profile = withContext(Dispatchers.IO) {
                runCatching { ctx.localEngine.dao.getAccessProfile(userUid)?.toDomain() }.getOrNull()
            }
            if (l2Profile != null) {
                MemoryL1Cache.putAccessProfile(userUid, l2Profile)
                emit(l2Profile)
                hasCachedProfile = true
            }
        }

        val path = "$COL_AUTHORIZED_CONTROLLERS/$emailKey"
        emitAll(
            ctx.db.collection(COL_AUTHORIZED_CONTROLLERS)
                .document(emailKey)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        UserAccessProfile(
                            role = UserAccessRole.VIEWER,
                            isRegistered = false,
                            assignedUnitId = "",
                            isLoaded = true
                        )
                    } else {
                        val canEdit = snapshot.getBoolean("canEdit") == true
                        val rawUnitId = snapshot.getString("unitId")?.trim().orEmpty()
                        val resolvedUnitId = rawUnitId.ifBlank {
                            if (canEdit) UNIT_ALL_ACCESS else DefaultOperationalUnits.UNIT_SATPAM
                        }
                        UserAccessProfile(
                            role = if (canEdit) UserAccessRole.AUTHORIZED_CONTROLLER else UserAccessRole.VIEWER,
                            isRegistered = true,
                            assignedUnitId = resolvedUnitId,
                            isLoaded = true
                        )
                    }
                }
                .onEach { profile ->
                    val previous = MemoryL1Cache.getAccessProfile(userUid)
                    MemoryL1Cache.putAccessProfile(userUid, profile)
                    if (previous != profile) {
                        ctx.localEngine?.let { engine ->
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    engine.dao.upsertAccessProfile(
                                        CachedAccessProfileEntity.fromDomain(userUid, normalizedEmail, profile)
                                    )
                                }
                            }
                        }
                    }
                }
                .catch { error ->
                    ctx.logStreamErrorIfActive(error, userUid, OperationType.GET, path)
                    if (!hasCachedProfile) {
                        emit(UserAccessProfile(role = UserAccessRole.VIEWER, isRegistered = false, isLoaded = true))
                    }
                }
        )
    }.distinctUntilChanged()

    fun observeAuthorizedControllers(userUid: String, userEmail: String?): Flow<List<AuthorizedController>> {
        if (userUid.isBlank() || !ctx.isCurrentUserSuperAdmin(userEmail)) {
            return flowOf(emptyList())
        }
        val path = COL_AUTHORIZED_CONTROLLERS
        return ctx.db.collection(COL_AUTHORIZED_CONTROLLERS)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val canEdit = (data["canEdit"] as? Boolean) ?: false
                    val rawUnit = (data["unitId"] as? String)?.trim().orEmpty()
                    AuthorizedController(
                        id = doc.id,
                        email = (data["email"] as? String).orEmpty(),
                        displayName = (data["displayName"] as? String).orEmpty(),
                        canEdit = canEdit,
                        unitId = rawUnit.ifBlank {
                            if (canEdit) UNIT_ALL_ACCESS else DefaultOperationalUnits.UNIT_SATPAM
                        },
                        grantedBy = (data["grantedBy"] as? String) ?: SUPER_ADMIN_EMAIL,
                        createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                        updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                ctx.logStreamErrorIfActive(error, userUid, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun grantControllerAccess(
        emailRaw: String,
        displayNameRaw: String,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
        canEdit: Boolean = false
    ): Result<Unit> {
        val cleanEmail = emailRaw.trim().lowercase()
        val cleanName = displayNameRaw.trim().ifBlank { cleanEmail.substringBefore("@") }.take(80)
        val cleanUnitId = unitId.trim().ifBlank { DefaultOperationalUnits.UNIT_SATPAM }.take(128)
        val emailKey = normalizeEmailToKey(cleanEmail)
        val path = "$COL_AUTHORIZED_CONTROLLERS/$emailKey"

        return try {
            ctx.requireUserId()
            require(cleanEmail.contains("@") && cleanEmail.length in 5..120) {
                "Format alamat email Google tidak valid."
            }
            require(cleanEmail != SUPER_ADMIN_EMAIL) {
                "Akun $SUPER_ADMIN_EMAIL sudah merupakan Admin Utama (akses semua unit)."
            }
            require(emailKey.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                "Format email tidak valid."
            }

            val docRef = ctx.db.collection(COL_AUTHORIZED_CONTROLLERS).document(emailKey)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "canEdit" to canEdit,
                        "unitId" to cleanUnitId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "canEdit" to canEdit,
                        "unitId" to cleanUnitId,
                        "grantedBy" to SUPER_ADMIN_EMAIL,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateControllerUnit(emailKey: String, unitId: String): Result<Unit> {
        val path = "$COL_AUTHORIZED_CONTROLLERS/$emailKey"
        return try {
            ctx.requireUserId()
            require(emailKey.isNotBlank()) { "ID akun tidak boleh kosong." }
            val cleanUnitId = unitId.trim().ifBlank { DefaultOperationalUnits.UNIT_SATPAM }.take(128)
            ctx.db.collection(COL_AUTHORIZED_CONTROLLERS)
                .document(emailKey)
                .update(
                    mapOf(
                        "unitId" to cleanUnitId,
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

    suspend fun setControllerCanEdit(emailKey: String, canEdit: Boolean): Result<Unit> {
        val path = "$COL_AUTHORIZED_CONTROLLERS/$emailKey"
        return try {
            ctx.requireUserId()
            require(emailKey.isNotBlank()) { "ID akun tidak boleh kosong." }
            ctx.db.collection(COL_AUTHORIZED_CONTROLLERS)
                .document(emailKey)
                .update(
                    mapOf(
                        "canEdit" to canEdit,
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

    suspend fun revokeControllerAccess(emailKey: String): Result<Unit> {
        val path = "$COL_AUTHORIZED_CONTROLLERS/$emailKey"
        return try {
            ctx.requireUserId()
            require(emailKey.isNotBlank()) { "ID akun tidak boleh kosong." }
            ctx.db.collection(COL_AUTHORIZED_CONTROLLERS)
                .document(emailKey)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SELF-REGISTRATION QUEUE (UNREGISTERED GOOGLE ACCOUNTS -> ADMIN CONFIRMATION) ---

    fun observeOwnRegistrationRequest(userUid: String, userEmail: String?): Flow<RegistrationRequest?> {
        val cleanEmail = userEmail?.trim()?.lowercase().orEmpty()
        if (userUid.isBlank() || cleanEmail.isBlank() || cleanEmail == SUPER_ADMIN_EMAIL) {
            return flowOf(null)
        }
        val emailKey = normalizeEmailToKey(cleanEmail)
        if (emailKey.isBlank()) return flowOf(null)
        val path = "$COL_REGISTRATION_REQUESTS/$emailKey"
        return ctx.db.collection(COL_REGISTRATION_REQUESTS)
            .document(emailKey)
            .snapshots()
            .map { doc ->
                if (!doc.exists()) null else parseRegistrationRequest(doc)
            }
            .catch { error ->
                ctx.logStreamErrorIfActive(error, userUid, OperationType.GET, path)
                throw error
            }
    }

    fun observeAllRegistrationRequests(userUid: String, userEmail: String?): Flow<List<RegistrationRequest>> {
        if (userUid.isBlank() || !ctx.isCurrentUserSuperAdmin(userEmail)) {
            return flowOf(emptyList())
        }
        val path = COL_REGISTRATION_REQUESTS
        return ctx.db.collection(COL_REGISTRATION_REQUESTS)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc -> parseRegistrationRequest(doc) }
                    .sortedWith(
                        compareBy<RegistrationRequest> {
                            when (it.parsedStatus) {
                                RegistrationRequestStatus.PENDING -> 0
                                RegistrationRequestStatus.REJECTED -> 1
                                RegistrationRequestStatus.APPROVED -> 2
                            }
                        }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .catch { error ->
                ctx.logStreamErrorIfActive(error, userUid, OperationType.LIST, path)
                throw error
            }
    }

    private fun parseRegistrationRequest(doc: DocumentSnapshot): RegistrationRequest? {
        val data = doc.data ?: return null
        return RegistrationRequest(
            id = doc.id,
            uid = (data["uid"] as? String).orEmpty(),
            email = (data["email"] as? String).orEmpty(),
            fullName = (data["fullName"] as? String).orEmpty(),
            jobTitle = (data["jobTitle"] as? String).orEmpty(),
            requestedUnitId = (data["requestedUnitId"] as? String) ?: DefaultOperationalUnits.UNIT_SATPAM,
            requestedUnitName = (data["requestedUnitName"] as? String) ?: "SATPAM",
            status = (data["status"] as? String) ?: RegistrationRequestStatus.PENDING.name,
            reviewedBy = (data["reviewedBy"] as? String).orEmpty(),
            reviewNote = (data["reviewNote"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    suspend fun submitRegistrationRequest(
        userEmail: String,
        fullName: String,
        jobTitle: String,
        requestedUnitId: String,
        requestedUnitName: String
    ): Result<Unit> {
        val cleanEmail = userEmail.trim().lowercase()
        val emailKey = normalizeEmailToKey(cleanEmail)
        val path = "$COL_REGISTRATION_REQUESTS/$emailKey"
        return try {
            val uid = ctx.requireUserId()
            require(cleanEmail.contains("@") && cleanEmail.length in 5..120) {
                "Email Google tidak valid."
            }
            require(emailKey.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                "Format kunci email tidak valid."
            }
            val cleanName = fullName.trim().take(80)
            val cleanJob = jobTitle.trim().take(60)
            val cleanUnitId = requestedUnitId.trim().ifBlank { DefaultOperationalUnits.UNIT_SATPAM }.take(128)
            val cleanUnitName = requestedUnitName.trim().ifBlank { "SATPAM" }.take(60)
            require(cleanName.length >= 2) { "Nama lengkap wajib diisi (minimal 2 karakter)." }
            require(cleanJob.length >= 2) { "Jabatan wajib diisi (minimal 2 karakter)." }

            val docRef = ctx.db.collection(COL_REGISTRATION_REQUESTS).document(emailKey)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "jobTitle" to cleanJob,
                        "requestedUnitId" to cleanUnitId,
                        "requestedUnitName" to cleanUnitName,
                        "status" to RegistrationRequestStatus.PENDING.name,
                        "reviewedBy" to "",
                        "reviewNote" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "uid" to uid,
                        "email" to cleanEmail,
                        "fullName" to cleanName,
                        "jobTitle" to cleanJob,
                        "requestedUnitId" to cleanUnitId,
                        "requestedUnitName" to cleanUnitName,
                        "status" to RegistrationRequestStatus.PENDING.name,
                        "reviewedBy" to "",
                        "reviewNote" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun approveRegistrationRequest(
        request: RegistrationRequest,
        finalUnitId: String,
        finalUnitName: String,
        canEdit: Boolean
    ): Result<Unit> {
        val cleanEmail = request.email.trim().lowercase()
        val emailKey = request.id.ifBlank { normalizeEmailToKey(cleanEmail) }
        val path = "$COL_REGISTRATION_REQUESTS/$emailKey"
        return try {
            ctx.requireUserId()
            require(emailKey.isNotBlank() && cleanEmail.contains("@")) {
                "Data pendaftaran tidak valid."
            }
            require(cleanEmail != SUPER_ADMIN_EMAIL) {
                "Akun $SUPER_ADMIN_EMAIL sudah merupakan Admin Utama."
            }
            val cleanUnitId = finalUnitId.trim().ifBlank { DefaultOperationalUnits.UNIT_SATPAM }.take(128)
            val cleanUnitName = finalUnitName.trim().ifBlank { "SATPAM" }.take(60)
            val formattedDisplayName = if (request.jobTitle.isNotBlank()) {
                "${request.fullName.trim()} — ${request.jobTitle.trim()}"
            } else {
                request.fullName.trim()
            }.ifBlank { cleanEmail.substringBefore("@") }.take(80)

            val grantRef = ctx.db.collection(COL_AUTHORIZED_CONTROLLERS).document(emailKey)
            val reqRef = ctx.db.collection(COL_REGISTRATION_REQUESTS).document(emailKey)
            val existingGrant = grantRef.get().await()

            val batch = ctx.db.batch()
            if (existingGrant.exists()) {
                batch.update(
                    grantRef,
                    mapOf(
                        "displayName" to formattedDisplayName,
                        "canEdit" to canEdit,
                        "unitId" to cleanUnitId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    grantRef,
                    mapOf(
                        "email" to cleanEmail,
                        "displayName" to formattedDisplayName,
                        "canEdit" to canEdit,
                        "unitId" to cleanUnitId,
                        "grantedBy" to SUPER_ADMIN_EMAIL,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                reqRef,
                mapOf(
                    "requestedUnitId" to cleanUnitId,
                    "requestedUnitName" to cleanUnitName,
                    "status" to RegistrationRequestStatus.APPROVED.name,
                    "reviewedBy" to SUPER_ADMIN_EMAIL,
                    "reviewNote" to "Dikonfirmasi oleh Admin Utama",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectRegistrationRequest(emailKey: String, reason: String): Result<Unit> {
        val path = "$COL_REGISTRATION_REQUESTS/$emailKey"
        return try {
            ctx.requireUserId()
            require(emailKey.isNotBlank()) { "ID permohonan tidak boleh kosong." }
            val cleanNote = reason.trim().ifBlank { "Pendaftaran ditolak oleh Admin. Periksa kembali data Anda." }.take(250)
            ctx.db.collection(COL_REGISTRATION_REQUESTS)
                .document(emailKey)
                .update(
                    mapOf(
                        "status" to RegistrationRequestStatus.REJECTED.name,
                        "reviewedBy" to SUPER_ADMIN_EMAIL,
                        "reviewNote" to cleanNote,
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

    // --- TTD PENGESAHAN STRUKTUR ---

    fun observeApprovalSignatures(userUid: String): Flow<List<ApprovalSignature>> = flow {
        if (userUid.isBlank()) {
            emit(DefaultApprovalSlots.defaults())
            return@flow
        }
        var emittedLocal = false
        val l1Cached = MemoryL1Cache.getApprovalSignatures(HOSPITAL_CODE_RSMPP)
        if (l1Cached != null) {
            emit(l1Cached)
            emittedLocal = true
        } else if (ctx.localEngine != null) {
            val l2Cached = withContext(Dispatchers.IO) {
                runCatching { ctx.localEngine.dao.getAllApprovalSignatures().map { it.toDomain() } }.getOrDefault(emptyList())
            }
            if (l2Cached.isNotEmpty()) {
                MemoryL1Cache.putApprovalSignatures(HOSPITAL_CODE_RSMPP, l2Cached)
                emit(l2Cached)
                emittedLocal = true
            }
        }

        val path = COL_APPROVAL_SIGNATURES
        emitAll(
            ctx.db.collection(COL_APPROVAL_SIGNATURES)
                .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                .snapshots()
                .map { snapshot ->
                    val remoteById = snapshot.documents.mapNotNull { doc ->
                        parseApprovalSignature(doc)
                    }.associateBy { it.id }

                    val mergedDefaults = DefaultApprovalSlots.defaults().map { defaultSlot ->
                        remoteById[defaultSlot.id] ?: defaultSlot
                    }
                    val extras = remoteById.values.filter { remote ->
                        DefaultApprovalSlots.defaults().none { it.id == remote.id }
                    }
                    (mergedDefaults + extras).sortedBy { it.rank }
                }
                .onEach { signatures ->
                    val previous = MemoryL1Cache.getApprovalSignatures(HOSPITAL_CODE_RSMPP)
                    MemoryL1Cache.putApprovalSignatures(HOSPITAL_CODE_RSMPP, signatures)
                    if (previous != signatures) {
                        ctx.localEngine?.let { engine ->
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    engine.dao.replaceAllApprovalSignatures(
                                        signatures.map { CachedApprovalSignatureEntity.fromDomain(it) }
                                    )
                                    engine.metadataStore.recordCloudSync("TTD Pengesahan")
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

    private fun parseApprovalSignature(doc: DocumentSnapshot): ApprovalSignature? {
        val data = doc.data ?: return null
        return ApprovalSignature(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            rank = (data["rank"] as? Number)?.toLong() ?: 1L,
            roleTitle = (data["roleTitle"] as? String).orEmpty(),
            signerName = (data["signerName"] as? String).orEmpty(),
            nipOrTitle = (data["nipOrTitle"] as? String).orEmpty(),
            signatureDataUrl = (data["signatureDataUrl"] as? String).orEmpty(),
            signedDate = (data["signedDate"] as? String).orEmpty(),
            status = (data["status"] as? String) ?: ApprovalStatus.MENUNGGU.name,
            notes = (data["notes"] as? String).orEmpty(),
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    suspend fun saveApprovalSignature(signature: ApprovalSignature): Result<Unit> {
        val slotId = signature.id.trim()
        val path = "$COL_APPROVAL_SIGNATURES/$slotId"
        return try {
            val uid = ctx.requireUserId()
            require(slotId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID slot TTD tidak valid." }
            val cleanRole = signature.roleTitle.trim().take(60)
            require(cleanRole.isNotEmpty()) { "Jabatan penandatangan wajib diisi." }
            val cleanSigUrl = signature.signatureDataUrl.trim().take(240_000)
            val resolvedStatus = if (cleanSigUrl.isNotBlank()) {
                ApprovalStatus.DISAHKAN.name
            } else {
                signature.parsedStatus.name
            }

            ctx.runJournaledMutation(COL_APPROVAL_SIGNATURES, slotId, "WRITE", cleanRole) {
                val docRef = ctx.db.collection(COL_APPROVAL_SIGNATURES).document(slotId)
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(
                        mapOf(
                            "roleTitle" to cleanRole,
                            "signerName" to signature.signerName.trim().take(100),
                            "nipOrTitle" to signature.nipOrTitle.trim().take(120),
                            "signatureDataUrl" to cleanSigUrl,
                            "signedDate" to signature.signedDate.trim().take(60),
                            "status" to resolvedStatus,
                            "notes" to signature.notes.trim().take(250),
                            "updatedBy" to ctx.currentEditorLabel(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "hospitalCode" to HOSPITAL_CODE_RSMPP,
                            "rank" to signature.rank.coerceIn(1L, 10L),
                            "roleTitle" to cleanRole,
                            "signerName" to signature.signerName.trim().take(100),
                            "nipOrTitle" to signature.nipOrTitle.trim().take(120),
                            "signatureDataUrl" to cleanSigUrl,
                            "signedDate" to signature.signedDate.trim().take(60),
                            "status" to resolvedStatus,
                            "notes" to signature.notes.trim().take(250),
                            "createdBy" to uid,
                            "updatedBy" to ctx.currentEditorLabel(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearApprovalSignature(signature: ApprovalSignature): Result<Unit> {
        return saveApprovalSignature(
            signature.copy(
                signatureDataUrl = "",
                signedDate = "",
                status = ApprovalStatus.MENUNGGU.name
            )
        )
    }

    // --- OPERATIONAL UNITS ---

    fun observeOperationalUnits(userUid: String, accessProfile: UserAccessProfile): Flow<List<OperationalUnit>> = flow {
        if (userUid.isBlank() || !accessProfile.isRegistered) {
            emit(emptyList())
            return@flow
        }
        val scopeKey = if (accessProfile.hasAllUnitsAccess) UNIT_ALL_ACCESS else accessProfile.assignedUnitId
        var emittedLocal = false

        val l1Cached = MemoryL1Cache.getOperationalUnits(scopeKey)
        if (l1Cached != null) {
            emit(l1Cached)
            emittedLocal = true
        } else if (ctx.localEngine != null) {
            val l2Cached = withContext(Dispatchers.IO) {
                runCatching {
                    if (accessProfile.hasAllUnitsAccess) {
                        ctx.localEngine.dao.getAllOperationalUnits().map { it.toDomain() }
                    } else {
                        listOfNotNull(ctx.localEngine.dao.getOperationalUnitById(accessProfile.assignedUnitId)?.toDomain())
                    }
                }.getOrDefault(emptyList())
            }
            if (l2Cached.isNotEmpty()) {
                MemoryL1Cache.putOperationalUnits(scopeKey, l2Cached)
                emit(l2Cached)
                emittedLocal = true
            }
        }

        if (accessProfile.hasAllUnitsAccess) {
            val path = COL_OPERATIONAL_UNITS
            emitAll(
                ctx.db.collection(COL_OPERATIONAL_UNITS)
                    .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.isEmpty) {
                            DefaultOperationalUnits.defaults()
                        } else {
                            snapshot.documents.mapNotNull { doc -> parseOperationalUnit(doc) }
                                .sortedWith(
                                    compareBy<OperationalUnit> { it.sortOrder }
                                        .thenBy { it.name.lowercase() }
                                )
                        }
                    }
                    .onEach { units ->
                        val previous = MemoryL1Cache.getOperationalUnits(scopeKey)
                        MemoryL1Cache.putOperationalUnits(scopeKey, units)
                        if (previous != units) {
                            ctx.localEngine?.let { engine ->
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        engine.dao.replaceAllOperationalUnits(
                                            units.map { CachedOperationalUnitEntity.fromDomain(it) }
                                        )
                                        engine.metadataStore.recordCloudSync("Unit Operasional")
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
        } else {
            val targetUnitId = accessProfile.assignedUnitId.trim()
            if (targetUnitId.isBlank()) {
                emit(emptyList())
                return@flow
            }
            val path = "$COL_OPERATIONAL_UNITS/$targetUnitId"
            emitAll(
                ctx.db.collection(COL_OPERATIONAL_UNITS)
                    .document(targetUnitId)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            listOfNotNull(parseOperationalUnit(snapshot))
                        } else {
                            DefaultOperationalUnits.defaults().filter { it.id == targetUnitId }
                        }
                    }
                    .onEach { units ->
                        val previous = MemoryL1Cache.getOperationalUnits(scopeKey)
                        MemoryL1Cache.putOperationalUnits(scopeKey, units)
                        if (previous != units) {
                            ctx.localEngine?.let { engine ->
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        engine.dao.upsertOperationalUnits(
                                            units.map { CachedOperationalUnitEntity.fromDomain(it) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    .catch { error ->
                        ctx.logStreamErrorIfActive(error, userUid, OperationType.GET, path)
                        if (!emittedLocal) throw error
                    }
            )
        }
    }.distinctUntilChanged()

    private fun parseOperationalUnit(doc: DocumentSnapshot): OperationalUnit? {
        val data = doc.data ?: return null
        return OperationalUnit(
            id = doc.id,
            hospitalCode = (data["hospitalCode"] as? String) ?: HOSPITAL_CODE_RSMPP,
            name = (data["name"] as? String).orEmpty(),
            description = (data["description"] as? String).orEmpty(),
            rules = (data["rules"] as? String).orEmpty(),
            sortOrder = (data["sortOrder"] as? Number)?.toLong() ?: 0L,
            createdBy = (data["createdBy"] as? String).orEmpty(),
            updatedBy = (data["updatedBy"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private suspend fun materializeStarterUnitsIfEmpty(
        uid: String,
        editor: String,
        excludeUnitId: String? = null,
        overrideUnit: OperationalUnit? = null
    ): Boolean {
        val existing = ctx.db.collection(COL_OPERATIONAL_UNITS)
            .whereEqualTo("hospitalCode", HOSPITAL_CODE_RSMPP)
            .limit(1)
            .get()
            .await()
        if (!existing.isEmpty) return false

        val batch = ctx.db.batch()
        DefaultOperationalUnits.defaults().forEach { starter ->
            if (starter.id == excludeUnitId) return@forEach
            val target = if (overrideUnit != null && overrideUnit.id == starter.id) overrideUnit else starter
            val ref = ctx.db.collection(COL_OPERATIONAL_UNITS).document(starter.id)
            batch.set(
                ref,
                mapOf(
                    "hospitalCode" to HOSPITAL_CODE_RSMPP,
                    "name" to target.name.trim().take(60),
                    "description" to target.description.trim().take(200),
                    "rules" to target.rules.trim().take(4000),
                    "sortOrder" to target.sortOrder.coerceIn(0L, 1000L),
                    "createdBy" to uid,
                    "updatedBy" to editor,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        return true
    }

    suspend fun createOperationalUnit(
        name: String,
        description: String,
        rules: String,
        sortOrder: Long
    ): Result<Unit> {
        val docId = "unit_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COL_OPERATIONAL_UNITS/$docId"
        return try {
            val uid = ctx.requireUserId()
            val editor = ctx.currentEditorLabel()
            val cleanName = name.trim().uppercase().take(60)
            require(cleanName.isNotEmpty()) { "Nama unit wajib diisi." }

            materializeStarterUnitsIfEmpty(uid, editor)

            val payload = mapOf(
                "hospitalCode" to HOSPITAL_CODE_RSMPP,
                "name" to cleanName,
                "description" to description.trim().take(200),
                "rules" to rules.trim().take(4000),
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "createdBy" to uid,
                "updatedBy" to editor,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ctx.db.collection(COL_OPERATIONAL_UNITS).document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOperationalUnit(
        unitId: String,
        name: String,
        description: String,
        rules: String,
        sortOrder: Long
    ): Result<Unit> {
        val cleanId = unitId.trim()
        val path = "$COL_OPERATIONAL_UNITS/$cleanId"
        return try {
            val uid = ctx.requireUserId()
            val editor = ctx.currentEditorLabel()
            require(cleanId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "ID unit tidak valid." }
            val cleanName = name.trim().uppercase().take(60)
            require(cleanName.isNotEmpty()) { "Nama unit wajib diisi." }
            val cleanDesc = description.trim().take(200)
            val cleanRules = rules.trim().take(4000)
            val cleanOrder = sortOrder.coerceIn(0L, 1000L)

            val materialized = materializeStarterUnitsIfEmpty(
                uid = uid,
                editor = editor,
                overrideUnit = OperationalUnit(
                    id = cleanId,
                    name = cleanName,
                    description = cleanDesc,
                    rules = cleanRules,
                    sortOrder = cleanOrder
                )
            )
            if (materialized && DefaultOperationalUnits.defaults().any { it.id == cleanId }) {
                return Result.success(Unit)
            }

            val docRef = ctx.db.collection(COL_OPERATIONAL_UNITS).document(cleanId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "rules" to cleanRules,
                        "sortOrder" to cleanOrder,
                        "updatedBy" to editor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "hospitalCode" to HOSPITAL_CODE_RSMPP,
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "rules" to cleanRules,
                        "sortOrder" to cleanOrder,
                        "createdBy" to uid,
                        "updatedBy" to editor,
                        "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteOperationalUnit(unitId: String): Result<Unit> {
        val cleanId = unitId.trim()
        val path = "$COL_OPERATIONAL_UNITS/$cleanId"
        return try {
            val uid = ctx.requireUserId()
            val editor = ctx.currentEditorLabel()
            require(cleanId.isNotBlank()) { "ID unit tidak valid." }

            val materialized = materializeStarterUnitsIfEmpty(
                uid = uid,
                editor = editor,
                excludeUnitId = cleanId
            )
            if (materialized) {
                return Result.success(Unit)
            }

            ctx.db.collection(COL_OPERATIONAL_UNITS).document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
