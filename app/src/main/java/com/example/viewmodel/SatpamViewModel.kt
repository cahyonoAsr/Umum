package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApprovalSignature
import com.example.data.AuthorizedController
import com.example.data.ContentBlock
import com.example.data.DefaultOperationalUnits
import com.example.data.DocumentCategory
import com.example.data.EmergencyContact
import com.example.data.EmergencyContactCategory
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import com.example.data.IncidentTemplate
import com.example.data.OperationalUnit
import com.example.data.PocketBookSection
import com.example.data.RegistrationRequest
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.SatpamRepository
import com.example.data.SectionCategory
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveType
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UiState
import com.example.data.UserAccessProfile
import com.example.data.UserAccessRole
import com.example.data.local.SevenLayerHealthReport
import com.example.util.ArchiveFileManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SatpamViewModel(
    private val repository: SatpamRepository,
    val currentUserUid: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val isSuperAdminEmail = currentUserEmail.trim().lowercase() == SUPER_ADMIN_EMAIL

    val accessProfile: StateFlow<UserAccessProfile> = repository
        .observeUserAccessProfile(currentUserUid, currentUserEmail)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = if (isSuperAdminEmail) {
                UserAccessProfile(
                    role = UserAccessRole.SUPER_ADMIN,
                    isRegistered = true,
                    assignedUnitId = UNIT_ALL_ACCESS,
                    isLoaded = true
                )
            } else {
                UserAccessProfile(
                    role = UserAccessRole.VIEWER,
                    isRegistered = false,
                    assignedUnitId = "",
                    isLoaded = false
                )
            }
        )

    val userRole: StateFlow<UserAccessRole> = accessProfile
        .map { it.role }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = if (isSuperAdminEmail) UserAccessRole.SUPER_ADMIN else UserAccessRole.VIEWER
        )

    private val _databaseHealth = MutableStateFlow(SevenLayerHealthReport())
    val databaseHealth: StateFlow<SevenLayerHealthReport> = _databaseHealth.asStateFlow()

    val pendingSyncCount: StateFlow<Int> = repository.observePendingSyncCount()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = 0
        )

    init {
        viewModelScope.launch {
            repository.initializeSevenLayerSession(currentUserUid)
            _databaseHealth.value = repository.collectSevenLayerHealth()
        }
        if (isSuperAdminEmail) {
            viewModelScope.launch {
                repository.backfillLegacySectionUnitIdsIfNeeded()
            }
        }
    }

    val pocketBookState: StateFlow<UiState<List<PocketBookSection>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<PocketBookSection>>>(UiState.Loading)
                !profile.isRegistered -> flowOf<UiState<List<PocketBookSection>>>(UiState.Success(emptyList()))
                else -> repository.observePocketBookSections(currentUserUid, profile)
                    .map<List<PocketBookSection>, UiState<List<PocketBookSection>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing pocket book sections", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat Buku Saku Satpam."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val operationalUnitsState: StateFlow<UiState<List<OperationalUnit>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<OperationalUnit>>>(UiState.Loading)
                !profile.isRegistered -> flowOf<UiState<List<OperationalUnit>>>(UiState.Success(emptyList()))
                else -> repository.observeOperationalUnits(currentUserUid, profile)
                    .map<List<OperationalUnit>, UiState<List<OperationalUnit>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing operational units", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar Unit Operasional."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = if (isSuperAdminEmail) UiState.Success(DefaultOperationalUnits.defaults()) else UiState.Loading
        )

    val fireAlarmState: StateFlow<UiState<List<FireAlarmFloor>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<FireAlarmFloor>>>(UiState.Loading)
                !profile.isRegistered -> flowOf<UiState<List<FireAlarmFloor>>>(UiState.Success(emptyList()))
                else -> repository.observeFireAlarmFloors(currentUserUid)
                    .map<List<FireAlarmFloor>, UiState<List<FireAlarmFloor>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing fire alarm floors", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data Zona Fire Alarm."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val authorizedControllersState: StateFlow<UiState<List<AuthorizedController>>> = repository
        .observeAuthorizedControllers(currentUserUid, currentUserEmail)
        .map<List<AuthorizedController>, UiState<List<AuthorizedController>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing authorized controllers", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar izin akses."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val ownRegistrationRequestState: StateFlow<UiState<RegistrationRequest?>> = repository
        .observeOwnRegistrationRequest(currentUserUid, currentUserEmail)
        .map<RegistrationRequest?, UiState<RegistrationRequest?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing own registration request", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat status pendaftaran akun."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = if (isSuperAdminEmail) UiState.Success(null) else UiState.Loading
        )

    val registrationRequestsState: StateFlow<UiState<List<RegistrationRequest>>> = repository
        .observeAllRegistrationRequests(currentUserUid, currentUserEmail)
        .map<List<RegistrationRequest>, UiState<List<RegistrationRequest>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing registration requests", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar pendaftaran masuk."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = if (isSuperAdminEmail) UiState.Loading else UiState.Success(emptyList())
        )

    val approvalSignaturesState: StateFlow<UiState<List<ApprovalSignature>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<ApprovalSignature>>>(UiState.Loading)
                !profile.isRegistered -> flowOf<UiState<List<ApprovalSignature>>>(UiState.Success(emptyList()))
                else -> repository.observeApprovalSignatures(currentUserUid)
                    .map<List<ApprovalSignature>, UiState<List<ApprovalSignature>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing approval signatures", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data TTD pengesahan."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val securityArchivesState: StateFlow<UiState<List<SecurityArchive>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<SecurityArchive>>>(UiState.Loading)
                !profile.hasSecurityArchiveAccess -> flowOf<UiState<List<SecurityArchive>>>(UiState.Success(emptyList()))
                else -> repository.observeSecurityArchives(currentUserUid, profile)
                    .map<List<SecurityArchive>, UiState<List<SecurityArchive>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing security archives", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat Arsip Unit Keamanan."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val incidentTemplatesState: StateFlow<UiState<List<IncidentTemplate>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<IncidentTemplate>>>(UiState.Loading)
                !profile.isRegistered -> flowOf<UiState<List<IncidentTemplate>>>(UiState.Success(emptyList()))
                else -> repository.observeIncidentTemplates(currentUserUid, profile)
                    .map<List<IncidentTemplate>, UiState<List<IncidentTemplate>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing incident templates", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat templet laporan kejadian."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val documentCategoriesState: StateFlow<UiState<List<DocumentCategory>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<DocumentCategory>>>(UiState.Loading)
                !profile.isRegistered -> flowOf<UiState<List<DocumentCategory>>>(UiState.Success(emptyList()))
                else -> repository.observeDocumentCategories(currentUserUid, profile)
                    .map<List<DocumentCategory>, UiState<List<DocumentCategory>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing document categories", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat kategori dokumen."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val emergencyContactsState: StateFlow<UiState<List<EmergencyContact>>> = accessProfile
        .flatMapLatest { profile ->
            when {
                !profile.isLoaded -> flowOf<UiState<List<EmergencyContact>>>(UiState.Loading)
                !profile.isRegistered -> flowOf<UiState<List<EmergencyContact>>>(UiState.Success(emptyList()))
                else -> repository.observeEmergencyContacts(currentUserUid)
                    .map<List<EmergencyContact>, UiState<List<EmergencyContact>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing emergency contacts", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar kontak penting."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    // --- OPERATIONAL UNIT ACTIONS ---

    fun addOperationalUnit(
        name: String,
        description: String,
        rules: String,
        sortOrder: Long
    ) {
        if (!accessProfile.value.canModifyData || !accessProfile.value.hasAllUnitsAccess) {
            emitMessage("Hanya saputragadel@gmail.com atau admin semua unit yang dapat menambah unit.")
            return
        }
        runMutation("Unit \"${name.trim().uppercase()}\" berhasil ditambahkan & langsung tersinkron.") {
            repository.createOperationalUnit(name, description, rules, sortOrder)
        }
    }

    fun updateOperationalUnit(
        unitId: String,
        name: String,
        description: String,
        rules: String,
        sortOrder: Long
    ) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya saputragadel@gmail.com atau admin berwenang yang dapat mengubah unit.")
            return
        }
        runMutation("Unit & aturan \"${name.trim().uppercase()}\" berhasil diperbarui untuk semua perangkat.") {
            repository.updateOperationalUnit(unitId, name, description, rules, sortOrder)
        }
    }

    fun deleteOperationalUnit(unitId: String, name: String) {
        if (!accessProfile.value.canModifyData || !accessProfile.value.hasAllUnitsAccess) {
            emitMessage("Hanya saputragadel@gmail.com atau admin semua unit yang dapat menghapus unit.")
            return
        }
        runMutation("Unit \"$name\" berhasil dihapus.") {
            repository.deleteOperationalUnit(unitId)
        }
    }

    // --- POCKET BOOK ACTIONS ---

    fun seedInitialPocketBook(unitId: String = DefaultOperationalUnits.UNIT_SATPAM, unitName: String = "SATPAM") {
        if (!accessProfile.value.canModifyData) return
        runMutation("Template SOP Unit $unitName berhasil dimuat & langsung tersinkron.") {
            repository.seedDefaultPocketBookIfEmpty(unitId)
        }
    }

    fun addPocketBookSection(
        title: String,
        subtitle: String,
        category: SectionCategory,
        sortOrder: Long,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM
    ) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat menambah data.")
            return
        }
        val effectiveUnitId = if (accessProfile.value.hasAllUnitsAccess) unitId else accessProfile.value.assignedUnitId
        runMutation("Bagian \"$title\" berhasil ditambahkan & langsung tersinkron.") {
            repository.createPocketBookSection(title, subtitle, category, sortOrder, unitId = effectiveUnitId)
        }
    }

    fun updatePocketBookSection(
        sectionId: String,
        title: String,
        subtitle: String,
        category: SectionCategory,
        sortOrder: Long,
        blocks: List<ContentBlock>,
        unitId: String = DefaultOperationalUnits.UNIT_SATPAM,
        successMessage: String = "Perubahan berhasil disimpan & langsung tampil di semua perangkat."
    ) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat mengubah data.")
            return
        }
        val effectiveUnitId = if (accessProfile.value.hasAllUnitsAccess) unitId else accessProfile.value.assignedUnitId
        runMutation(successMessage) {
            repository.updatePocketBookSection(sectionId, title, subtitle, category, sortOrder, blocks, unitId = effectiveUnitId)
        }
    }

    fun deletePocketBookSection(sectionId: String, title: String) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat menghapus data.")
            return
        }
        runMutation("Bagian \"$title\" berhasil dihapus.") {
            repository.deletePocketBookSection(sectionId)
        }
    }

    // --- FIRE ALARM ACTIONS ---

    fun seedInitialFireAlarm() {
        if (!accessProfile.value.canModifyData) return
        runMutation("Data awal Zona Fire Alarm Lantai 1–4 berhasil dimuat.") {
            repository.seedDefaultFireAlarmIfEmpty()
        }
    }

    fun addFireAlarmFloor(
        floorNumber: Long,
        floorName: String,
        description: String,
        initialZones: List<FireAlarmZone>
    ) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat menambah lantai.")
            return
        }
        runMutation("$floorName berhasil ditambahkan & langsung tersinkron.") {
            repository.createFireAlarmFloor(floorNumber, floorName, description, initialZones)
        }
    }

    fun updateFireAlarmFloor(
        floorId: String,
        floorNumber: Long,
        floorName: String,
        description: String,
        zones: List<FireAlarmZone>,
        successMessage: String = "Data $floorName berhasil diperbarui."
    ) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat mengubah zona fire alarm.")
            return
        }
        runMutation(successMessage) {
            repository.updateFireAlarmFloor(floorId, floorNumber, floorName, description, zones)
        }
    }

    fun deleteFireAlarmFloor(floorId: String, floorName: String) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat menghapus lantai.")
            return
        }
        runMutation("$floorName berhasil dihapus.") {
            repository.deleteFireAlarmFloor(floorId)
        }
    }

    // --- ACCESS CONTROL ACTIONS (SUPER ADMIN ONLY) ---

    fun grantControllerAccess(
        email: String,
        displayName: String,
        unitId: String,
        unitLabel: String,
        canEdit: Boolean
    ) {
        if (!accessProfile.value.canManageAccess) {
            emitMessage("Hanya saputragadel@gmail.com yang dapat mengatur izin akses.")
            return
        }
        val modeLabel = if (canEdit) "Akses Unit $unitLabel + Kontrol Edit" else "Akses Lihat SOP Unit $unitLabel"
        runMutation("$email didaftarkan ($modeLabel).") {
            repository.grantControllerAccess(email, displayName, unitId, canEdit)
        }
    }

    fun updateControllerUnit(emailKey: String, email: String, unitId: String, unitLabel: String) {
        if (!accessProfile.value.canManageAccess) return
        runMutation("Unit akun $email diubah ke $unitLabel (langsung berlaku).") {
            repository.updateControllerUnit(emailKey, unitId)
        }
    }

    fun toggleControllerAccess(emailKey: String, email: String, enable: Boolean) {
        if (!accessProfile.value.canManageAccess) return
        val statusText = if (enable) "diaktifkan" else "dinonaktifkan"
        runMutation("Hak edit $email berhasil $statusText.") {
            repository.setControllerCanEdit(emailKey, enable)
        }
    }

    fun revokeControllerAccess(emailKey: String, email: String) {
        if (!accessProfile.value.canManageAccess) return
        runMutation("Akses login unit untuk $email berhasil dicabut.") {
            repository.revokeControllerAccess(emailKey)
        }
    }

    fun submitRegistrationRequest(
        fullName: String,
        jobTitle: String,
        requestedUnitId: String,
        requestedUnitName: String
    ) {
        if (currentUserEmail.isBlank()) {
            emitMessage("Email Google tidak ditemukan.")
            return
        }
        runMutation("Pendaftaran berhasil dikirim. Mohon menunggu, data sedang ditinjau Admin.") {
            repository.submitRegistrationRequest(
                userEmail = currentUserEmail,
                fullName = fullName,
                jobTitle = jobTitle,
                requestedUnitId = requestedUnitId,
                requestedUnitName = requestedUnitName
            )
        }
    }

    fun approveRegistrationRequest(
        request: RegistrationRequest,
        finalUnitId: String,
        finalUnitName: String,
        canEdit: Boolean
    ) {
        if (!accessProfile.value.canManageAccess) {
            emitMessage("Hanya $SUPER_ADMIN_EMAIL yang dapat mengonfirmasi pendaftaran.")
            return
        }
        runMutation("Pendaftaran ${request.fullName} (${request.email}) dikonfirmasi ke Unit $finalUnitName.") {
            repository.approveRegistrationRequest(
                request = request,
                finalUnitId = finalUnitId,
                finalUnitName = finalUnitName,
                canEdit = canEdit
            )
        }
    }

    fun rejectRegistrationRequest(request: RegistrationRequest, reason: String) {
        if (!accessProfile.value.canManageAccess) {
            emitMessage("Hanya $SUPER_ADMIN_EMAIL yang dapat menolak pendaftaran.")
            return
        }
        val key = request.id
        runMutation("Pendaftaran ${request.fullName} ditolak.") {
            repository.rejectRegistrationRequest(key, reason)
        }
    }

    // --- TTD PENGESAHAN ACTIONS ---

    fun saveApprovalSignature(signature: ApprovalSignature) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat mengisi atau mengubah TTD.")
            return
        }
        runMutation("TTD ${signature.roleTitle} berhasil disimpan & langsung tersinkron ke semua perangkat.") {
            repository.saveApprovalSignature(signature)
        }
    }

    fun clearApprovalSignature(signature: ApprovalSignature) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat menghapus TTD.")
            return
        }
        runMutation("TTD ${signature.roleTitle} berhasil direset.") {
            repository.clearApprovalSignature(signature)
        }
    }

    // --- ARSIP UNIT KEAMANAN & LAPORAN KEJADIAN TERISOLASI ---

    fun addSecurityArchive(archive: SecurityArchive) {
        val profile = accessProfile.value
        val isIncident = archive.parsedType == SecurityArchiveType.INCIDENT_REPORT
        if (!profile.canManageSecurityArchives) {
            if (!profile.canCreateIncidentReports || !isIncident) {
                emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat mengunggah Dokumen Keamanan.")
                return
            }
        }
        val units = (operationalUnitsState.value as? UiState.Success)?.data.orEmpty()
        val unitLabel = when {
            profile.hasAllUnitsAccess -> "SEMUA UNIT"
            else -> units.firstOrNull { it.id == profile.assignedUnitId }?.name
                ?: DefaultOperationalUnits.defaults().firstOrNull { it.id == profile.assignedUnitId }?.name
                ?: profile.assignedUnitId.removePrefix("unit_").uppercase().ifBlank { "SATPAM" }
        }
        val label = if (isIncident) "Laporan Kejadian" else "Dokumen Keamanan"
        runMutation("$label \"${archive.title.trim()}\" berhasil dikirim & terenkripsi khusus akun Anda.") {
            repository.createSecurityArchive(
                archive = archive,
                reporterEmail = currentUserEmail,
                reporterUnitName = unitLabel
            )
        }
    }

    fun markIncidentReadByAdmin(archive: SecurityArchive, isRead: Boolean) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat mengubah status baca laporan.")
            return
        }
        val statusMsg = if (isRead) {
            "Laporan \"${archive.title}\" ditandai Sudah Dibaca."
        } else {
            "Laporan \"${archive.title}\" ditandai Belum Dibaca."
        }
        runMutation(statusMsg) {
            repository.markSecurityArchiveReadByAdmin(archive.id, isRead)
        }
    }

    fun confirmIncidentByAdmin(archive: SecurityArchive) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat mengonfirmasi laporan kejadian.")
            return
        }
        runMutation("Laporan \"${archive.title}\" telah dikonfirmasi diterima.") {
            repository.confirmSecurityArchiveByAdmin(archive.id)
        }
    }

    fun updateSecurityArchive(
        archive: SecurityArchive,
        previousAttachmentUrl: String = "",
        appContext: Context? = null
    ) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat mengubah arsip.")
            return
        }
        runMutation("Arsip \"${archive.title.trim()}\" berhasil diperbarui.") {
            repository.updateSecurityArchive(
                archive = archive,
                previousAttachmentUrl = previousAttachmentUrl,
                appContext = appContext?.applicationContext
            )
        }
    }

    fun deleteSecurityArchive(archive: SecurityArchive, appContext: Context? = null) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat menghapus arsip.")
            return
        }
        runMutation("Arsip \"${archive.title}\" berhasil dihapus.") {
            repository.deleteSecurityArchive(
                archive = archive,
                appContext = appContext?.applicationContext
            )
        }
    }

    // --- INCIDENT REPORT TEMPLATES (SUPER ADMIN ONLY) ---

    fun addIncidentTemplate(template: IncidentTemplate) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat membuat templet laporan.")
            return
        }
        runMutation("Templet \"${template.templateName.trim()}\" berhasil dibuat & tersedia untuk semua pengguna.") {
            repository.createIncidentTemplate(template)
        }
    }

    fun updateIncidentTemplate(template: IncidentTemplate) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat mengubah templet laporan.")
            return
        }
        runMutation("Templet \"${template.templateName.trim()}\" berhasil diperbarui.") {
            repository.updateIncidentTemplate(template)
        }
    }

    fun deleteIncidentTemplate(template: IncidentTemplate) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat menghapus templet laporan.")
            return
        }
        runMutation("Templet \"${template.templateName}\" berhasil dihapus.") {
            repository.deleteIncidentTemplate(template.id, template.templateName)
        }
    }

    // --- DOCUMENT CATEGORIES (SUPER ADMIN ONLY) ---

    fun addDocumentCategory(name: String, sortOrder: Long) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat menambah kategori dokumen.")
            return
        }
        val cleanName = name.trim()
        runMutation("Kategori dokumen \"$cleanName\" berhasil ditambahkan.") {
            repository.createDocumentCategory(cleanName, sortOrder)
        }
    }

    fun updateDocumentCategory(category: DocumentCategory, newName: String, newSortOrder: Long) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat mengubah kategori dokumen.")
            return
        }
        val cleanName = newName.trim()
        runMutation("Kategori dokumen diperbarui menjadi \"$cleanName\".") {
            repository.updateDocumentCategory(category.id, cleanName, newSortOrder)
        }
    }

    fun deleteDocumentCategory(category: DocumentCategory) {
        if (!accessProfile.value.canManageSecurityArchives) {
            emitMessage("Hanya akun $SUPER_ADMIN_EMAIL yang dapat menghapus kategori dokumen.")
            return
        }
        runMutation("Kategori dokumen \"${category.name}\" berhasil dihapus.") {
            repository.deleteDocumentCategory(category.id, category.name)
        }
    }

    // --- EMERGENCY & IMPORTANT CONTACTS ---

    fun addEmergencyContact(
        name: String,
        phoneNumber: String,
        alternatePhone: String,
        category: EmergencyContactCategory,
        unitOrAgency: String,
        addressOrLocation: String,
        notes: String,
        pinned: Boolean,
        sortOrder: Long
    ) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat menambah kontak penting.")
            return
        }
        val cleanName = name.trim()
        runMutation("Kontak \"$cleanName\" berhasil disimpan & tersinkron.") {
            repository.createEmergencyContact(
                name = cleanName,
                phoneNumber = phoneNumber,
                alternatePhone = alternatePhone,
                category = category,
                unitOrAgency = unitOrAgency,
                addressOrLocation = addressOrLocation,
                notes = notes,
                pinned = pinned,
                sortOrder = sortOrder
            )
        }
    }

    fun updateEmergencyContact(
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
    ) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat mengubah kontak penting.")
            return
        }
        val cleanName = name.trim()
        runMutation("Kontak \"$cleanName\" berhasil diperbarui.") {
            repository.updateEmergencyContact(
                contactId = contactId,
                name = cleanName,
                phoneNumber = phoneNumber,
                alternatePhone = alternatePhone,
                category = category,
                unitOrAgency = unitOrAgency,
                addressOrLocation = addressOrLocation,
                notes = notes,
                pinned = pinned,
                sortOrder = sortOrder
            )
        }
    }

    fun deleteEmergencyContact(contact: EmergencyContact) {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat menghapus kontak penting.")
            return
        }
        runMutation("Kontak \"${contact.name}\" berhasil dihapus.") {
            repository.deleteEmergencyContact(contact.id)
        }
    }

    fun seedDefaultEmergencyContacts() {
        if (!accessProfile.value.canModifyData) {
            emitMessage("Hanya admin berwenang yang dapat memuat daftar kontak standar.")
            return
        }
        runMutation("Daftar kontak darurat standar (Damkar, Polsek, Ambulans, PLN) berhasil dimuat.") {
            repository.seedDefaultEmergencyContactsIfEmpty()
        }
    }

    fun refreshDatabaseHealth() {
        viewModelScope.launch {
            _databaseHealth.value = repository.collectSevenLayerHealth()
        }
    }

    fun cleanTemporaryCaches() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val freedBytes = repository.cleanTemporaryCaches()
                _databaseHealth.value = repository.collectSevenLayerHealth()
                val freedLabel = if (freedBytes > 0L) {
                    " (${ArchiveFileManager.formatFileSize(freedBytes)} dibebaskan)"
                } else ""
                _snackbarMessages.tryEmit("Cache sementara dibersihkan$freedLabel. Database 7 Lapis tetap ringan & aman.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun clearLocalCachesOnSignOut(onCleared: () -> Unit) {
        viewModelScope.launch {
            repository.clearSessionCachesOnSignOut()
            onCleared()
        }
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = block()
                result.onSuccess {
                    _snackbarMessages.tryEmit(successMessage)
                }.onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Gagal menyimpan perubahan.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val TAG = "SatpamVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
