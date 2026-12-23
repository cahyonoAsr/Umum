package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.OfflinePhotoTextExtractor
import com.example.auth.signOutGoogle
import com.example.data.DefaultOperationalUnits
import com.example.data.PocketBookSection
import com.example.data.RegistrationRequestStatus
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveType
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UiState
import com.example.data.UserAccessRole
import com.example.ui.theme.MedicalTeal
import com.example.util.ArchiveFileManager
import com.example.util.MediaHelper
import com.example.viewmodel.SatpamViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class MainTab(val labelRes: Int, val icon: ImageVector) {
    POCKET_BOOK(R.string.nav_pocket_book, Icons.Filled.MenuBook),
    FIRE_ALARM(R.string.nav_fire_alarm, Icons.Filled.LocalFireDepartment),
    CONTACTS(R.string.nav_contacts, Icons.Filled.ContactPhone),
    ARCHIVE(R.string.nav_archive, Icons.Filled.FolderCopy),
    SIGNATURES(R.string.nav_signatures, Icons.Filled.Draw),
    ACCESS_CONTROL(R.string.nav_access_control, Icons.Filled.AdminPanelSettings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SatpamMainScreen(
    viewModel: SatpamViewModel,
    isDarkMode: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {},
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val accessProfile by viewModel.accessProfile.collectAsStateWithLifecycle()
    val userRole = accessProfile.role
    val pocketBookState by viewModel.pocketBookState.collectAsStateWithLifecycle()
    val operationalUnitsState by viewModel.operationalUnitsState.collectAsStateWithLifecycle()
    val fireAlarmState by viewModel.fireAlarmState.collectAsStateWithLifecycle()
    val emergencyContactsState by viewModel.emergencyContactsState.collectAsStateWithLifecycle()
    val securityArchivesState by viewModel.securityArchivesState.collectAsStateWithLifecycle()
    val incidentTemplatesState by viewModel.incidentTemplatesState.collectAsStateWithLifecycle()
    val documentCategoriesState by viewModel.documentCategoriesState.collectAsStateWithLifecycle()
    val approvalSignaturesState by viewModel.approvalSignaturesState.collectAsStateWithLifecycle()
    val controllersState by viewModel.authorizedControllersState.collectAsStateWithLifecycle()
    val ownRegistrationRequestState by viewModel.ownRegistrationRequestState.collectAsStateWithLifecycle()
    val registrationRequestsState by viewModel.registrationRequestsState.collectAsStateWithLifecycle()
    val databaseHealth by viewModel.databaseHealth.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val loadedUnits = remember(operationalUnitsState) {
        (operationalUnitsState as? UiState.Success)?.data.orEmpty()
    }
    val assignedUnitLabel = remember(accessProfile, loadedUnits) {
        when {
            accessProfile.hasAllUnitsAccess -> "Semua Unit"
            else -> loadedUnits.firstOrNull { it.id == accessProfile.assignedUnitId }?.name
                ?: DefaultOperationalUnits.defaults().firstOrNull { it.id == accessProfile.assignedUnitId }?.name
                ?: accessProfile.assignedUnitId.removePrefix("unit_").uppercase()
        }
    }

    // Gate 1: Verify Google account registration & unit assignment before rendering data
    if (!accessProfile.isLoaded) {
        Scaffold { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Memverifikasi izin akun & unit RSMPP...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    // Gate 2: Unregistered Google account fills registration form -> waits for saputragadel@gmail.com confirmation
    if (!accessProfile.isRegistered) {
        AccountRegistrationScreen(
            userEmail = viewModel.currentUserEmail,
            userName = viewModel.currentUserName,
            ownRequestState = ownRegistrationRequestState,
            isBusy = isBusy,
            snackbarHostState = snackbarHostState,
            onSubmitRegistration = { fullName, jobTitle, unitId, unitName ->
                viewModel.submitRegistrationRequest(fullName, jobTitle, unitId, unitName)
            },
            onSignOut = {
                viewModel.clearLocalCachesOnSignOut {
                    signOutGoogle(
                        credentialManager = CredentialManager.create(context),
                        scope = scope,
                        onSignOutComplete = onSignedOut
                    )
                }
            }
        )
        return
    }

    var currentTabName by rememberSaveable { mutableStateOf(MainTab.POCKET_BOOK.name) }
    val currentTab = remember(currentTabName, accessProfile) {
        val parsed = MainTab.entries.firstOrNull { it.name == currentTabName } ?: MainTab.POCKET_BOOK
        when {
            parsed == MainTab.ACCESS_CONTROL && !accessProfile.canManageAccess -> MainTab.POCKET_BOOK
            parsed == MainTab.ARCHIVE && !accessProfile.hasSecurityArchiveAccess -> MainTab.POCKET_BOOK
            else -> parsed
        }
    }

    var openedSectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showDatabaseHealthDialog by remember { mutableStateOf(false) }
    var showIncidentNotificationDialog by rememberSaveable { mutableStateOf(false) }
    var notifDetailArchiveId by remember { mutableStateOf<String?>(null) }
    var editingNotifArchive by remember { mutableStateOf<SecurityArchive?>(null) }
    var deletingNotifArchive by remember { mutableStateOf<SecurityArchive?>(null) }
    var downloadingNotifArchiveId by remember { mutableStateOf<String?>(null) }
    var fullScreenNotifPhotoArchive by remember { mutableStateOf<SecurityArchive?>(null) }

    val isSuperAdmin = accessProfile.canManageSecurityArchives
    val incidentReports = remember(securityArchivesState) {
        (securityArchivesState as? UiState.Success)?.data
            ?.filter { it.parsedType == SecurityArchiveType.INCIDENT_REPORT }
            .orEmpty()
    }
    val unreadIncidentCount = remember(incidentReports) {
        incidentReports.count { !it.readByAdmin }
    }
    val pendingRegistrationCount = remember(registrationRequestsState) {
        (registrationRequestsState as? UiState.Success)?.data
            ?.count { it.parsedStatus == RegistrationRequestStatus.PENDING } ?: 0
    }
    val seenUnreadIncidentIds = remember { mutableSetOf<String>() }

    LaunchedEffect(isSuperAdmin, incidentReports) {
        if (!isSuperAdmin) return@LaunchedEffect
        val unreadIds = incidentReports.filter { !it.readByAdmin }.map { it.id }
        val hasNewUnread = unreadIds.any { it !in seenUnreadIncidentIds }
        if (hasNewUnread) {
            seenUnreadIncidentIds.addAll(unreadIds)
            showIncidentNotificationDialog = true
        }
    }

    // Preserve scroll position for each tab so bottom navigation never resets or stutters
    val pocketBookListState = rememberLazyListState()
    val fireAlarmListState = rememberLazyListState()
    val contactsListState = rememberLazyListState()
    val archiveListState = rememberLazyListState()
    val signaturesListState = rememberLazyListState()
    val accessControlListState = rememberLazyListState()

    // Lazily pre-warm signature bitmaps only when the user actually opens the TTD tab (saves cold-start RAM & battery)
    LaunchedEffect(currentTab, approvalSignaturesState) {
        if (currentTab != MainTab.SIGNATURES) return@LaunchedEffect
        val signatures = (approvalSignaturesState as? UiState.Success)?.data ?: return@LaunchedEffect
        signatures.forEach { sig ->
            val url = sig.signatureDataUrl
            if (url.startsWith("data:image") || com.example.data.OriginalPhotoStore.isCloudOriginalMediaUrl(url)) {
                MediaHelper.loadDisplayImageBitmapAsync(context, url, highResolution = false)
            }
        }
    }

    // Global Quick-Access Offline AI Text Reader from TopAppBar
    val offlineTextExtractor = remember { OfflinePhotoTextExtractor() }
    var quickOcrState by remember { mutableStateOf<AiExtractUiState>(AiExtractUiState.Idle) }
    var lastQuickOcrUri by remember { mutableStateOf<Uri?>(null) }
    var quickOcrJob by remember { mutableStateOf<Job?>(null) }

    fun runQuickOfflineOcr(uri: Uri) {
        quickOcrJob?.cancel()
        lastQuickOcrUri = uri
        quickOcrState = AiExtractUiState.Loading("AI Offline sedang membaca & merapikan teks dari foto...")
        quickOcrJob = scope.launch {
            val bitmap = MediaHelper.loadBitmapForAiFromUri(context, uri).getOrElse { err ->
                quickOcrState = AiExtractUiState.Error(
                    err.localizedMessage ?: "Gagal membuka foto dari galeri."
                )
                return@launch
            }
            try {
                offlineTextExtractor.extractStructuredDocumentOffline(
                    bitmap = bitmap,
                    sectionContextTitle = "Dokumen $assignedUnitLabel"
                ).onSuccess { doc ->
                    quickOcrState = AiExtractUiState.Success(document = doc)
                }.onFailure { err ->
                    quickOcrState = AiExtractUiState.Error(
                        err.localizedMessage ?: "Tidak dapat membaca teks pada foto ini."
                    )
                }
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
    }

    val quickOcrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) runQuickOfflineOcr(uri)
    }

    // Track active section and keep last displayed section alive during smooth slide-out exit
    val activeSection = remember(openedSectionId, pocketBookState) {
        val targetId = openedSectionId ?: return@remember null
        (pocketBookState as? UiState.Success)?.data?.firstOrNull { it.id == targetId }
    }
    var lastDisplayedSection by remember { mutableStateOf<PocketBookSection?>(null) }
    if (activeSection != null) {
        lastDisplayedSection = activeSection
    }

    val visibleTabs = remember(accessProfile) {
        buildList {
            add(MainTab.POCKET_BOOK)
            add(MainTab.FIRE_ALARM)
            add(MainTab.CONTACTS)
            if (accessProfile.hasSecurityArchiveAccess) {
                add(MainTab.ARCHIVE)
            }
            add(MainTab.SIGNATURES)
            if (accessProfile.canManageAccess) {
                add(MainTab.ACCESS_CONTROL)
            }
        }
    }

    var isBentoMenuOpen by rememberSaveable { mutableStateOf(false) }
    var measuredFloatingTopPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val topOverlayPadding = remember(measuredFloatingTopPx, density) {
        if (measuredFloatingTopPx > 0) {
            with(density) { measuredFloatingTopPx.toDp() } + 4.dp
        } else {
            92.dp
        }
    }

    val roleUnitSummary = remember(userRole, assignedUnitLabel) {
        when (userRole) {
            UserAccessRole.SUPER_ADMIN -> "Admin Utama • Semua Unit"
            UserAccessRole.AUTHORIZED_CONTROLLER -> "Kontrol ($assignedUnitLabel) • Sinkron"
            UserAccessRole.VIEWER -> "Unit $assignedUnitLabel • Mode Lihat"
        }
    }

    val navTabItems = remember(
        visibleTabs,
        fireAlarmState,
        emergencyContactsState,
        securityArchivesState,
        approvalSignaturesState,
        controllersState,
        isSuperAdmin,
        unreadIncidentCount,
        pendingRegistrationCount
    ) {
        visibleTabs.map { tab ->
            val badge = when (tab) {
                MainTab.POCKET_BOOK -> null
                MainTab.FIRE_ALARM -> (fireAlarmState as? UiState.Success)?.data?.size
                MainTab.CONTACTS -> (emergencyContactsState as? UiState.Success)?.data?.size
                MainTab.ARCHIVE -> if (isSuperAdmin && unreadIncidentCount > 0) {
                    unreadIncidentCount
                } else {
                    (securityArchivesState as? UiState.Success)?.data?.size
                }
                MainTab.SIGNATURES -> (approvalSignaturesState as? UiState.Success)?.data?.size
                MainTab.ACCESS_CONTROL -> if (pendingRegistrationCount > 0) {
                    pendingRegistrationCount
                } else {
                    (controllersState as? UiState.Success)?.data?.size
                }
            }
            NavTabUiItem(
                id = tab.name,
                labelRes = tab.labelRes,
                icon = tab.icon,
                badgeCount = badge
            )
        }
    }

    fun handleTabSelected(tab: MainTab) {
        if (currentTab == tab) {
            scope.launch {
                val targetState = when (tab) {
                    MainTab.POCKET_BOOK -> pocketBookListState
                    MainTab.FIRE_ALARM -> fireAlarmListState
                    MainTab.CONTACTS -> contactsListState
                    MainTab.ARCHIVE -> archiveListState
                    MainTab.SIGNATURES -> signaturesListState
                    MainTab.ACCESS_CONTROL -> accessControlListState
                }
                if (targetState.firstVisibleItemIndex > 0 || targetState.firstVisibleItemScrollOffset > 0) {
                    targetState.animateScrollToItem(0)
                }
            }
        } else {
            currentTabName = tab.name
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        val movingForward = targetState.ordinal >= initialState.ordinal
                        val slideOffset = { fullWidth: Int ->
                            if (movingForward) fullWidth / 14 else -fullWidth / 14
                        }
                        val exitOffset = { fullWidth: Int ->
                            if (movingForward) -fullWidth / 18 else fullWidth / 18
                        }
                        (fadeIn(
                            animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
                        ) + slideInHorizontally(
                            animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing),
                            initialOffsetX = slideOffset
                        )).togetherWith(
                            fadeOut(
                                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                            ) + slideOutHorizontally(
                                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                                targetOffsetX = exitOffset
                            )
                        ).using(SizeTransform(clip = false))
                    },
                    label = "top_floating_nav_tab_transition"
                ) { targetTab ->
                    when (targetTab) {
                        MainTab.POCKET_BOOK -> {
                            PocketBookScreen(
                                sectionsState = pocketBookState,
                                unitsState = operationalUnitsState,
                                canModifyData = accessProfile.canModifyData,
                                hasAllUnitsAccess = accessProfile.hasAllUnitsAccess,
                                assignedUnitId = accessProfile.assignedUnitId,
                                isBusy = isBusy,
                                listState = pocketBookListState,
                                topOverlayPadding = topOverlayPadding,
                                onSelectSection = { sectionId -> openedSectionId = sectionId },
                                onSeedInitialData = { unitId, unitName ->
                                    viewModel.seedInitialPocketBook(unitId, unitName)
                                },
                                onAddSection = { title, sub, cat, order, unitId ->
                                    viewModel.addPocketBookSection(title, sub, cat, order, unitId)
                                },
                                onEditSectionMeta = { sec, title, sub, cat, order, unitId ->
                                    viewModel.updatePocketBookSection(
                                        sectionId = sec.id,
                                        title = title,
                                        subtitle = sub,
                                        category = cat,
                                        sortOrder = order,
                                        blocks = sec.blocks,
                                        unitId = unitId
                                    )
                                },
                                onDeleteSection = { sec ->
                                    viewModel.deletePocketBookSection(sec.id, sec.title)
                                },
                                onAddUnit = { name, desc, rules, order ->
                                    viewModel.addOperationalUnit(name, desc, rules, order)
                                },
                                onUpdateUnit = { unitId, name, desc, rules, order ->
                                    viewModel.updateOperationalUnit(unitId, name, desc, rules, order)
                                },
                                onDeleteUnit = { unit ->
                                    viewModel.deleteOperationalUnit(unit.id, unit.name)
                                }
                            )
                        }

                        MainTab.FIRE_ALARM -> {
                            FireAlarmScreen(
                                floorsState = fireAlarmState,
                                canModifyData = accessProfile.canModifyData,
                                isBusy = isBusy,
                                listState = fireAlarmListState,
                                topOverlayPadding = topOverlayPadding,
                                onSeedInitialData = { viewModel.seedInitialFireAlarm() },
                                onAddFloor = { num, name, desc, zones ->
                                    viewModel.addFireAlarmFloor(num, name, desc, zones)
                                },
                                onUpdateFloor = { floor, num, name, desc, zones, msg ->
                                    viewModel.updateFireAlarmFloor(floor.id, num, name, desc, zones, msg)
                                },
                                onDeleteFloor = { floor ->
                                    viewModel.deleteFireAlarmFloor(floor.id, floor.floorName)
                                },
                                onNotify = { msg -> viewModel.emitMessage(msg) }
                            )
                        }

                        MainTab.CONTACTS -> {
                            EmergencyContactsScreen(
                                contactsState = emergencyContactsState,
                                canModifyData = accessProfile.canModifyData,
                                isBusy = isBusy,
                                listState = contactsListState,
                                topOverlayPadding = topOverlayPadding,
                                onSeedDefaultContacts = { viewModel.seedDefaultEmergencyContacts() },
                                onAddContact = { name, phone, altPhone, cat, agency, addr, notes, pinned, order ->
                                    viewModel.addEmergencyContact(
                                        name = name,
                                        phoneNumber = phone,
                                        alternatePhone = altPhone,
                                        category = cat,
                                        unitOrAgency = agency,
                                        addressOrLocation = addr,
                                        notes = notes,
                                        pinned = pinned,
                                        sortOrder = order
                                    )
                                },
                                onUpdateContact = { id, name, phone, altPhone, cat, agency, addr, notes, pinned, order ->
                                    viewModel.updateEmergencyContact(
                                        contactId = id,
                                        name = name,
                                        phoneNumber = phone,
                                        alternatePhone = altPhone,
                                        category = cat,
                                        unitOrAgency = agency,
                                        addressOrLocation = addr,
                                        notes = notes,
                                        pinned = pinned,
                                        sortOrder = order
                                    )
                                },
                                onDeleteContact = { contact ->
                                    viewModel.deleteEmergencyContact(contact)
                                },
                                onNotify = { msg -> viewModel.emitMessage(msg) }
                            )
                        }

                        MainTab.ARCHIVE -> {
                            SecurityArchiveScreen(
                                archivesState = securityArchivesState,
                                incidentTemplatesState = incidentTemplatesState,
                                documentCategoriesState = documentCategoriesState,
                                canModifyData = accessProfile.canManageSecurityArchives,
                                canCreateIncidentReports = accessProfile.canCreateIncidentReports,
                                hasSecurityDocumentAccess = accessProfile.hasSecurityDocumentAccess,
                                mediaUploadUnitId = if (accessProfile.canManageSecurityArchives) {
                                    UNIT_ALL_ACCESS
                                } else {
                                    "INCIDENT_${viewModel.currentUserUid}"
                                },
                                defaultOfficerName = viewModel.currentUserName,
                                isBusy = isBusy,
                                listState = archiveListState,
                                topOverlayPadding = topOverlayPadding,
                                onAddArchive = { archive ->
                                    viewModel.addSecurityArchive(archive)
                                },
                                onUpdateArchive = { archive, previousAttachmentUrl ->
                                    viewModel.updateSecurityArchive(
                                        archive = archive,
                                        previousAttachmentUrl = previousAttachmentUrl,
                                        appContext = context
                                    )
                                },
                                onDeleteArchive = { archive ->
                                    viewModel.deleteSecurityArchive(
                                        archive = archive,
                                        appContext = context
                                    )
                                },
                                onMarkRead = { archive, isRead ->
                                    viewModel.markIncidentReadByAdmin(archive, isRead)
                                },
                                onConfirmReport = { archive ->
                                    viewModel.confirmIncidentByAdmin(archive)
                                },
                                onOpenIncidentNotifications = {
                                    showIncidentNotificationDialog = true
                                },
                                onAddIncidentTemplate = { tpl ->
                                    viewModel.addIncidentTemplate(tpl)
                                },
                                onUpdateIncidentTemplate = { tpl ->
                                    viewModel.updateIncidentTemplate(tpl)
                                },
                                onDeleteIncidentTemplate = { tpl ->
                                    viewModel.deleteIncidentTemplate(tpl)
                                },
                                onAddDocumentCategory = { name, sortOrder ->
                                    viewModel.addDocumentCategory(name, sortOrder)
                                },
                                onUpdateDocumentCategory = { cat, newName, newSortOrder ->
                                    viewModel.updateDocumentCategory(cat, newName, newSortOrder)
                                },
                                onDeleteDocumentCategory = { cat ->
                                    viewModel.deleteDocumentCategory(cat)
                                },
                                onNotify = { msg -> viewModel.emitMessage(msg) }
                            )
                        }

                        MainTab.SIGNATURES -> {
                            ApprovalSignaturesScreen(
                                signaturesState = approvalSignaturesState,
                                canModifyData = accessProfile.canModifyData,
                                isBusy = isBusy,
                                listState = signaturesListState,
                                topOverlayPadding = topOverlayPadding,
                                onSaveSignature = { sig -> viewModel.saveApprovalSignature(sig) },
                                onClearSignature = { sig -> viewModel.clearApprovalSignature(sig) }
                            )
                        }

                        MainTab.ACCESS_CONTROL -> {
                            AccessControlScreen(
                                controllersState = controllersState,
                                registrationRequestsState = registrationRequestsState,
                                units = loadedUnits.ifEmpty { DefaultOperationalUnits.defaults() },
                                isBusy = isBusy,
                                listState = accessControlListState,
                                topOverlayPadding = topOverlayPadding,
                                onGrantAccess = { email, name, unitId, unitLabel, canEdit ->
                                    viewModel.grantControllerAccess(email, name, unitId, unitLabel, canEdit)
                                },
                                onUpdateUnit = { controller, unitId, unitLabel ->
                                    viewModel.updateControllerUnit(controller.id, controller.email, unitId, unitLabel)
                                },
                                onToggleAccess = { controller, enable ->
                                    viewModel.toggleControllerAccess(controller.id, controller.email, enable)
                                },
                                onRevokeAccess = { controller ->
                                    viewModel.revokeControllerAccess(controller.id, controller.email)
                                },
                                onApproveRegistration = { req, finalUnitId, finalUnitName, canEdit ->
                                    viewModel.approveRegistrationRequest(req, finalUnitId, finalUnitName, canEdit)
                                },
                                onRejectRegistration = { req, reason ->
                                    viewModel.rejectRegistrationRequest(req, reason)
                                }
                            )
                        }
                    }
                }

                // Floating Top Capsule Navigation Bar (always floats cleanly above scrolled content)
                FloatingTopNavBar(
                    brandTitle = stringResource(R.string.app_name),
                    activeTabLabel = stringResource(currentTab.labelRes),
                    isFireAlarmActive = currentTab == MainTab.FIRE_ALARM,
                    pendingSyncCount = pendingSyncCount,
                    isMenuOpen = isBentoMenuOpen,
                    showIncidentBell = isSuperAdmin,
                    unreadIncidentCount = unreadIncidentCount,
                    onIncidentBellClick = { showIncidentNotificationDialog = true },
                    onTitleClick = { isBentoMenuOpen = true },
                    onStatusClick = {
                        viewModel.refreshDatabaseHealth()
                        showDatabaseHealthDialog = true
                    },
                    onQuickOcrClick = {
                        quickOcrPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onToggleMenu = { isBentoMenuOpen = !isBentoMenuOpen },
                    onMeasuredHeightPx = { px -> measuredFloatingTopPx = px },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }

        // Floating Bento Menu Overlay (matching the 3-card glassmorphic design in reference photos)
        FloatingBentoNavOverlay(
            visible = isBentoMenuOpen && activeSection == null,
            brandTitle = stringResource(R.string.app_name),
            roleUnitSubtitle = roleUnitSummary,
            navItems = navTabItems,
            selectedTabId = currentTab.name,
            isDarkMode = isDarkMode,
            onSelectTab = { tabId ->
                MainTab.entries.firstOrNull { it.name == tabId }?.let { handleTabSelected(it) }
            },
            onQuickOcrClick = {
                quickOcrPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDatabaseHealthClick = {
                viewModel.refreshDatabaseHealth()
                showDatabaseHealthDialog = true
            },
            onAccountClick = { showAccountDialog = true },
            onResetDefaultHome = {
                openedSectionId = null
                handleTabSelected(MainTab.POCKET_BOOK)
            },
            onToggleDarkMode = onToggleDarkMode,
            onDismiss = { isBentoMenuOpen = false }
        )

        // Smooth slide+fade detail overlay while preserving underlying tab scroll states
        AnimatedVisibility(
            visible = activeSection != null,
            enter = slideInHorizontally(
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> fullWidth / 3 }
            ) + fadeIn(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                targetOffsetX = { fullWidth -> fullWidth / 3 }
            ) + fadeOut(
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            val sectionToRender = activeSection ?: lastDisplayedSection
            if (sectionToRender != null) {
                PocketBookDetailScreen(
                    section = sectionToRender,
                    canModifyData = accessProfile.canModifyData,
                    onNavigateBack = { openedSectionId = null },
                    onSaveBlocks = { updatedBlocks ->
                        viewModel.updatePocketBookSection(
                            sectionId = sectionToRender.id,
                            title = sectionToRender.title,
                            subtitle = sectionToRender.subtitle,
                            category = sectionToRender.parsedCategory,
                            sortOrder = sectionToRender.sortOrder,
                            blocks = updatedBlocks,
                            unitId = sectionToRender.unitId
                        )
                    }
                )
            }
        }
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text("Status Akun & Unit Akses") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = viewModel.currentUserName.ifBlank { "Petugas SATPAM RSMPP" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = viewModel.currentUserEmail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when (userRole) {
                            UserAccessRole.SUPER_ADMIN -> MaterialTheme.colorScheme.primaryContainer
                            UserAccessRole.AUTHORIZED_CONTROLLER -> MaterialTheme.colorScheme.secondaryContainer
                            UserAccessRole.VIEWER -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = when (userRole) {
                                    UserAccessRole.SUPER_ADMIN -> "Admin Utama • Akses Semua Unit"
                                    UserAccessRole.AUTHORIZED_CONTROLLER -> "Kontrol Edit • Unit: $assignedUnitLabel"
                                    UserAccessRole.VIEWER -> "Mode Lihat • Unit: $assignedUnitLabel"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    accessProfile.hasAllUnitsAccess && accessProfile.canModifyData ->
                                        "Anda memiliki akses penuh ke seluruh unit dan setiap perubahan langsung tersinkron ke semua perangkat."
                                    accessProfile.assignedUnitId == UNIT_ALL_ACCESS ->
                                        "Anda dapat melihat SOP seluruh unit RSMPP secara real-time."
                                    else ->
                                        "Akun Anda terdaftar khusus pada Unit $assignedUnitLabel. Anda hanya dapat melihat aturan & SOP Unit $assignedUnitLabel."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = MedicalTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Database 7 Lapis & Sinkron Cloud Aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedicalTeal
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            viewModel.refreshDatabaseHealth()
                            showDatabaseHealthDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_seven_layer_db_button")
                    ) {
                        Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Status Database 7 Lapis & Cache")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccountDialog = false
                        viewModel.clearLocalCachesOnSignOut {
                            signOutGoogle(
                                credentialManager = CredentialManager.create(context),
                                scope = scope,
                                onSignOutComplete = onSignedOut
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showDatabaseHealthDialog) {
        DatabaseSevenLayerDialog(
            report = databaseHealth,
            pendingSyncCount = pendingSyncCount,
            isBusy = isBusy,
            onRefresh = { viewModel.refreshDatabaseHealth() },
            onCleanCache = { viewModel.cleanTemporaryCaches() },
            onDismiss = { showDatabaseHealthDialog = false }
        )
    }

    if (isSuperAdmin && showIncidentNotificationDialog) {
        IncidentNotificationDialog(
            incidentReports = incidentReports,
            isBusy = isBusy,
            onMarkRead = { report, isRead ->
                viewModel.markIncidentReadByAdmin(report, isRead)
            },
            onConfirm = { report ->
                viewModel.confirmIncidentByAdmin(report)
            },
            onOpenDetail = { report ->
                showIncidentNotificationDialog = false
                notifDetailArchiveId = report.id
                if (!report.readByAdmin) {
                    viewModel.markIncidentReadByAdmin(report, true)
                }
            },
            onEdit = { report ->
                showIncidentNotificationDialog = false
                editingNotifArchive = report
            },
            onDelete = { report ->
                deletingNotifArchive = report
            },
            onShareWhatsApp = { report ->
                ArchiveFileManager.shareTextToWhatsApp(
                    context = context,
                    text = report.toWhatsAppIncidentMessage()
                ).onFailure { err ->
                    viewModel.emitMessage(err.localizedMessage ?: "Gagal membagikan laporan ke WhatsApp.")
                }
            },
            onDismiss = { showIncidentNotificationDialog = false }
        )
    }

    val notifDetailArchive = remember(notifDetailArchiveId, incidentReports) {
        val targetId = notifDetailArchiveId ?: return@remember null
        incidentReports.firstOrNull { it.id == targetId }
    }
    if (isSuperAdmin && notifDetailArchive != null) {
        SecurityArchiveDetailDialog(
            archive = notifDetailArchive,
            canModifyData = true,
            isSuperAdmin = true,
            isDownloading = downloadingNotifArchiveId == notifDetailArchive.id,
            onDismiss = { notifDetailArchiveId = null },
            onDownload = {
                if (downloadingNotifArchiveId == null) {
                    downloadingNotifArchiveId = notifDetailArchive.id
                    scope.launch {
                        try {
                            val res = if (notifDetailArchive.hasAttachment) {
                                val name = notifDetailArchive.attachmentFileName.ifBlank {
                                    "${notifDetailArchive.eventDate}_${notifDetailArchive.title.take(32)}"
                                }
                                ArchiveFileManager.downloadAttachmentToDevice(
                                    context = context,
                                    mediaUrl = notifDetailArchive.attachmentUrl,
                                    fileName = name,
                                    mimeType = notifDetailArchive.attachmentMimeType
                                )
                            } else {
                                ArchiveFileManager.downloadTextReportToDevice(
                                    context = context,
                                    fileName = "${notifDetailArchive.eventDate}_${notifDetailArchive.title.take(36)}.txt",
                                    content = notifDetailArchive.toPlainTextReport()
                                )
                            }
                            res.onSuccess { viewModel.emitMessage("Berhasil diunduh ke $it") }
                                .onFailure { viewModel.emitMessage(it.localizedMessage ?: "Gagal mengunduh arsip.") }
                        } finally {
                            downloadingNotifArchiveId = null
                        }
                    }
                }
            },
            onOpenExternal = {
                scope.launch {
                    ArchiveFileManager.openAttachmentExternally(
                        context = context,
                        mediaUrl = notifDetailArchive.attachmentUrl,
                        fileName = notifDetailArchive.attachmentFileName.ifBlank { "${notifDetailArchive.eventDate}_arsip" },
                        mimeType = notifDetailArchive.attachmentMimeType
                    ).onFailure { viewModel.emitMessage(it.localizedMessage ?: "Tidak dapat membuka file.") }
                }
            },
            onOpenPhotoViewer = { fullScreenNotifPhotoArchive = notifDetailArchive },
            onEdit = {
                val target = notifDetailArchive
                notifDetailArchiveId = null
                editingNotifArchive = target
            },
            onDelete = {
                val target = notifDetailArchive
                notifDetailArchiveId = null
                deletingNotifArchive = target
            },
            onShareWhatsApp = {
                ArchiveFileManager.shareTextToWhatsApp(
                    context = context,
                    text = notifDetailArchive.toWhatsAppIncidentMessage()
                ).onFailure { err ->
                    viewModel.emitMessage(err.localizedMessage ?: "Gagal membagikan laporan ke WhatsApp.")
                }
            },
            onMarkRead = { isRead -> viewModel.markIncidentReadByAdmin(notifDetailArchive, isRead) },
            onConfirmReport = { viewModel.confirmIncidentByAdmin(notifDetailArchive) },
            onNotify = { viewModel.emitMessage(it) }
        )
    }

    if (isSuperAdmin && editingNotifArchive != null) {
        val activeTemplates = remember(incidentTemplatesState) {
            (incidentTemplatesState as? UiState.Success)?.data?.filter { it.active }.orEmpty()
        }
        SecurityArchiveEditorDialog(
            initialArchive = editingNotifArchive,
            defaultType = SecurityArchiveType.INCIDENT_REPORT,
            defaultOfficerName = viewModel.currentUserName,
            canCreateSecurityDocuments = true,
            mediaUploadUnitId = UNIT_ALL_ACCESS,
            incidentTemplates = activeTemplates,
            onDismiss = { editingNotifArchive = null },
            onSave = { updated, previousAttachmentUrl ->
                viewModel.updateSecurityArchive(
                    archive = updated,
                    previousAttachmentUrl = previousAttachmentUrl,
                    appContext = context
                )
                editingNotifArchive = null
            }
        )
    }

    if (isSuperAdmin && deletingNotifArchive != null) {
        val target = deletingNotifArchive!!
        AlertDialog(
            onDismissRequest = { if (!isBusy) deletingNotifArchive = null },
            title = { Text("Hapus Laporan Kejadian?") },
            text = {
                Text(
                    "Laporan \"${target.title}\" (${ArchiveFileManager.formatIndonesianDate(target.eventDate)}) akan dihapus permanen dari semua perangkat."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSecurityArchive(target, context)
                        deletingNotifArchive = null
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("notif_confirm_delete_button")
                ) {
                    Text("Hapus Permanen")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingNotifArchive = null }) { Text("Batal") }
            }
        )
    }

    fullScreenNotifPhotoArchive?.let { photoTarget ->
        FullScreenPhotoViewerDialog(
            mediaUrl = photoTarget.attachmentUrl,
            caption = "${photoTarget.title} • ${ArchiveFileManager.formatIndonesianDate(photoTarget.eventDate)}",
            initialRotationDegrees = photoTarget.attachmentRotationDegrees,
            canSaveRotation = isSuperAdmin,
            onSaveRotation = { newDeg ->
                viewModel.updateSecurityArchive(
                    archive = photoTarget.copy(attachmentRotationDegrees = newDeg),
                    previousAttachmentUrl = photoTarget.attachmentUrl,
                    appContext = context
                )
                fullScreenNotifPhotoArchive = photoTarget.copy(attachmentRotationDegrees = newDeg)
            },
            onDismiss = { fullScreenNotifPhotoArchive = null },
            onExtractTextWithAi = {
                fullScreenNotifPhotoArchive = null
                viewModel.emitMessage("Gunakan tombol OCR di bar atas atau buka dari menu Arsip Keamanan.")
            }
        )
    }

    AiExtractTextDialog(
        state = quickOcrState,
        canModifyData = false,
        onDismiss = {
            quickOcrJob?.cancel()
            quickOcrState = AiExtractUiState.Idle
        },
        onRetry = {
            lastQuickOcrUri?.let { runQuickOfflineOcr(it) }
        },
        onInsertIntoPocketBook = { _, _ -> }
    )
}
