package com.example

import com.example.data.ContentBlock
import com.example.data.DefaultHospitalSeedData
import com.example.data.DefaultOperationalUnits
import com.example.data.DocumentCategory
import com.example.data.EmergencyContact
import com.example.data.EmergencyContactCategory
import com.example.data.FireAlarmFloor
import com.example.data.FireAlarmZone
import com.example.data.FireSafetyInventorySummary
import com.example.data.IncidentTemplate
import com.example.data.OriginalPhotoStore
import com.example.data.RegistrationRequest
import com.example.data.RegistrationRequestStatus
import com.example.data.RichBlockType
import com.example.data.RichBulletStyle
import com.example.data.RichFontFamily
import com.example.data.RichTextAlign
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.SecurityArchive
import com.example.data.SecurityArchiveStatus
import com.example.data.SecurityArchiveType
import com.example.data.SecurityDocumentCategories
import com.example.data.UNIT_ALL_ACCESS
import com.example.data.UserAccessProfile
import com.example.data.UserAccessRole
import com.example.data.normalizeEmailToKey
import com.example.ui.screens.ArchiveWordDescriptionCodec
import com.example.ui.screens.WordDocumentState
import com.example.util.ArchiveFileManager
import com.example.util.MediaHelper
import com.example.util.SafeUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * TAHAP 1 & 2 — Unit Test Komprehensif (JUnit4) untuk seluruh logika bisnis RSMPP Umum:
 * - Positive cases, Negative cases, dan Edge cases tanpa placeholder.
 * - Mencakup Modul M1 (Auth/Email), M2 (Role/Unit Isolation), M3 (Word Codec/Office),
 *   M5 (Laporan Kejadian, Templet Admin, Format WhatsApp & Teks), M6 (Kategori Dokumen),
 *   M7 (Keamanan URL SSRF, Confinement Path Traversal, Date/File/Video/Media Helper).
 */
class SatpamBusinessLogicUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // =========================================================================
    // MODUL M1 & M2 — Autentikasi, Normalisasi Email & Matriks Hak Akses / Isolasi
    // =========================================================================

    @Test
    fun `M1_positive_normalizeEmailToKey converts mixed case and dots safely`() {
        assertEquals(
            "saputragadel_gmail_com",
            normalizeEmailToKey("  SaputraGadel@Gmail.COM  ")
        )
        assertEquals(
            "petugas_satpam_01_rsmpp_co_id",
            normalizeEmailToKey("petugas.satpam+01@rsmpp.co.id")
        )
    }

    @Test
    fun `M1_edge_normalizeEmailToKey handles blank and symbol-only inputs`() {
        assertEquals("", normalizeEmailToKey("   "))
        assertEquals("___", normalizeEmailToKey("@@@"))
    }

    @Test
    fun `M2_positive_superAdminProfile grants full access and admin management`() {
        val admin = UserAccessProfile(
            role = UserAccessRole.SUPER_ADMIN,
            isRegistered = true,
            assignedUnitId = UNIT_ALL_ACCESS,
            isLoaded = true
        )
        assertTrue(admin.canModifyData)
        assertTrue(admin.canManageAccess)
        assertTrue(admin.hasAllUnitsAccess)
        assertTrue(admin.hasSecurityDocumentAccess)
        assertTrue(admin.canCreateIncidentReports)
        assertTrue(admin.canManageSecurityArchives)
        assertEquals("saputragadel@gmail.com", SUPER_ADMIN_EMAIL)
    }

    @Test
    fun `M2_positive_registeredViewerCanReportIncidentsAndReadDocumentsOnly`() {
        val viewerSatpam = UserAccessProfile(
            role = UserAccessRole.VIEWER,
            isRegistered = true,
            assignedUnitId = DefaultOperationalUnits.UNIT_SATPAM,
            isLoaded = true
        )
        assertFalse(viewerSatpam.canModifyData)
        assertFalse(viewerSatpam.canManageAccess)
        assertFalse(viewerSatpam.hasAllUnitsAccess)
        assertTrue(viewerSatpam.hasSecurityDocumentAccess)
        assertTrue(viewerSatpam.canCreateIncidentReports)
        assertFalse(viewerSatpam.canManageSecurityArchives)
    }

    @Test
    fun `M2_positive_nonSatpamRegisteredViewerStillCanReadDocumentsAndSendReports`() {
        val viewerSupir = UserAccessProfile(
            role = UserAccessRole.VIEWER,
            isRegistered = true,
            assignedUnitId = DefaultOperationalUnits.UNIT_SUPIR,
            isLoaded = true
        )
        assertTrue(viewerSupir.hasSecurityDocumentAccess)
        assertTrue(viewerSupir.canCreateIncidentReports)
        assertFalse(viewerSupir.canManageSecurityArchives)
        assertFalse(viewerSupir.canModifyData)
    }

    @Test
    fun `M2_negative_unregisteredAccountBlockedFromDocumentsAndReports`() {
        val unregistered = UserAccessProfile(
            role = UserAccessRole.VIEWER,
            isRegistered = false,
            assignedUnitId = "",
            isLoaded = true
        )
        assertFalse(unregistered.canModifyData)
        assertFalse(unregistered.canManageAccess)
        assertFalse(unregistered.hasAllUnitsAccess)
        assertFalse(unregistered.hasSecurityDocumentAccess)
        assertFalse(unregistered.canCreateIncidentReports)
        assertFalse(unregistered.canManageSecurityArchives)
    }

    @Test
    fun `M2_negative_authorizedControllerCannotManageAccessOrManageAllSecurityArchives`() {
        val controller = UserAccessProfile(
            role = UserAccessRole.AUTHORIZED_CONTROLLER,
            isRegistered = true,
            assignedUnitId = DefaultOperationalUnits.UNIT_PARKIR,
            isLoaded = true
        )
        assertTrue(controller.canModifyData)
        assertFalse(controller.canManageAccess)
        assertFalse(controller.hasAllUnitsAccess)
        assertTrue(controller.hasSecurityDocumentAccess)
        assertTrue(controller.canCreateIncidentReports)
        assertFalse(controller.canManageSecurityArchives)
    }

    @Test
    fun `M1_edge_registrationRequestStatusParsingDefaultsToPendingOnUnknown`() {
        assertEquals(RegistrationRequestStatus.PENDING, RegistrationRequest(status = "PENDING").parsedStatus)
        assertEquals(RegistrationRequestStatus.APPROVED, RegistrationRequest(status = "APPROVED").parsedStatus)
        assertEquals(RegistrationRequestStatus.REJECTED, RegistrationRequest(status = "REJECTED").parsedStatus)
        assertEquals(RegistrationRequestStatus.PENDING, RegistrationRequest(status = "INVALID_STATUS").parsedStatus)
    }

    @Test
    fun `M2_positive_defaultOperationalUnitsContainSatpamParkirSupir`() {
        val defaults = DefaultOperationalUnits.defaults()
        assertEquals(3, defaults.size)
        assertEquals(
            listOf(
                DefaultOperationalUnits.UNIT_SATPAM,
                DefaultOperationalUnits.UNIT_PARKIR,
                DefaultOperationalUnits.UNIT_SUPIR
            ),
            defaults.map { it.id }
        )
    }

    // =========================================================================
    // MODUL M3 — Codec Editor Word/Office & Enum Pemformatan
    // =========================================================================

    @Test
    fun `M3_positive_wordCodecRoundTripPreservesAllOfficeFormatting`() {
        val state = WordDocumentState(
            text = "Laporan apel pagi shift 1 selesai aman.",
            fontFamily = RichFontFamily.SERIF,
            fontSizeSp = 20L,
            bold = true,
            italic = true,
            underlined = true,
            alignment = RichTextAlign.CENTER,
            bulletStyle = RichBulletStyle.NUMBERED,
            textColorHex = "#D62828",
            highlightHex = "#FEF3C7"
        )
        assertFalse(state.isDefaultStyle)
        val encoded = ArchiveWordDescriptionCodec.encode(state)
        assertTrue(encoded.startsWith("[[RSMPP_WORD:"))
        assertEquals("Laporan apel pagi shift 1 selesai aman.", ArchiveWordDescriptionCodec.stripMetadata(encoded))

        val parsed = ArchiveWordDescriptionCodec.parse(encoded)
        assertEquals(state, parsed)
    }

    @Test
    fun `M3_positive_wordCodecOmitsMetadataHeaderWhenUsingDefaultStyle`() {
        val defaultState = WordDocumentState(text = "  Catatan standar tanpa styling  ")
        assertTrue(defaultState.isDefaultStyle)
        val encoded = ArchiveWordDescriptionCodec.encode(defaultState)
        assertEquals("Catatan standar tanpa styling", encoded)
        assertFalse(encoded.startsWith("[[RSMPP_WORD:"))
    }

    @Test
    fun `M3_negative_wordCodecHandlesMalformedOrUnclosedHeaderGracefully`() {
        val broken = "[[RSMPP_WORD:font=SERIF;size=999\nIsi teks tetap utuh"
        assertEquals(broken, ArchiveWordDescriptionCodec.stripMetadata(broken))
        val parsedBroken = ArchiveWordDescriptionCodec.parse(broken)
        assertEquals(broken, parsedBroken.text)
        assertEquals(RichFontFamily.DEFAULT, parsedBroken.fontFamily)

        val unknownValues = "[[RSMPP_WORD:font=COMIC;size=999;b=x;align=DIAGONAL;color=red]]\nHalo"
        val parsedClamped = ArchiveWordDescriptionCodec.parse(unknownValues)
        assertEquals("Halo", parsedClamped.text)
        assertEquals(RichFontFamily.DEFAULT, parsedClamped.fontFamily)
        assertEquals(32L, parsedClamped.fontSizeSp) // Clamped max 32sp
        assertFalse(parsedClamped.bold)
        assertEquals(RichTextAlign.LEFT, parsedClamped.alignment)
        assertEquals("#0F172A", parsedClamped.textColorHex) // Non-hex rejected
    }

    @Test
    fun `M3_edge_wordCodecBlankTextReturnsEmptyAndLongTextClampedTo6000Chars`() {
        assertEquals("", ArchiveWordDescriptionCodec.encode(WordDocumentState(text = "   \n  ")))

        val huge = WordDocumentState(
            text = "A".repeat(8000),
            bold = true,
            alignment = RichTextAlign.JUSTIFY
        )
        val encoded = ArchiveWordDescriptionCodec.encode(huge, maxTotalChars = 6000)
        assertTrue("Encoded size must stay <= 6000 for Firestore rules", encoded.length <= 6000)
        assertTrue(ArchiveWordDescriptionCodec.parse(encoded).bold)
        assertEquals(RichTextAlign.JUSTIFY, ArchiveWordDescriptionCodec.parse(encoded).alignment)
    }

    @Test
    fun `M3_positive_contentBlockEnumParsersFallbackCleanly`() {
        assertEquals(RichBlockType.IMAGE, ContentBlock(type = "IMAGE").blockType)
        assertEquals(RichBlockType.TEXT, ContentBlock(type = "UNKNOWN").blockType)
        assertEquals(RichFontFamily.MONO, RichFontFamily.fromRaw("MONO"))
        assertEquals(RichTextAlign.CENTER, RichTextAlign.fromRaw("CENTER"))
        assertEquals(RichBulletStyle.CALLOUT, RichBulletStyle.fromRaw("CALLOUT"))
        assertEquals(270, ContentBlock(rotationDegrees = -90L).normalizedRotationDegrees)
        assertEquals(90, ContentBlock(rotationDegrees = 450L).normalizedRotationDegrees)
    }

    // =========================================================================
    // MODUL M4 — Hitung APAR, Hidran & Jalur Evakuasi (Zona, Lantai & Keseluruhan)
    // =========================================================================

    @Test
    fun `M4_positive_and_edge_fireAlarmSafetyCountersClampAndAggregatePerZoneFloorAndBuilding`() {
        val zoneClampedNegative = FireAlarmZone(
            zoneId = "z_neg",
            zoneNumber = 1L,
            zoneLabel = "ZONA 1",
            rooms = listOf("IGD"),
            aparCount = -5L,
            hydrantCount = 2L,
            evacuationRouteCount = 1500L
        )
        assertEquals(0L, zoneClampedNegative.safeAparCount)
        assertEquals(2L, zoneClampedNegative.safeHydrantCount)
        assertEquals(999L, zoneClampedNegative.safeEvacuationRouteCount)
        assertEquals(1001L, zoneClampedNegative.totalSafetyAssets)

        val floor1 = FireAlarmFloor(
            id = "fl_1",
            floorNumber = 1L,
            floorName = "LANTAI 1",
            zones = listOf(
                FireAlarmZone(
                    zoneId = "z1",
                    zoneNumber = 1L,
                    zoneLabel = "ZONA 1",
                    rooms = listOf("IGD"),
                    aparCount = 3L,
                    hydrantCount = 1L,
                    evacuationRouteCount = 2L
                ),
                FireAlarmZone(
                    zoneId = "z2",
                    zoneNumber = 2L,
                    zoneLabel = "ZONA 2",
                    rooms = listOf("Farmasi"),
                    aparCount = 2L,
                    hydrantCount = 1L,
                    evacuationRouteCount = 1L
                )
            )
        )
        val floor2 = FireAlarmFloor(
            id = "fl_2",
            floorNumber = 2L,
            floorName = "LANTAI 2",
            zones = listOf(
                FireAlarmZone(
                    zoneId = "z3",
                    zoneNumber = 1L,
                    zoneLabel = "ZONA 1",
                    rooms = listOf("ICU"),
                    aparCount = 4L,
                    hydrantCount = 2L,
                    evacuationRouteCount = 3L
                )
            )
        )

        // Per-Lantai aggregation
        assertEquals(5L, floor1.totalAparCount)
        assertEquals(2L, floor1.totalHydrantCount)
        assertEquals(3L, floor1.totalEvacuationRouteCount)
        assertEquals(10L, floor1.totalSafetyAssets)

        // Keseluruhan gedung aggregation
        val overall = FireSafetyInventorySummary.fromFloors(listOf(floor1, floor2))
        assertEquals(2, overall.floorCount)
        assertEquals(3, overall.zoneCount)
        assertEquals(9L, overall.totalApar)
        assertEquals(4L, overall.totalHydrant)
        assertEquals(6L, overall.totalEvacuationRoutes)
        assertEquals(19L, overall.grandTotalAssets)

        // Edge case: empty building returns zeroes cleanly
        val emptySummary = FireSafetyInventorySummary.fromFloors(emptyList())
        assertEquals(0, emptySummary.floorCount)
        assertEquals(0, emptySummary.zoneCount)
        assertEquals(0L, emptySummary.grandTotalAssets)

        // Default hospital seed data totals
        val seedSummary = FireSafetyInventorySummary.fromFloors(DefaultHospitalSeedData.defaultFireAlarmFloors())
        assertEquals(4, seedSummary.floorCount)
        assertEquals(20, seedSummary.zoneCount)
        assertEquals(44L, seedSummary.totalApar)
        assertEquals(12L, seedSummary.totalHydrant)
        assertEquals(28L, seedSummary.totalEvacuationRoutes)
        assertEquals(84L, seedSummary.grandTotalAssets)

        // Firestore map round-trip & backward compatibility with legacy maps lacking counters
        val roundTripped = FireAlarmZone.fromMap(floor1.zones.first().toFirestoreMap())
        assertEquals(3L, roundTripped.aparCount)
        assertEquals(1L, roundTripped.hydrantCount)
        assertEquals(2L, roundTripped.evacuationRouteCount)

        val legacyMap = mapOf(
            "zoneId" to "legacy_1",
            "zoneNumber" to 1L,
            "zoneLabel" to "ZONA 1",
            "rooms" to listOf("Lobby"),
            "notes" to "Catatan lama"
        )
        val parsedLegacy = FireAlarmZone.fromMap(legacyMap)
        assertEquals(0L, parsedLegacy.aparCount)
        assertEquals(0L, parsedLegacy.hydrantCount)
        assertEquals(0L, parsedLegacy.evacuationRouteCount)
        assertEquals("Catatan lama", parsedLegacy.notes)
    }

    // =========================================================================
    // MODUL M5 & M6 — Laporan Kejadian, Templet Admin, Share WA & Kategori Dokumen
    // =========================================================================

    @Test
    fun `M5_positive_incidentReportStateFlagsAndWhatsAppFormatter`() {
        val styledBody = ArchiveWordDescriptionCodec.encode(
            WordDocumentState(
                text = "Pintu barat terkunci, tidak ada kerugian materiel.",
                bold = true,
                alignment = RichTextAlign.CENTER
            )
        )
        val report = SecurityArchive(
            id = "inc_01",
            archiveType = SecurityArchiveType.INCIDENT_REPORT.name,
            title = "Temuan Pintu Gudang Terbuka",
            eventDate = "2026-12-20",
            eventTime = "22:15",
            location = "Gudang Farmasi Lantai 1",
            officerName = "Budi Santoso",
            reporterEmail = "budi@gmail.com",
            reporterUnitName = "SATPAM",
            status = SecurityArchiveStatus.TINDAK_LANJUT.name,
            description = styledBody,
            readByAdmin = false,
            adminConfirmed = false
        )

        assertEquals(SecurityArchiveType.INCIDENT_REPORT, report.parsedType)
        assertEquals(SecurityArchiveStatus.TINDAK_LANJUT, report.parsedStatus)
        assertTrue(report.needsAdminReview)
        assertFalse(report.hasAttachment)
        assertFalse(report.isImageAttachment)

        val waMessage = report.toWhatsAppIncidentMessage()
        assertTrue(waMessage.contains("*LAPORAN KEJADIAN — RS MITRA PLUMBON PATROL*"))
        assertTrue(waMessage.contains("*Judul:* Temuan Pintu Gudang Terbuka"))
        assertTrue(waMessage.contains("*Tanggal:*"))
        assertTrue(waMessage.contains("2026"))
        assertTrue(waMessage.contains("*Waktu:* 22:15 WIB"))
        assertTrue(waMessage.contains("*Lokasi:* Gudang Farmasi Lantai 1"))
        assertTrue(waMessage.contains("*Petugas:* Budi Santoso"))
        assertTrue(waMessage.contains("*Pelapor:* Unit SATPAM • budi@gmail.com"))
        assertTrue(waMessage.contains("*Status:* Tindak Lanjut"))
        assertTrue(waMessage.contains("*Status Admin:* Belum Dibaca"))
        assertTrue(waMessage.contains("Pintu barat terkunci, tidak ada kerugian materiel."))
        // Ensure internal Word codec header is stripped from WhatsApp output!
        assertFalse(waMessage.contains("[[RSMPP_WORD:"))
    }

    @Test
    fun `M5_edge_whatsAppFormatterHandlesBlankOptionalFieldsAndConfirmedStatus`() {
        val minimalReport = SecurityArchive(
            id = "inc_02",
            archiveType = SecurityArchiveType.INCIDENT_REPORT.name,
            title = "Patroli Rutin",
            eventDate = "2026-12-21",
            eventTime = "",
            location = "",
            officerName = "",
            reporterUnitName = "",
            status = SecurityArchiveStatus.SELESAI.name,
            description = "",
            readByAdmin = true,
            adminConfirmed = true
        )
        assertFalse(minimalReport.needsAdminReview)
        val waMessage = minimalReport.toWhatsAppIncidentMessage()
        assertTrue(waMessage.contains("*Judul:* Patroli Rutin"))
        assertTrue(waMessage.contains("*Status Admin:* Sudah Dikonfirmasi"))
        assertFalse(waMessage.contains("*Waktu:*"))
        assertFalse(waMessage.contains("*Lokasi:*"))

        val plain = minimalReport.toPlainTextReport()
        assertTrue(plain.contains("ARSIP LAPORAN KEJADIAN"))
        assertTrue(plain.contains("Judul"))
    }

    @Test
    fun `M5_edge_incidentTemplateMapsArsipStatusToSelesaiAndStripsWordHeader`() {
        val template = IncidentTemplate(
            id = "tpl_1",
            templateName = "Templet Kehilangan",
            defaultStatus = "ARSIP",
            bodyTemplate = "[[RSMPP_WORD:b=1]]\n1. Kronologi:\n2. Tindak Lanjut:"
        )
        assertEquals(SecurityArchiveStatus.SELESAI, template.parsedDefaultStatus)
        assertEquals("1. Kronologi:\n2. Tindak Lanjut:", template.plainBodyTemplate)
    }

    @Test
    fun `M6_positive_securityDocumentAttachmentDetectionAndCategoryPresets`() {
        val docPdf = SecurityArchive(
            id = "doc_1",
            archiveType = SecurityArchiveType.SECURITY_DOCUMENT.name,
            title = "SOP Serah Terima Jaga",
            documentNumber = "001/SOP/PAM/2026",
            documentSubCategory = "SOP / Kebijakan",
            attachmentUrl = "rsmpp-media://asset_abc123",
            attachmentFileName = "sop_jaga.pdf",
            attachmentMimeType = "application/pdf",
            attachmentByteSize = 150_000L
        )
        assertEquals(SecurityArchiveType.SECURITY_DOCUMENT, docPdf.parsedType)
        assertTrue(docPdf.hasAttachment)
        assertFalse(docPdf.isImageAttachment)
        assertFalse(docPdf.needsAdminReview) // Documents do not trigger incident review banner
        assertTrue(docPdf.toPlainTextReport().contains("ARSIP DOKUMEN KEAMANAN"))
        assertTrue(docPdf.toPlainTextReport().contains("001/SOP/PAM/2026"))

        val docImg = docPdf.copy(attachmentFileName = "denah.PNG", attachmentMimeType = "image/png")
        assertTrue(docImg.isImageAttachment)

        assertTrue(SecurityDocumentCategories.presets.contains("SOP / Kebijakan"))
        assertTrue(SecurityDocumentCategories.presets.size >= 5)
        val cat = DocumentCategory(id = "cat_1", name = "Inventaris HT", sortOrder = 8L)
        assertEquals("Inventaris HT", cat.name)
    }

    // =========================================================================
    // MODUL M7 — Keamanan URL (Anti-SSRF), Path Confinement, Tanggal & File Helper
    // =========================================================================

    @Test
    fun `M7_negative_safeUrlValidatorBlocksHttpLocalhostPrivateAndMetadataSsrf`() {
        val blockedUrls = listOf(
            "",
            "   ",
            "http://example.com/file.pdf",
            "ftp://example.com/file.pdf",
            "javascript:alert(1)",
            "https://user:pass@example.com/file.pdf",
            "https://localhost/secret",
            "https://sub.localhost/secret",
            "https://printer.local/admin",
            "https://metadata.google.internal/computeMetadata/v1/",
            "https://169.254.169.254/latest/meta-data/",
            "https://127.0.0.1/internal",
            "https://10.0.0.1/intranet",
            "https://172.16.0.1/intranet",
            "https://192.168.1.1/router",
            "https://0.0.0.0/",
            "https://[::1]/",
            "https://example.com:8443/non-standard-port",
            "https://example.com/" + "a".repeat(2050)
        )
        blockedUrls.forEach { url ->
            assertFalse("URL must be blocked: $url", SafeUrlValidator.isSafeHttpsUrl(url))
        }
    }

    @Test
    fun `M7_positive_and_negative_resolveConfinedFilePreventsPathTraversal`() {
        val baseDir = tempFolder.newFolder("safe_downloads")

        val valid = SafeUrlValidator.resolveConfinedFile(baseDir, "laporan_2026.pdf")
        assertEquals(baseDir.canonicalFile, valid.parentFile)
        assertEquals("laporan_2026.pdf", valid.name)

        // Path traversal with parent path collapses to leaf name inside baseDir
        val nested = SafeUrlValidator.resolveConfinedFile(baseDir, "../../etc/passwd")
        assertEquals(baseDir.canonicalFile, nested.parentFile)
        assertEquals("passwd", nested.name)

        // Direct ".." or "." MUST throw SecurityException
        try {
            SafeUrlValidator.resolveConfinedFile(baseDir, "..")
            fail("Expected SecurityException for '..'")
        } catch (_: SecurityException) {
            // Expected
        }
        try {
            SafeUrlValidator.resolveConfinedFile(baseDir, ".")
            fail("Expected SecurityException for '.'")
        } catch (_: SecurityException) {
            // Expected
        }

        // Blank filename safely falls back inside baseDir
        val fallback = SafeUrlValidator.resolveConfinedFile(baseDir, "   ")
        assertEquals(baseDir.canonicalFile, fallback.parentFile)
        assertEquals("file.bin", fallback.name)
    }

    @Test
    fun `M7_positive_and_edge_archiveFileManagerDateAndFileSizeHelpers`() {
        val utcMillis = ArchiveFileManager.isoDateToUtcMillis("2026-12-21")
        assertNotNull(utcMillis)
        assertEquals("2026-12-21", ArchiveFileManager.millisUtcToIsoDate(utcMillis!!))

        // Negative invalid dates rejected strictly (isLenient = false)
        assertNull(ArchiveFileManager.isoDateToUtcMillis("2026-02-30"))
        assertNull(ArchiveFileManager.isoDateToUtcMillis("bukan-tanggal"))
        assertNull(ArchiveFileManager.isoDateToUtcMillis(""))

        // Indonesian date formatters
        val shortId = ArchiveFileManager.formatIndonesianDate("2026-12-21")
        assertTrue(shortId.contains("2026"))
        assertEquals("-", ArchiveFileManager.formatIndonesianDate(""))
        assertEquals("2026-12", ArchiveFileManager.formatIndonesianDate("2026-12"))

        val longId = ArchiveFileManager.formatIndonesianLongDate("2026-12-21")
        assertTrue(longId.contains("2026"))
        assertEquals("-", ArchiveFileManager.formatIndonesianLongDate(""))

        // File size formatter boundaries
        assertEquals("", ArchiveFileManager.formatFileSize(0L))
        assertEquals("", ArchiveFileManager.formatFileSize(-10L))
        assertEquals("512 B", ArchiveFileManager.formatFileSize(512L))
        assertEquals("1.0 KB", ArchiveFileManager.formatFileSize(1024L))
        assertEquals("1.50 MB", ArchiveFileManager.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `M7_positive_and_negative_originalPhotoStoreAndVideoUrlChecks`() {
        assertTrue(OriginalPhotoStore.isCloudOriginalMediaUrl("rsmpp-media://asset_123"))
        assertFalse(OriginalPhotoStore.isCloudOriginalMediaUrl("https://example.com/a.jpg"))
        assertEquals("asset_123", OriginalPhotoStore.extractAssetId("  rsmpp-media://asset_123  "))

        assertTrue(MediaHelper.isDirectPlayableVideo("https://cdn.example.com/video.mp4?token=abc"))
        assertTrue(MediaHelper.isDirectPlayableVideo("file:///cache/clip.mp4"))
        assertTrue(MediaHelper.isDirectPlayableVideo("content://media/external/video/1"))
        assertFalse(MediaHelper.isDirectPlayableVideo("https://youtube.com/watch?v=123"))
    }

    // =========================================================================
    // MODUL M9 — Kontak Penting & Darurat (Damkar, Polsek, Ambulans, PLN, RSMPP)
    // =========================================================================

    @Test
    fun `M9_positive_and_edge_emergencyContactPhoneSanitizationWhatsAppAndSeedData`() {
        // Shortcodes (113, 110, 119) dial cleanly but are NOT WhatsApp numbers
        val damkar = EmergencyContact(
            id = "contact_damkar",
            name = "Pemadam Kebakaran (Damkar)",
            phoneNumber = " 113 ",
            alternatePhone = "",
            category = EmergencyContactCategory.DARURAT.name,
            unitOrAgency = "Damkar Kab. Indramayu",
            addressOrLocation = "Pos Patrol",
            notes = "Aktif 24 jam",
            pinned = true,
            sortOrder = 1L
        )
        assertEquals("113", damkar.dialablePhone)
        assertEquals("", damkar.whatsAppPhone)
        assertEquals(EmergencyContactCategory.DARURAT, damkar.parsedCategory)
        assertTrue(damkar.toShareText().contains("Pemadam Kebakaran (Damkar)"))
        assertTrue(damkar.toShareText().contains("113"))

        // Local Indonesian mobile number & international +62 format normalize to 62... for WhatsApp
        val polsek = EmergencyContact(
            id = "contact_polsek",
            name = "Polsek Patrol",
            phoneNumber = "110",
            alternatePhone = "0812-3456-7890",
            category = EmergencyContactCategory.KEAMANAN.name,
            pinned = true
        )
        assertEquals("110", polsek.dialablePhone)
        assertEquals("081234567890", polsek.dialableAlternatePhone)
        assertEquals("6281234567890", polsek.whatsAppPhone)

        assertEquals("+628112233445", EmergencyContact.sanitizeDialablePhone("+62 811-2233-445"))
        assertEquals("628112233445", EmergencyContact.formatWhatsAppNumber("+62 811-2233-445"))
        assertEquals("", EmergencyContact.sanitizeDialablePhone("   ---   "))
        assertEquals("", EmergencyContact.formatWhatsAppNumber("119"))

        // Invalid category falls back safely to LAINNYA
        assertEquals(EmergencyContactCategory.LAINNYA, EmergencyContactCategory.fromRaw("TIDAK_DIKENAL"))

        // Seed starter contacts include Damkar & Polsek
        val seeds = DefaultHospitalSeedData.defaultEmergencyContacts()
        assertEquals(6, seeds.size)
        assertTrue(seeds.any { it.name.contains("Damkar", ignoreCase = true) && it.phoneNumber == "113" })
        assertTrue(seeds.any { it.name.contains("Polsek", ignoreCase = true) && it.phoneNumber == "110" })
        assertTrue(seeds.any { it.pinned })
    }
}
