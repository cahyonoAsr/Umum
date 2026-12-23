package com.example

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.AuthorizedController
import com.example.data.DefaultOperationalUnits
import com.example.data.DocumentCategory
import com.example.data.EmergencyContact
import com.example.data.EmergencyContactCategory
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import com.example.data.IncidentTemplate
import com.example.data.RegistrationRequest
import com.example.data.RegistrationRequestStatus
import com.example.data.RichTextAlign
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveStatus
import com.example.data.SecurityArchiveType
import com.example.data.UiState
import com.example.ui.screens.AccessControlScreen
import com.example.ui.screens.AccountRegistrationScreen
import com.example.ui.screens.DocumentCategoryManagerDialog
import com.example.ui.screens.EmergencyContactsScreen
import com.example.ui.screens.FireAlarmScreen
import com.example.ui.screens.FullScreenWordTextEditor
import com.example.ui.screens.IncidentNotificationDialog
import com.example.ui.screens.SecurityArchiveScreen
import com.example.ui.screens.WordDocumentState
import com.example.ui.theme.SatpamRsmppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * TAHAP 2 — UI Test Menyeluruh (Jetpack Compose Test + Robolectric SDK 36)
 * Menguji seluruh alur antarmuka pengguna:
 * - M1: Pendaftaran Akun Google (validasi form, submit, status pending)
 * - M2: Kontrol Akses Admin (persetujuan pendaftaran & pemberian akses manual)
 * - M3: Editor Word Full-Screen (toolbar Office di atas: font, bold, italic, align center)
 * - M4: Zona Fire Alarm (pencarian & alarm darurat cepat)
 * - M5: Laporan Kejadian (isolasi tombol Admin vs User, templet Admin, tanpa upload foto/file,
 *       notifikasi baca/konfirmasi, serta Share WhatsApp, Edit & Hapus Admin)
 * - M6: Dokumen Keamanan (hanya Admin upload & kelola kategori; user lain hanya lihat & download)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-mdpi")
class RsmppComposeUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // =========================================================================
    // MODUL M1 — Pendaftaran Akun Google (Positive, Negative, Pending State)
    // =========================================================================

    @Test
    fun `UI_M1_accountRegistrationValidatesBlankAndSubmitsFilledForm`() {
        var submittedName = ""
        var submittedJob = ""
        var submittedUnitId = ""

        composeTestRule.setContent {
            SatpamRsmppTheme {
                AccountRegistrationScreen(
                    userEmail = "petugas.baru@gmail.com",
                    userName = "Andi Pratama",
                    ownRequestState = UiState.Success(null),
                    isBusy = false,
                    snackbarHostState = remember { SnackbarHostState() },
                    onSubmitRegistration = { name, job, unitId, _ ->
                        submittedName = name
                        submittedJob = job
                        submittedUnitId = unitId
                    },
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Negative: jobTitle masih kosong -> tombol daftar nonaktif
        composeTestRule.onNodeWithTag("registration_submit_button")
            .performScrollTo()
            .assertIsNotEnabled()

        // Positive: isi jabatan & pilih unit SATPAM -> tombol aktif dan mengirim data
        composeTestRule.onNodeWithTag("registration_job_input")
            .performScrollTo()
            .performTextInput("Anggota SATPAM")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_submit_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("Andi Pratama", submittedName)
        assertEquals("Anggota SATPAM", submittedJob)
        assertEquals(DefaultOperationalUnits.UNIT_SATPAM, submittedUnitId)
    }

    @Test
    fun `UI_M1_accountRegistrationDisplaysWaitingViewWhenPending`() {
        val pendingReq = RegistrationRequest(
            id = "petugas_gmail_com",
            email = "petugas@gmail.com",
            fullName = "Rizky Ramadhan",
            jobTitle = "Danru",
            requestedUnitId = DefaultOperationalUnits.UNIT_SATPAM,
            requestedUnitName = "SATPAM",
            status = RegistrationRequestStatus.PENDING.name
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                AccountRegistrationScreen(
                    userEmail = "petugas@gmail.com",
                    userName = "Rizky Ramadhan",
                    ownRequestState = UiState.Success(pendingReq),
                    isBusy = false,
                    snackbarHostState = remember { SnackbarHostState() },
                    onSubmitRegistration = { _, _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_waiting_view").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rizky Ramadhan", substring = true).assertIsDisplayed()
    }

    // =========================================================================
    // MODUL M2 — Kontrol Akses Admin (Approval Pendaftaran & Grant Manual)
    // =========================================================================

    @Test
    fun `UI_M2_accessControlApprovesPendingRequestAndGrantsManualAccess`() {
        var approvedId = ""
        var grantedEmail = ""
        var grantedCanEdit = false

        val pendingReq = RegistrationRequest(
            id = "req_1",
            email = "anggota1@gmail.com",
            fullName = "Dedi Kurniawan",
            jobTitle = "Anggota SATPAM",
            requestedUnitId = DefaultOperationalUnits.UNIT_SATPAM,
            requestedUnitName = "SATPAM",
            status = RegistrationRequestStatus.PENDING.name
        )
        val existingController = AuthorizedController(
            id = "danru_gmail_com",
            email = "danru@gmail.com",
            displayName = "Danru Shift 1",
            unitId = DefaultOperationalUnits.UNIT_SATPAM,
            canEdit = true
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                AccessControlScreen(
                    controllersState = UiState.Success(listOf(existingController)),
                    registrationRequestsState = UiState.Success(listOf(pendingReq)),
                    units = DefaultOperationalUnits.defaults(),
                    isBusy = false,
                    onGrantAccess = { email, _, _, _, canEdit ->
                        grantedEmail = email
                        grantedCanEdit = canEdit
                    },
                    onUpdateUnit = { _, _, _ -> },
                    onToggleAccess = { _, _ -> },
                    onRevokeAccess = {},
                    onApproveRegistration = { req, _, _, _ -> approvedId = req.id }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("pending_registration_card_req_1"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pending_registration_card_req_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("approve_registration_req_1").performClick()
        composeTestRule.waitForIdle()
        assertEquals("req_1", approvedId)

        // Manual grant form
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("grant_access_submit_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("grant_email_input").performTextInput("baru@gmail.com")
        composeTestRule.onNodeWithTag("grant_name_input").performTextInput("Petugas Baru")
        composeTestRule.onNodeWithTag("grant_can_edit_switch").performClick()
        composeTestRule.onNodeWithTag("grant_access_submit_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("baru@gmail.com", grantedEmail)
        assertTrue(grantedCanEdit)
    }

    // =========================================================================
    // MODUL M3 — Editor Word Full-Screen (Toolbar Office di Atas)
    // =========================================================================

    @Test
    fun `UI_M3_fullScreenWordEditorShowsTopOfficeToolbarAndSavesFormatting`() {
        var savedDoc: WordDocumentState? = null

        composeTestRule.setContent {
            SatpamRsmppTheme {
                FullScreenWordTextEditor(
                    editorTitle = "Uraian Laporan Kejadian",
                    initialState = WordDocumentState(text = ""),
                    onDismiss = {},
                    onSave = { savedDoc = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verifikasi toolbar Office berada di atas & terlihat (Font, Bold, Italic, Underline, Align Center)
        composeTestRule.onNodeWithTag("word_editor_top_ribbon").assertIsDisplayed()
        composeTestRule.onNodeWithTag("word_editor_font_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("word_editor_bold").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("word_editor_italic").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("word_editor_align_center").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("word_editor_canvas_input")
            .performTextInput("Kronologi kejadian di area parkir utara.")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("word_editor_save_button").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(savedDoc)
        assertEquals("Kronologi kejadian di area parkir utara.", savedDoc?.text)
        assertTrue(savedDoc?.bold == true)
        assertTrue(savedDoc?.italic == true)
        assertEquals(RichTextAlign.CENTER, savedDoc?.alignment)
    }

    // =========================================================================
    // MODUL M4 — Zona Fire Alarm & Tanggap Darurat
    // =========================================================================

    @Test
    fun `UI_M4_fireAlarmScreenFiltersZonesAndTriggersQuickEmergencyAlert`() {
        val floors = listOf(
            FireAlarmFloor(
                id = "fl_1",
                floorNumber = 1L,
                floorName = "Lantai 1 Gedung Utama",
                description = "Pos Satpam Lobby",
                zones = listOf(
                    FireAlarmZone(
                        zoneId = "z1",
                        zoneNumber = 1L,
                        zoneLabel = "ZONA 1",
                        rooms = listOf("Ruang IGD", "Ruang Farmasi"),
                        notes = "Hydrant di koridor barat"
                    )
                )
            )
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                FireAlarmScreen(
                    floorsState = UiState.Success(floors),
                    canModifyData = false,
                    isBusy = false,
                    onSeedInitialData = {},
                    onAddFloor = { _, _, _, _ -> },
                    onUpdateFloor = { _, _, _, _, _, _ -> },
                    onDeleteFloor = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Non-admin tidak boleh melihat FAB tambah lantai
        composeTestRule.onNodeWithTag("add_fire_floor_fab").assertDoesNotExist()

        // Pilih lantai & zona cepat -> kartu peringatan lokasi darurat muncul
        composeTestRule.onNodeWithTag("alarm_floor_chip_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("alarm_zone_chip_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("alarm_result_alert_card").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Ruang IGD", substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun `UI_M4_fireAlarmDisplaysOverallFloorZoneCountsAndEditsCountersViaStepper`() {
        var floors by mutableStateOf(
            listOf(
                FireAlarmFloor(
                    id = "fl_1",
                    floorNumber = 1L,
                    floorName = "LANTAI 1",
                    description = "Area IGD & Farmasi",
                    zones = listOf(
                        FireAlarmZone(
                            zoneId = "z1",
                            zoneNumber = 1L,
                            zoneLabel = "ZONA 1",
                            rooms = listOf("Ruang IGD"),
                            notes = "Dekat pintu barat",
                            aparCount = 0L,
                            hydrantCount = 1L,
                            evacuationRouteCount = 2L
                        ),
                        FireAlarmZone(
                            zoneId = "z2",
                            zoneNumber = 2L,
                            zoneLabel = "ZONA 2",
                            rooms = listOf("Farmasi"),
                            aparCount = 3L,
                            hydrantCount = 0L,
                            evacuationRouteCount = 1L
                        )
                    )
                ),
                FireAlarmFloor(
                    id = "fl_2",
                    floorNumber = 2L,
                    floorName = "LANTAI 2",
                    description = "Area ICU",
                    zones = listOf(
                        FireAlarmZone(
                            zoneId = "z3",
                            zoneNumber = 1L,
                            zoneLabel = "ZONA 1",
                            rooms = listOf("Ruang ICU"),
                            aparCount = 2L,
                            hydrantCount = 2L,
                            evacuationRouteCount = 1L
                        )
                    )
                )
            )
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                FireAlarmScreen(
                    floorsState = UiState.Success(floors),
                    canModifyData = true,
                    isBusy = false,
                    onSeedInitialData = {},
                    onAddFloor = { _, _, _, _ -> },
                    onUpdateFloor = { targetFloor, num, name, desc, updatedZones, _ ->
                        floors = floors.map { existing ->
                            if (existing.id == targetFloor.id) {
                                existing.copy(
                                    floorNumber = num,
                                    floorName = name,
                                    description = desc,
                                    zones = updatedZones
                                )
                            } else {
                                existing
                            }
                        }
                    },
                    onDeleteFloor = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Verifikasi total KESELURUHAN gedung awal: APAR=5, Hidran=3, Evakuasi=4
        composeTestRule.onNodeWithTag("fire_safety_overall_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overall_apar_count").assertTextEquals("5")
        composeTestRule.onNodeWithTag("overall_hydrant_count").assertTextEquals("3")
        composeTestRule.onNodeWithTag("overall_evacuation_count").assertTextEquals("4")

        // 2. Buka rincian PER LANTAI pada kartu rekap keseluruhan
        composeTestRule.onNodeWithTag("toggle_floor_recap_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recap_floor_apar_fl_1").assertTextEquals("3")
        composeTestRule.onNodeWithTag("recap_floor_hydrant_fl_1").assertTextEquals("1")
        composeTestRule.onNodeWithTag("recap_floor_evac_fl_1").assertTextEquals("3")
        composeTestRule.onNodeWithTag("recap_floor_apar_fl_2").assertTextEquals("2")
        composeTestRule.onNodeWithTag("recap_floor_hydrant_fl_2").assertTextEquals("2")
        composeTestRule.onNodeWithTag("recap_floor_evac_fl_2").assertTextEquals("1")

        // Tutup kembali rincian agar scroll pendek & cepat
        composeTestRule.onNodeWithTag("toggle_floor_recap_button").performClick()
        composeTestRule.waitForIdle()

        // 3. Scroll ke Lantai 1 -> awalnya SEMUA dropdown lantai tertutup (tidak ada yang terkunci terbuka)
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("fire_floor_card_fl_1"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("zone_card_z1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("zone_card_z3").assertDoesNotExist()
        composeTestRule.onNodeWithTag("floor_fl_1_apar_badge", useUnmergedTree = true)
            .assertTextContains("APAR: 3", substring = true)

        // Buka dropdown Lantai 1 -> scroll agar zona 1 terlihat penuh (tidak tertutup FAB bawah)
        composeTestRule.onNodeWithTag("fire_floor_header_fl_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("fire_floor_card_fl_2"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("zone_z1_apar_badge", useUnmergedTree = true)
            .assertTextContains("APAR: 0", substring = true)

        // 4. Buka dialog Edit Zona 1 -> uji negative clamp (tombol minus APAR nonaktif di 0), lalu tambah hitungan
        composeTestRule.onNodeWithTag("edit_zone_z1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("zone_apar_minus").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("zone_apar_plus").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("zone_apar_plus").performClick()
        composeTestRule.onNodeWithTag("zone_hydrant_plus").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("zone_evac_plus").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("zone_editor_save_button").performClick()
        composeTestRule.waitForIdle()

        // 5. Verifikasi seluruh hitungan Zona, Lantai 1, dan Keseluruhan langsung ter-update otomatis!
        composeTestRule.onNodeWithTag("zone_z1_apar_badge", useUnmergedTree = true)
            .assertTextContains("APAR: 2", substring = true)
        composeTestRule.onNodeWithTag("zone_z1_hydrant_badge", useUnmergedTree = true)
            .assertTextContains("Hidran: 2", substring = true)
        composeTestRule.onNodeWithTag("zone_z1_evac_badge", useUnmergedTree = true)
            .assertTextContains("Evakuasi: 3", substring = true)
        composeTestRule.onNodeWithTag("floor_fl_1_apar_badge", useUnmergedTree = true)
            .assertTextContains("APAR: 5", substring = true)

        // Tutup kembali dropdown Lantai 1 -> pastikan bisa ditutup semua tanpa ada yang terbuka terus
        composeTestRule.onNodeWithTag("fire_floor_header_fl_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("zone_card_z1").assertDoesNotExist()

        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("fire_safety_overall_summary_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("overall_apar_count").assertTextEquals("7")
        composeTestRule.onNodeWithTag("overall_hydrant_count").assertTextEquals("4")
        composeTestRule.onNodeWithTag("overall_evacuation_count").assertTextEquals("5")

        // 6. Verifikasi panel Cek Cepat Lokasi Alarm juga menampilkan hitungan zona terpilih
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("alarm_floor_chip_1"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("alarm_floor_chip_1").performClick()
        composeTestRule.onNodeWithTag("alarm_zone_chip_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("alert_zone_apar_badge", useUnmergedTree = true)
            .assertTextContains("APAR: 2", substring = true)
    }

    // =========================================================================
    // MODUL M5 — Laporan Kejadian: User Biasa vs Admin (Templet, Tanpa Upload, Share WA/Edit/Hapus)
    // =========================================================================

    @Test
    fun `UI_M5_regularUserIncidentEditorHasAdminTemplateAndNoPhotoOrFileUpload`() {
        val incident = SecurityArchive(
            id = "inc_1",
            archiveType = SecurityArchiveType.INCIDENT_REPORT.name,
            title = "Lampu Parkir Padam",
            eventDate = "2026-12-21",
            eventTime = "19:30",
            officerName = "Slamet"
        )
        val adminTemplate = IncidentTemplate(
            id = "tpl_patroli",
            templateName = "Templet Patroli Malam",
            defaultTitle = "Laporan Patroli Shift Malam",
            defaultLocation = "Area Parkir Timur",
            defaultStatus = SecurityArchiveStatus.SELESAI.name,
            bodyTemplate = "1. Situasi Umum:\n2. Tindak Lanjut:"
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                SecurityArchiveScreen(
                    archivesState = UiState.Success(listOf(incident)),
                    incidentTemplatesState = UiState.Success(listOf(adminTemplate)),
                    documentCategoriesState = UiState.Success(emptyList()),
                    canModifyData = false,
                    canCreateIncidentReports = true,
                    hasSecurityDocumentAccess = true,
                    defaultOfficerName = "Slamet",
                    isBusy = false,
                    onAddArchive = {},
                    onUpdateArchive = { _, _ -> },
                    onDeleteArchive = {},
                    onNotify = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // User biasa TIDAK melihat tombol kelola templet, Share WA, Edit, atau Hapus di kartu laporan
        composeTestRule.onNodeWithTag("manage_incident_templates_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("archive_share_wa_inc_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("archive_edit_inc_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("archive_delete_inc_1").assertDoesNotExist()

        // Buka form buat laporan kejadian -> templet admin tersedia, upload foto & upload file DIHAPUS
        composeTestRule.onNodeWithTag("archive_add_fab").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("archive_editor_template_section")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_template_chip_tpl_patroli").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("archive_editor_title_input").performScrollTo()
        composeTestRule.onNodeWithText("Laporan Patroli Shift Malam").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_upload_photo_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("archive_upload_doc_button").assertDoesNotExist()
    }

    @Test
    fun `UI_M5_adminSeesShareWhatsAppEditDeleteOnIncidentCardsAndDetailDialog`() {
        var deletedId = ""
        val incident = SecurityArchive(
            id = "inc_admin_1",
            archiveType = SecurityArchiveType.INCIDENT_REPORT.name,
            title = "Kendaraan Menghalangi Ambulans",
            eventDate = "2026-12-21",
            eventTime = "08:45",
            location = "Akses IGD",
            officerName = "Agus",
            description = "Sudah diarahkan pindah ke area parkir barat."
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                SecurityArchiveScreen(
                    archivesState = UiState.Success(listOf(incident)),
                    incidentTemplatesState = UiState.Success(emptyList()),
                    documentCategoriesState = UiState.Success(emptyList()),
                    canModifyData = true,
                    canCreateIncidentReports = true,
                    hasSecurityDocumentAccess = true,
                    defaultOfficerName = "Admin RSMPP",
                    isBusy = false,
                    onAddArchive = {},
                    onUpdateArchive = { _, _ -> },
                    onDeleteArchive = { deletedId = it.id },
                    onNotify = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Admin melihat tombol kelola templet + Share WA + Edit + Hapus langsung di kartu laporan
        composeTestRule.onNodeWithTag("manage_incident_templates_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("security_archive_list")
            .performScrollToNode(hasTestTag("archive_card_inc_admin_1"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("archive_share_wa_inc_admin_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_edit_inc_admin_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_delete_inc_admin_1").assertIsDisplayed()

        // Klik kartu untuk membuka Detail Dialog -> tombol Share WA, Edit, Hapus, Baca & Konfirmasi muncul
        composeTestRule.onNodeWithTag("archive_card_inc_admin_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("archive_detail_share_wa_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_detail_edit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_detail_delete_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Konfirmasi hapus memanggil onDeleteArchive
        composeTestRule.onNodeWithTag("archive_confirm_delete_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("inc_admin_1", deletedId)
    }

    @Test
    fun `UI_M5_incidentNotificationDialogTriggersReadConfirmShareEditDelete`() {
        var markedRead = false
        var confirmed = false
        var sharedWa = false
        var edited = false
        var deleted = false

        val report = SecurityArchive(
            id = "inc_notif_1",
            archiveType = SecurityArchiveType.INCIDENT_REPORT.name,
            title = "Alarm Pintu Darurat Berbunyi",
            eventDate = "2026-12-21",
            eventTime = "14:10",
            officerName = "Hendra",
            readByAdmin = false,
            adminConfirmed = false
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                IncidentNotificationDialog(
                    incidentReports = listOf(report),
                    isBusy = false,
                    onMarkRead = { _, read -> markedRead = read },
                    onConfirm = { confirmed = true },
                    onOpenDetail = {},
                    onEdit = { edited = true },
                    onDelete = { deleted = true },
                    onShareWhatsApp = { sharedWa = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("incident_notification_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_read_button_inc_notif_1").performClick()
        composeTestRule.onNodeWithTag("confirm_incident_button_inc_notif_1").performClick()
        composeTestRule.onNodeWithTag("notif_share_wa_inc_notif_1").performClick()
        composeTestRule.onNodeWithTag("notif_edit_inc_notif_1").performClick()
        composeTestRule.onNodeWithTag("notif_delete_inc_notif_1").performClick()
        composeTestRule.waitForIdle()

        assertTrue(markedRead)
        assertTrue(confirmed)
        assertTrue(sharedWa)
        assertTrue(edited)
        assertTrue(deleted)
    }

    // =========================================================================
    // MODUL M6 — Dokumen Keamanan (Non-Admin Read/Download Only vs Admin Upload & Kategori)
    // =========================================================================

    @Test
    fun `UI_M6_nonAdminCanViewAndDownloadDocumentsButCannotUploadOrManageCategories`() {
        val doc = SecurityArchive(
            id = "doc_1",
            archiveType = SecurityArchiveType.SECURITY_DOCUMENT.name,
            title = "SOP Penerimaan Tamu VIP",
            eventDate = "2026-12-20",
            documentSubCategory = "SOP & Instruksi Kerja",
            attachmentUrl = "data:text/plain;base64,SGVsbG8=",
            attachmentFileName = "sop_tamu.txt",
            attachmentMimeType = "text/plain"
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                SecurityArchiveScreen(
                    archivesState = UiState.Success(listOf(doc)),
                    incidentTemplatesState = UiState.Success(emptyList()),
                    documentCategoriesState = UiState.Success(
                        listOf(DocumentCategory(id = "cat_1", name = "SOP & Instruksi Kerja", sortOrder = 1L))
                    ),
                    canModifyData = false,
                    canCreateIncidentReports = true,
                    hasSecurityDocumentAccess = true,
                    defaultOfficerName = "Petugas Parkir",
                    isBusy = false,
                    onAddArchive = {},
                    onUpdateArchive = { _, _ -> },
                    onDeleteArchive = {},
                    onNotify = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Pindah ke tab Dokumen
        composeTestRule.onNodeWithTag("archive_tab_document").performClick()
        composeTestRule.waitForIdle()

        // Non-admin TIDAK melihat FAB upload dokumen, tombol kelola kategori, edit, atau hapus
        composeTestRule.onNodeWithTag("archive_add_fab").assertDoesNotExist()
        composeTestRule.onNodeWithTag("manage_document_categories_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("archive_edit_doc_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("archive_delete_doc_1").assertDoesNotExist()

        // Namun bisa membuka detail dokumen & melihat tombol Download
        composeTestRule.onNodeWithTag("security_archive_list")
            .performScrollToNode(hasTestTag("archive_card_doc_1"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("archive_card_doc_1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("archive_detail_download_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h470dp-mdpi")
    fun `UI_M6_adminCanUploadDocumentsWithPhotoAndFileAndManageDynamicCategories`() {
        var addedCategoryName = ""

        composeTestRule.setContent {
            SatpamRsmppTheme {
                SecurityArchiveScreen(
                    archivesState = UiState.Success(emptyList()),
                    incidentTemplatesState = UiState.Success(emptyList()),
                    documentCategoriesState = UiState.Success(
                        listOf(DocumentCategory(id = "cat_1", name = "SOP / Kebijakan", sortOrder = 1L))
                    ),
                    canModifyData = true,
                    canCreateIncidentReports = true,
                    hasSecurityDocumentAccess = true,
                    defaultOfficerName = "Admin",
                    isBusy = false,
                    onAddArchive = {},
                    onUpdateArchive = { _, _ -> },
                    onDeleteArchive = {},
                    onAddDocumentCategory = { name, _ -> addedCategoryName = name },
                    onNotify = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Buka tab Dokumen -> klik tombol Kelola Kategori Dokumen
        composeTestRule.onNodeWithTag("archive_tab_document").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("manage_document_categories_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("document_category_manager_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_cat_item_cat_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_cat_add_button").performClick()
        composeTestRule.waitForIdle()

        // Negative: nama kategori kosong -> tombol simpan nonaktif
        composeTestRule.onNodeWithTag("doc_cat_save_button").assertIsNotEnabled()

        // Positive: isi nama kategori baru -> simpan memanggil callback
        composeTestRule.onNodeWithTag("doc_cat_name_input").performTextReplacement("Inventaris HT & Kunci")
        composeTestRule.onNodeWithTag("doc_cat_save_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals("Inventaris HT & Kunci", addedCategoryName)
    }

    @Test
    fun `UI_M6_adminDocumentEditorRetainsPhotoAndFileUploadButtons`() {
        composeTestRule.setContent {
            SatpamRsmppTheme {
                SecurityArchiveScreen(
                    archivesState = UiState.Success(emptyList()),
                    incidentTemplatesState = UiState.Success(emptyList()),
                    documentCategoriesState = UiState.Success(
                        listOf(DocumentCategory(id = "cat_1", name = "Jadwal Dinas & Shift", sortOrder = 1L))
                    ),
                    canModifyData = true,
                    canCreateIncidentReports = true,
                    hasSecurityDocumentAccess = true,
                    defaultOfficerName = "Admin",
                    isBusy = false,
                    onAddArchive = {},
                    onUpdateArchive = { _, _ -> },
                    onDeleteArchive = {},
                    onNotify = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("archive_tab_document").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("manage_document_categories_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_add_fab").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Untuk Dokumen Keamanan, Admin TETAP memiliki upload Foto & PDF/Dokumen!
        composeTestRule.onNodeWithTag("archive_upload_photo_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_upload_doc_button").performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // MODUL M9 — Kontak Penting & Darurat (Damkar, Polsek, Medis, PLN, Internal)
    // =========================================================================

    @Test
    fun `UI_M9_nonAdminFiltersAndSearchesEmergencyContactsWithoutAdminControls`() {
        val contacts = listOf(
            EmergencyContact(
                id = "c_damkar",
                name = "Pemadam Kebakaran (Damkar)",
                phoneNumber = "113",
                category = EmergencyContactCategory.DARURAT.name,
                unitOrAgency = "Damkar Patrol",
                pinned = true,
                sortOrder = 1L
            ),
            EmergencyContact(
                id = "c_polsek",
                name = "Polsek Patrol",
                phoneNumber = "110",
                alternatePhone = "0812-3456-7890",
                category = EmergencyContactCategory.KEAMANAN.name,
                unitOrAgency = "Polres Indramayu",
                pinned = true,
                sortOrder = 2L
            )
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                EmergencyContactsScreen(
                    contactsState = UiState.Success(contacts),
                    canModifyData = false,
                    isBusy = false,
                    onSeedDefaultContacts = {},
                    onAddContact = { _, _, _, _, _, _, _, _, _ -> },
                    onUpdateContact = { _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteContact = {},
                    onNotify = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Non-admin TIDAK melihat FAB tambah, edit, atau hapus
        composeTestRule.onNodeWithTag("add_contact_fab").assertDoesNotExist()
        composeTestRule.onNodeWithTag("contact_edit_c_damkar").assertDoesNotExist()
        composeTestRule.onNodeWithTag("contact_delete_c_damkar").assertDoesNotExist()

        // Kartu Damkar tampil dengan tombol Telepon & Salin, tanpa WA (shortcode 113)
        composeTestRule.onNodeWithTag("emergency_contacts_list")
            .performScrollToNode(hasTestTag("contact_card_c_damkar"))
        composeTestRule.onNodeWithTag("contact_call_c_damkar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contact_copy_c_damkar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contact_wa_c_damkar").assertDoesNotExist()

        // Filter kategori KEAMANAN -> hanya Polsek tampil dan tombol WA tersedia (nomor HP cadangan)
        composeTestRule.onNodeWithTag("emergency_contacts_list")
            .performScrollToNode(hasTestTag("contact_filter_ALL"))
        composeTestRule.onNodeWithTag("contact_filter_KEAMANAN").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("emergency_contacts_list")
            .performScrollToNode(hasTestTag("contact_card_c_polsek"))
        composeTestRule.onNodeWithTag("contact_card_c_polsek").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contact_wa_c_polsek").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contact_card_c_damkar").assertDoesNotExist()

        // Pencarian teks
        composeTestRule.onNodeWithTag("emergency_contacts_list")
            .performScrollToNode(hasTestTag("contact_search_input"))
        composeTestRule.onNodeWithTag("contact_search_input").performTextReplacement("tidak-ada")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contact_reset_filter_button").assertIsDisplayed()
    }

    @Test
    fun `UI_M9_adminAddsAndValidatesEmergencyContactInEditorDialog`() {
        var capturedName = ""
        var capturedPhone = ""
        var capturedCategory: EmergencyContactCategory? = null
        var seeded = false

        composeTestRule.setContent {
            SatpamRsmppTheme {
                EmergencyContactsScreen(
                    contactsState = UiState.Success(emptyList()),
                    canModifyData = true,
                    isBusy = false,
                    onSeedDefaultContacts = { seeded = true },
                    onAddContact = { name, phone, _, cat, _, _, _, _, _ ->
                        capturedName = name
                        capturedPhone = phone
                        capturedCategory = cat
                    },
                    onUpdateContact = { _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteContact = {},
                    onNotify = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Saat kosong, admin melihat tombol Muat Daftar Kontak Darurat Standar
        composeTestRule.onNodeWithTag("seed_contacts_button").assertIsDisplayed().performClick()
        assertTrue(seeded)

        // Buka dialog tambah kontak
        composeTestRule.onNodeWithTag("add_contact_fab").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("contact_editor_dialog").assertIsDisplayed()
        // Negative: nama & nomor kosong -> tombol simpan nonaktif
        composeTestRule.onNodeWithTag("contact_save_button").assertIsNotEnabled()

        // Positive: isi nama, nomor, pilih kategori KEAMANAN -> simpan memanggil callback
        composeTestRule.onNodeWithTag("contact_name_input").performTextReplacement("Polsek Patrol Indramayu")
        composeTestRule.onNodeWithTag("contact_phone_input").performTextReplacement("0234-611110")
        composeTestRule.onNodeWithTag("contact_cat_KEAMANAN").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("contact_save_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals("Polsek Patrol Indramayu", capturedName)
        assertEquals("0234-611110", capturedPhone)
        assertEquals(EmergencyContactCategory.KEAMANAN, capturedCategory)
    }

    @Test
    fun `UI_M4_fireAlarmQuickLocatorShowsSharePhotoWhatsAppButtonAndTriggersCallback`() {
        var sharedFloorName = ""
        var sharedZoneLabel = ""
        val floor1 = FireAlarmFloor(
            id = "fl_1",
            floorNumber = 1L,
            floorName = "LANTAI 1",
            zones = listOf(
                FireAlarmZone(
                    zoneId = "z_1",
                    zoneNumber = 1L,
                    zoneLabel = "ZONA 1",
                    rooms = listOf("HD", "GIZI", "LOKER", "OK IGD"),
                    notes = "1. Apar Di dalam Gizi\n2. Apar Depan lift Belakang",
                    aparCount = 2L,
                    hydrantCount = 1L,
                    evacuationRouteCount = 0L
                )
            )
        )

        composeTestRule.setContent {
            SatpamRsmppTheme {
                FireAlarmScreen(
                    floorsState = UiState.Success(listOf(floor1)),
                    canModifyData = false,
                    isBusy = false,
                    onSeedInitialData = {},
                    onAddFloor = { _, _, _, _ -> },
                    onUpdateFloor = { _, _, _, _, _, _ -> },
                    onDeleteFloor = {},
                    onShareAlertPhotoToWhatsApp = { floor, zone ->
                        sharedFloorName = floor.floorName
                        sharedZoneLabel = zone.zoneLabel
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Scroll ke kartu Cek Cepat -> pilih ZONA 1 -> kartu merah darurat dan tombol Kirim Foto ke WhatsApp muncul
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("alarm_zone_chip_1"))
        composeTestRule.onNodeWithTag("alarm_zone_chip_1").performClick()
        composeTestRule.waitForIdle()

        // Scroll agar bagian bawah kartu merah (tombol Kirim Foto ke WhatsApp) terlihat penuh
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("fire_alarm_search_input"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("alarm_result_alert_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("alarm_share_photo_wa_button")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("LANTAI 1", sharedFloorName)
        assertEquals("ZONA 1", sharedZoneLabel)
    }
}
