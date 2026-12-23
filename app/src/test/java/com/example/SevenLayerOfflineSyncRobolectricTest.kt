package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Base64
import androidx.compose.ui.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ApprovalSignature
import com.example.data.ContentBlock
import com.example.data.DefaultOperationalUnits
import com.example.data.EmergencyContact
import com.example.data.EmergencyContactCategory
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import com.example.data.FireSafetyInventorySummary
import com.example.data.OperationalUnit
import com.example.data.OriginalPhotoStore
import com.example.data.PocketBookSection
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveType
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UserAccessProfile
import com.example.data.UserAccessRole
import com.example.data.local.CachedAccessProfileEntity
import com.example.data.local.CachedApprovalSignatureEntity
import com.example.data.local.CachedEmergencyContactEntity
import com.example.data.local.CachedFireAlarmFloorEntity
import com.example.data.local.CachedOperationalUnitEntity
import com.example.data.local.CachedPocketBookSectionEntity
import com.example.data.local.CachedSecurityArchiveEntity
import com.example.data.local.MemoryL1Cache
import com.example.data.local.SevenLayerDao
import com.example.data.local.SevenLayerDatabase
import com.example.data.local.SevenLayerJsonCodec
import com.example.data.local.SyncJournalEntity
import android.net.Uri
import com.example.util.ArchiveFileManager
import com.example.util.FireAlarmAlertImageGenerator
import com.example.util.MediaHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * TAHAP 1 & 2 — Pengujian Database 7-Lapis (Room SQLite + L1 RAM Cache + Write-Ahead Sync Journal),
 * Isolasi Data Per-Akun & Per-Unit, Share WhatsApp Intent, Sanitasi File, dan Media Helper
 * menggunakan Robolectric (SDK 36).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SevenLayerOfflineSyncRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: SevenLayerDatabase
    private lateinit var dao: SevenLayerDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, SevenLayerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.sevenLayerDao()
        MemoryL1Cache.clearAll()
    }

    @After
    fun tearDown() {
        database.close()
        MemoryL1Cache.clearAll()
    }

    // =========================================================================
    // MODUL M8 — Lapis 1 (RAM Hot Cache) & JSON Codec
    // =========================================================================

    @Test
    fun `M8_positive_memoryL1CacheStoresRetrievesTracksMetricsAndClearsCleanly`() {
        val initialHits = MemoryL1Cache.hitCount()
        val initialWrites = MemoryL1Cache.writeCount()

        val profile = UserAccessProfile(
            role = UserAccessRole.SUPER_ADMIN,
            isRegistered = true,
            assignedUnitId = UNIT_ALL_ACCESS,
            isLoaded = true
        )
        MemoryL1Cache.putAccessProfile("uid_admin", profile)
        MemoryL1Cache.putOperationalUnits("all", DefaultOperationalUnits.defaults())
        MemoryL1Cache.putSecurityArchives("all", listOf(SecurityArchive(id = "a1", title = "Laporan 1")))

        assertEquals(profile, MemoryL1Cache.getAccessProfile("uid_admin"))
        assertEquals(3, MemoryL1Cache.getOperationalUnits("all")?.size)
        assertEquals(1, MemoryL1Cache.getSecurityArchives("all")?.size)
        assertNull(MemoryL1Cache.getAccessProfile("missing_uid"))

        assertEquals(initialHits + 3, MemoryL1Cache.hitCount())
        assertEquals(initialWrites + 3, MemoryL1Cache.writeCount())
        assertEquals(5, MemoryL1Cache.totalCachedEntries()) // 1 profile + 3 units + 1 archive

        MemoryL1Cache.clearAll()
        assertEquals(0, MemoryL1Cache.totalCachedEntries())
        assertNull(MemoryL1Cache.getAccessProfile("uid_admin"))
    }

    @Test
    fun `M8_positive_and_negative_sevenLayerJsonCodecRoundTripAndCorruptFallback`() {
        val blocks = listOf(
            ContentBlock(
                blockId = "b1",
                type = "TEXT",
                text = "SOP Serah Terima",
                fontFamily = "SERIF",
                fontSizeSp = 18L,
                bold = true,
                italic = true,
                underlined = true,
                alignment = "CENTER",
                textColorHex = "#0B2545",
                highlightHex = "#FEF3C7",
                bulletStyle = "NUMBERED"
            ),
            ContentBlock(
                blockId = "b2",
                type = "PHOTO",
                mediaUrl = "rsmpp-media://photo_99",
                caption = "Foto Pos Utama",
                rotationDegrees = 90L
            )
        )
        val encodedBlocks = SevenLayerJsonCodec.encodeBlocks(blocks)
        assertEquals(blocks, SevenLayerJsonCodec.decodeBlocks(encodedBlocks))

        // Corrupt JSON must degrade safely to emptyList without throwing
        assertTrue(SevenLayerJsonCodec.decodeBlocks("{corrupt_json").isEmpty())
        assertTrue(SevenLayerJsonCodec.decodeBlocks("   ").isEmpty())

        val zones = listOf(
            FireAlarmZone(
                zoneId = "z1",
                zoneNumber = 1L,
                zoneLabel = "ZONA 1",
                rooms = listOf("IGD", "Triase"),
                notes = "APAR di pilar A"
            )
        )
        val encodedZones = SevenLayerJsonCodec.encodeZones(zones)
        assertEquals(zones, SevenLayerJsonCodec.decodeZones(encodedZones))
        assertTrue(SevenLayerJsonCodec.decodeZones("not-json").isEmpty())
    }

    // =========================================================================
    // MODUL M8 — Lapis 2 (Room SQLite): Isolasi Laporan Kejadian Antar Akun & Unit
    // =========================================================================

    @Test
    fun `M8_M5_positive_daoIsolatesIncidentReportsPerAccountWhileSharingSecurityDocuments`() = runTest {
        val reportUserA = SecurityArchive(
            id = "inc_a",
            archiveType = SecurityArchiveType.INCIDENT_REPORT.name,
            title = "Laporan Pribadi Petugas A",
            eventDate = "2026-12-20",
            eventTime = "10:00",
            createdBy = "uid_user_a",
            reporterEmail = "usera@gmail.com"
        )
        val reportUserB = SecurityArchive(
            id = "inc_b",
            archiveType = SecurityArchiveType.INCIDENT_REPORT.name,
            title = "Laporan Rahasia Petugas B",
            eventDate = "2026-12-21",
            eventTime = "11:00",
            createdBy = "uid_user_b",
            reporterEmail = "userb@gmail.com"
        )
        val sharedDoc = SecurityArchive(
            id = "doc_sop_1",
            archiveType = SecurityArchiveType.SECURITY_DOCUMENT.name,
            title = "SOP Keamanan RSMPP",
            eventDate = "2026-12-19",
            eventTime = "08:00",
            createdBy = "uid_admin"
        )

        dao.replaceAllSecurityArchives(
            listOf(reportUserA, reportUserB, sharedDoc).map(CachedSecurityArchiveEntity::fromDomain)
        )

        // Super Admin query sees ALL 3 records
        assertEquals(3, dao.getAllSecurityArchives().size)

        // User A (registered with document access) sees ONLY User A's incident + shared document, NEVER User B's incident!
        val userAVisible = dao.getIsolatedSecurityArchives(
            userUid = "uid_user_a",
            includeSecurityDocuments = true
        ).map { it.id }
        assertEquals(listOf("inc_a", "doc_sop_1"), userAVisible)
        assertFalse("User A must never see User B incident report", userAVisible.contains("inc_b"))

        // User B without document access sees ONLY User B's incident
        val userBOnlyIncidents = dao.getIsolatedSecurityArchives(
            userUid = "uid_user_b",
            includeSecurityDocuments = false
        ).map { it.id }
        assertEquals(listOf("inc_b"), userBOnlyIncidents)
    }

    @Test
    fun `M8_M2_positive_daoIsolatesPocketBookByUnitAndPreservesOtherUnitsOnReplace`() = runTest {
        val satpamSection = PocketBookSection(
            id = "sec_satpam",
            title = "SOP Patroli Satpam",
            unitId = DefaultOperationalUnits.UNIT_SATPAM,
            sortOrder = 1L,
            blocks = listOf(ContentBlock(blockId = "b1", text = "Keliling setiap 2 jam"))
        )
        val parkirSection = PocketBookSection(
            id = "sec_parkir",
            title = "SOP Gerbang Parkir",
            unitId = DefaultOperationalUnits.UNIT_PARKIR,
            sortOrder = 1L,
            blocks = listOf(ContentBlock(blockId = "b2", text = "Cek karcis keluar"))
        )

        dao.upsertPocketBookSections(
            listOf(
                CachedPocketBookSectionEntity.fromDomain(satpamSection),
                CachedPocketBookSectionEntity.fromDomain(parkirSection)
            )
        )

        // Replace only UNIT_SATPAM sections -> UNIT_PARKIR must remain untouched!
        val updatedSatpam = satpamSection.copy(id = "sec_satpam_v2", title = "SOP Patroli Satpam v2")
        dao.replacePocketBookSectionsForUnit(
            DefaultOperationalUnits.UNIT_SATPAM,
            listOf(CachedPocketBookSectionEntity.fromDomain(updatedSatpam))
        )

        val satpamRows = dao.getPocketBookSectionsByUnit(DefaultOperationalUnits.UNIT_SATPAM)
        val parkirRows = dao.getPocketBookSectionsByUnit(DefaultOperationalUnits.UNIT_PARKIR)

        assertEquals(1, satpamRows.size)
        assertEquals("SOP Patroli Satpam v2", satpamRows.first().toDomain().title)
        assertEquals(1, parkirRows.size)
        assertEquals("SOP Gerbang Parkir", parkirRows.first().toDomain().title)
    }

    @Test
    fun `M8_positive_daoPersistsAccessProfileFireAlarmFloorsSignaturesAndClearsAll`() = runTest {
        val profile = UserAccessProfile(
            role = UserAccessRole.AUTHORIZED_CONTROLLER,
            isRegistered = true,
            assignedUnitId = DefaultOperationalUnits.UNIT_SATPAM,
            isLoaded = true
        )
        dao.upsertAccessProfile(CachedAccessProfileEntity.fromDomain("uid_1", "danru@gmail.com", profile))
        assertEquals(profile, dao.getAccessProfile("uid_1")?.toDomain())

        val floor = FireAlarmFloor(
            id = "fl_1",
            floorNumber = 1L,
            floorName = "Lantai 1 IGD",
            zones = listOf(FireAlarmZone(zoneId = "z1", zoneNumber = 1L, zoneLabel = "ZONA 1", rooms = listOf("IGD")))
        )
        dao.replaceAllFireAlarmFloors(listOf(CachedFireAlarmFloorEntity.fromDomain(floor)))
        assertEquals("Lantai 1 IGD", dao.getAllFireAlarmFloors().first().toDomain().floorName)
        assertEquals(listOf("IGD"), dao.getAllFireAlarmFloors().first().toDomain().zones.first().rooms)

        val sig = ApprovalSignature(id = "sig_1", rank = 1L, roleTitle = "Ka. Unit Umum", signerName = "Bpk. H. Ahmad")
        dao.replaceAllApprovalSignatures(listOf(CachedApprovalSignatureEntity.fromDomain(sig)))
        assertEquals(1, dao.countApprovalSignatures())

        dao.replaceAllOperationalUnits(DefaultOperationalUnits.defaults().map(CachedOperationalUnitEntity::fromDomain))
        assertEquals(3, dao.countOperationalUnits())

        dao.clearAllCachedData()
        assertNull(dao.getAccessProfile("uid_1"))
        assertEquals(0, dao.countOperationalUnits())
        assertEquals(0, dao.countFireAlarmFloors())
        assertEquals(0, dao.countApprovalSignatures())
    }

    @Test
    fun `M4_M8_positive_and_edge_roomPersistsFireSafetyCountersAndHandlesLegacyJson`() = runTest {
        val floors = listOf(
            FireAlarmFloor(
                id = "fl_1",
                floorNumber = 1L,
                floorName = "LANTAI 1",
                zones = listOf(
                    FireAlarmZone(
                        zoneId = "l1_z1",
                        zoneNumber = 1L,
                        zoneLabel = "ZONA 1",
                        rooms = listOf("IGD", "Triase"),
                        notes = "APAR pilar IGD",
                        aparCount = 4L,
                        hydrantCount = 1L,
                        evacuationRouteCount = 2L
                    ),
                    FireAlarmZone(
                        zoneId = "l1_z2",
                        zoneNumber = 2L,
                        zoneLabel = "ZONA 2",
                        rooms = listOf("Farmasi"),
                        aparCount = 2L,
                        hydrantCount = 1L,
                        evacuationRouteCount = 1L
                    )
                )
            ),
            FireAlarmFloor(
                id = "fl_2",
                floorNumber = 2L,
                floorName = "LANTAI 2",
                zones = listOf(
                    FireAlarmZone(
                        zoneId = "l2_z1",
                        zoneNumber = 1L,
                        zoneLabel = "ZONA 1",
                        rooms = listOf("ICU"),
                        aparCount = 3L,
                        hydrantCount = 2L,
                        evacuationRouteCount = 2L
                    )
                )
            )
        )

        dao.replaceAllFireAlarmFloors(floors.map(CachedFireAlarmFloorEntity::fromDomain))
        val restored = dao.getAllFireAlarmFloors().map { it.toDomain() }

        assertEquals(2, restored.size)
        // Per-Zone restored accurately
        val restoredZ1 = restored[0].zones[0]
        assertEquals(4L, restoredZ1.aparCount)
        assertEquals(1L, restoredZ1.hydrantCount)
        assertEquals(2L, restoredZ1.evacuationRouteCount)
        // Per-Floor sums restored accurately
        assertEquals(6L, restored[0].totalAparCount)
        assertEquals(2L, restored[0].totalHydrantCount)
        assertEquals(3L, restored[0].totalEvacuationRouteCount)
        assertEquals(3L, restored[1].totalAparCount)
        // Overall summary restored accurately
        val summary = FireSafetyInventorySummary.fromFloors(restored)
        assertEquals(9L, summary.totalApar)
        assertEquals(4L, summary.totalHydrant)
        assertEquals(5L, summary.totalEvacuationRoutes)
        assertEquals(18L, summary.grandTotalAssets)

        // Legacy Room JSON without counter keys must default cleanly to 0L, and negative/huge clamped
        val legacyJson = """[{"zoneId":"old_1","zoneNumber":1,"zoneLabel":"ZONA 1","rooms":["Lobby"],"notes":"Lama"},{"zoneId":"edge_2","zoneNumber":2,"zoneLabel":"ZONA 2","rooms":[],"notes":"","aparCount":-9,"hydrantCount":1200,"evacuationRouteCount":3}]"""
        val decodedLegacy = SevenLayerJsonCodec.decodeZones(legacyJson)
        assertEquals(2, decodedLegacy.size)
        assertEquals(0L, decodedLegacy[0].aparCount)
        assertEquals(0L, decodedLegacy[0].hydrantCount)
        assertEquals(0L, decodedLegacy[0].evacuationRouteCount)
        assertEquals(0L, decodedLegacy[1].aparCount)
        assertEquals(999L, decodedLegacy[1].hydrantCount)
        assertEquals(3L, decodedLegacy[1].evacuationRouteCount)
    }

    // =========================================================================
    // MODUL M8 — Lapis 4 (Write-Ahead Sync Journal: Offline -> Online Reconciliation)
    // =========================================================================

    @Test
    fun `M8_positive_syncJournalTracksPendingSyncedFailedAndPrunesOldRecords`() = runTest {
        val oldTs = 1_000_000L
        val nowTs = 9_000_000L

        val j1 = dao.insertSyncJournal(
            SyncJournalEntity(
                collectionName = "security_archives",
                documentId = "inc_101",
                operation = "CREATE",
                status = "PENDING",
                summary = "Laporan kejadian baru",
                createdAtMs = oldTs,
                updatedAtMs = oldTs
            )
        )
        val j2 = dao.insertSyncJournal(
            SyncJournalEntity(
                collectionName = "security_archives",
                documentId = "inc_102",
                operation = "UPDATE",
                status = "PENDING",
                summary = "Edit laporan",
                createdAtMs = nowTs,
                updatedAtMs = nowTs
            )
        )

        assertEquals(2, dao.observePendingSyncCount().first())

        // Simulate successful cloud reconciliation on j1 and network error on j2
        dao.updateSyncJournalStatus(j1, status = "SYNCED", errorDetail = "", updatedAtMs = oldTs)
        dao.updateSyncJournalStatus(j2, status = "FAILED", errorDetail = "Offline timeout", updatedAtMs = nowTs)

        assertEquals(0, dao.countPendingSyncs())
        assertEquals(1, dao.countSyncedJournalEntries())

        // Prune old synced journal entries
        dao.pruneOldSyncedJournal(olderThanMs = 5_000_000L)
        assertEquals(0, dao.countSyncedJournalEntries())
    }

    // =========================================================================
    // MODUL M5 & M7 — WhatsApp Share Intent, Sanitasi File, Inline Data URL & Media Helper
    // =========================================================================

    @Test
    fun `M5_positive_and_negative_shareTextToWhatsAppLaunchesShareIntentOrFailsOnBlank`() {
        val blankResult = ArchiveFileManager.shareTextToWhatsApp(context, "   ")
        assertTrue(blankResult.isFailure)

        val reportText = "*LAPORAN KEJADIAN — RS MITRA PLUMBON*\n*Judul:* Pintu Parkir Rusak"
        val shareResult = ArchiveFileManager.shareTextToWhatsApp(context, reportText)
        assertTrue("Share WA should succeed", shareResult.isSuccess)

        val shadowApp = Shadows.shadowOf(context as Application)
        val startedIntent = shadowApp.nextStartedActivity
        assertNotNull("Expected an Intent to be launched for WhatsApp share", startedIntent)
        // Robolectric launches either direct com.whatsapp ACTION_SEND or ACTION_CHOOSER wrapping it
        if (startedIntent.action == Intent.ACTION_SEND) {
            assertEquals("text/plain", startedIntent.type)
            assertEquals(reportText, startedIntent.getStringExtra(Intent.EXTRA_TEXT))
        } else {
            assertEquals(Intent.ACTION_CHOOSER, startedIntent.action)
            @Suppress("DEPRECATION")
            val wrapped = startedIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            assertNotNull(wrapped)
            assertEquals(reportText, wrapped?.getStringExtra(Intent.EXTRA_TEXT))
        }
    }

    @Test
    fun `M7_positive_and_negative_sanitizeFileNameAndResolveAttachmentBytes`() = runTest {
        assertEquals("SOP_Keamanan.pdf", ArchiveFileManager.sanitizeFileName("SOP Keamanan", "application/pdf"))
        assertEquals("data_patroli.docx", ArchiveFileManager.sanitizeFileName("data/patroli", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertEquals("arsip_keamanan.pdf", ArchiveFileManager.sanitizeFileName("..", "application/pdf"))
        assertEquals("arsip_keamanan.pdf", ArchiveFileManager.sanitizeFileName("...", "application/pdf"))
        assertEquals("arsip_keamanan.png", ArchiveFileManager.sanitizeFileName("   ", "image/png"))
        assertFalse(ArchiveFileManager.sanitizeFileName("../../evil.pdf", "application/pdf").contains(".."))

        // Resolve inline Base64 data URL
        val payload = "Isi dokumen SOP RSMPP".toByteArray()
        val dataUrl = "data:text/plain;base64," + Base64.encodeToString(payload, Base64.NO_WRAP)
        val decoded = ArchiveFileManager.resolveAttachmentBytes(context, dataUrl)
        assertTrue(decoded.isSuccess)
        assertArrayEquals(payload, decoded.getOrThrow())

        // Reject blank, cleartext HTTP, and unsupported schemes
        assertTrue(ArchiveFileManager.resolveAttachmentBytes(context, "").isFailure)
        assertTrue(ArchiveFileManager.resolveAttachmentBytes(context, "http://insecure.example.com/a.pdf").isFailure)
        assertTrue(ArchiveFileManager.resolveAttachmentBytes(context, "ftp://example.com/a.pdf").isFailure)
    }

    @Test
    fun `M7_positive_and_negative_originalPhotoStoreCacheConfinementAndMediaHelper`() {
        val safeFile = OriginalPhotoStore.getLocalCachedFile(context, "../../etc/passwd")
        assertTrue(safeFile.parentFile?.name == "rsmpp_media")
        assertFalse(safeFile.name.contains(".."))
        assertFalse(safeFile.name.contains("/"))

        assertEquals(Color(0xFFD62828), MediaHelper.parseHexColorOrDefault("#D62828", Color.Black))
        assertEquals(Color.Black, MediaHelper.parseHexColorOrDefault("bukan-warna", Color.Black))
        assertEquals(Color.Black, MediaHelper.parseHexColorOrDefault(null, Color.Black))

        // Signature renderer: empty strokes returns empty string; valid stroke returns PNG data URL
        assertEquals("", MediaHelper.renderSignatureToDataUrl(emptyList(), 300f, 150f))
        assertEquals("", MediaHelper.renderSignatureToDataUrl(listOf(listOf(10f to 10f)), 0f, 150f))
        val sigDataUrl = MediaHelper.renderSignatureToDataUrl(
            strokes = listOf(listOf(10f to 20f, 80f to 60f, 150f to 40f)),
            canvasWidth = 300f,
            canvasHeight = 150f
        )
        assertTrue(sigDataUrl.startsWith("data:image/png;base64,"))
    }

    // =========================================================================
    // MODUL M9 — Lapis 1 (RAM) & Lapis 2 (Room SQLite) Kontak Penting
    // =========================================================================

    @Test
    fun `M9_M8_positive_roomAndL1CachePersistEmergencyContactsSortedByPinned`() = runTest {
        val contacts = listOf(
            EmergencyContact(
                id = "c_pln",
                name = "PLN Gangguan",
                phoneNumber = "123",
                category = EmergencyContactCategory.UTILITAS.name,
                pinned = false,
                sortOrder = 1L
            ),
            EmergencyContact(
                id = "c_polsek",
                name = "Polsek Patrol",
                phoneNumber = "110",
                alternatePhone = "081234567890",
                category = EmergencyContactCategory.KEAMANAN.name,
                pinned = true,
                sortOrder = 2L
            ),
            EmergencyContact(
                id = "c_damkar",
                name = "Damkar Pos Patrol",
                phoneNumber = "113",
                category = EmergencyContactCategory.DARURAT.name,
                pinned = true,
                sortOrder = 1L
            )
        )

        dao.replaceAllEmergencyContacts(contacts.map(CachedEmergencyContactEntity::fromDomain))
        assertEquals(3, dao.countEmergencyContacts())

        val restored = dao.getAllEmergencyContacts().map { it.toDomain() }
        // Pinned contacts come first sorted by sortOrder, then non-pinned
        assertEquals(listOf("c_damkar", "c_polsek", "c_pln"), restored.map { it.id })
        assertEquals("081234567890", restored[1].alternatePhone)
        assertEquals(EmergencyContactCategory.DARURAT, restored[0].parsedCategory)

        MemoryL1Cache.putEmergencyContacts("RSMPP", restored)
        assertEquals(3, MemoryL1Cache.getEmergencyContacts("RSMPP")?.size)

        dao.clearAllCachedData()
        assertEquals(0, dao.countEmergencyContacts())
    }

    @Test
    fun `M4_positive_fireAlarmAlertImageGeneratorRendersPngAndSharesToWhatsApp`() = runTest {
        val floor = FireAlarmFloor(
            id = "fl_1",
            floorNumber = 1L,
            floorName = "LANTAI 1"
        )
        val zone = FireAlarmZone(
            zoneId = "z_1",
            zoneNumber = 1L,
            zoneLabel = "ZONA 1",
            rooms = listOf("HD", "GIZI", "LOKER", "OK IGD"),
            notes = "1. Apar Di dalam Gizi\n2. Apar Depan lift Belakang\n3. Hidrant depan lift Belakang",
            aparCount = 2L,
            hydrantCount = 1L,
            evacuationRouteCount = 0L
        )

        val bitmap = FireAlarmAlertImageGenerator.renderAlertCardBitmap(floor, zone)
        assertEquals(1080, bitmap.width)
        assertTrue("Expected card height > 480px", bitmap.height > 480)
        bitmap.recycle()

        val caption = FireAlarmAlertImageGenerator.buildCaption(floor, zone)
        assertTrue(caption.contains("LANTAI 1 • ZONA 1"))
        assertTrue(caption.contains("HD, GIZI, LOKER, OK IGD"))
        assertTrue(caption.contains("APAR: 2 | Hidran: 1 | Evakuasi: 0"))

        val shareResult = FireAlarmAlertImageGenerator.shareAlertPhotoToWhatsApp(context, floor, zone)
        assertTrue("Expected shareAlertPhotoToWhatsApp to succeed", shareResult.isSuccess)

        val shadowApp = Shadows.shadowOf(context as Application)
        val startedIntent = shadowApp.nextStartedActivity
        assertNotNull("Expected Intent to be launched for WhatsApp photo share", startedIntent)

        val payloadIntent = if (startedIntent.action == Intent.ACTION_CHOOSER) {
            @Suppress("DEPRECATION")
            startedIntent.getParcelableExtra(Intent.EXTRA_INTENT)
        } else {
            startedIntent
        }
        assertNotNull(payloadIntent)
        assertEquals(Intent.ACTION_SEND, payloadIntent!!.action)
        assertEquals("image/png", payloadIntent.type)
        @Suppress("DEPRECATION")
        val streamUri = payloadIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        assertNotNull("Expected FileProvider PNG URI in EXTRA_STREAM", streamUri)
        assertTrue(streamUri.toString().contains("fileprovider"))
        assertTrue((payloadIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertEquals(caption, payloadIntent.getStringExtra(Intent.EXTRA_TEXT))
    }
}
