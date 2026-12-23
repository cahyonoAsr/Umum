package com.example.data

object DefaultHospitalSeedData {

    fun defaultPocketBookSections(): List<PocketBookSection> = listOf(
        PocketBookSection(
            id = "sec_lobby",
            title = "LOBBY",
            subtitle = "Pintu Utama, Resepsionis, Pendaftaran & Area Tunggu",
            category = SectionCategory.AREA_KHUSUS.name,
            sortOrder = 0L,
            blocks = listOf(
                ContentBlock(
                    blockId = "lobby_1",
                    type = RichBlockType.TEXT.name,
                    text = "PROSEDUR TETAP PENJAGAAN LOBBY UTAMA",
                    fontFamily = RichFontFamily.MODERN.name,
                    fontSizeSp = 18L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0B2545"
                ),
                ContentBlock(
                    blockId = "lobby_2",
                    type = RichBlockType.TEXT.name,
                    text = "Terapkan 5S (Senyum, Salam, Sapa, Sopan, Santun) kepada seluruh pasien, keluarga pasien, dan tamu RS Mitra Plumbon Patrol.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.CALLOUT.name,
                    textColorHex = "#0D7C7B",
                    highlightHex = "#CCFBF1"
                ),
                ContentBlock(
                    blockId = "lobby_3",
                    type = RichBlockType.TEXT.name,
                    text = "Periksa kelancaran jalur drop-off pasien di lobi depan, pastikan tidak ada kendaraan parkir sembarangan menghalangi akses ambulans.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                ),
                ContentBlock(
                    blockId = "lobby_4",
                    type = RichBlockType.TEXT.name,
                    text = "Pastikan tamu vendor/rekanan wajib melapor di meja pos satpam, menukar kartu identitas, dan mengenakan kartu Visitor.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                )
            )
        ),
        PocketBookSection(
            id = "sec_igd",
            title = "IGD",
            subtitle = "Instalasi Gawat Darurat & Jalur Ambulans 24 Jam",
            category = SectionCategory.AREA_KHUSUS.name,
            sortOrder = 1L,
            blocks = listOf(
                ContentBlock(
                    blockId = "igd_1",
                    type = RichBlockType.TEXT.name,
                    text = "PRIORITAS KEAMANAN & AKSES IGD 24 JAM",
                    fontFamily = RichFontFamily.MODERN.name,
                    fontSizeSp = 18L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#D62828"
                ),
                ContentBlock(
                    blockId = "igd_2",
                    type = RichBlockType.TEXT.name,
                    text = "Jalur masuk ambulans dan triase IGD WAJIB steril setiap saat. Segera bantu membuka akses brankar saat pasien gawat darurat tiba.",
                    fontFamily = RichFontFamily.SANS.name,
                    fontSizeSp = 15L,
                    bold = true,
                    bulletStyle = RichBulletStyle.CALLOUT.name,
                    textColorHex = "#7F1D1D",
                    highlightHex = "#FEE2E2"
                ),
                ContentBlock(
                    blockId = "igd_3",
                    type = RichBlockType.TEXT.name,
                    text = "Batasi pendamping pasien di dalam ruang tindakan maksimal 1 orang agar tenaga medis dapat bekerja optimal dan kondusif.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                )
            )
        ),
        PocketBookSection(
            id = "sec_ruang_zenazah",
            title = "RUANG ZENAZAH",
            subtitle = "Instalasi Pemulasaraan Jenazah & Akses Mobil Jenazah",
            category = SectionCategory.AREA_KHUSUS.name,
            sortOrder = 2L,
            blocks = listOf(
                ContentBlock(
                    blockId = "zen_1",
                    type = RichBlockType.TEXT.name,
                    text = "PANDUAN PENGAMANAN RUANG ZENAZAH",
                    fontFamily = RichFontFamily.SERIF.name,
                    fontSizeSp = 18L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0B2545"
                ),
                ContentBlock(
                    blockId = "zen_2",
                    type = RichBlockType.TEXT.name,
                    text = "Jaga ketenangan area dan bantu koordinasi serah terima jenazah bersama perawat ruangan serta petugas pemulasaraan secara tertib.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                ),
                ContentBlock(
                    blockId = "zen_3",
                    type = RichBlockType.TEXT.name,
                    text = "Pastikan pintu akses belakang tetap terkunci saat tidak digunakan dan jalur mobil jenazah bebas hambatan parkir.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                )
            )
        ),
        PocketBookSection(
            id = "sec_lantai_1",
            title = "LANTAI 1",
            subtitle = "Poliklinik Rawat Jalan, Farmasi, Laboratorium & Radiologi",
            category = SectionCategory.LANTAI.name,
            sortOrder = 3L,
            blocks = listOf(
                ContentBlock(
                    blockId = "lt1_1",
                    type = RichBlockType.TEXT.name,
                    text = "CHECKLIST PATROLI LANTAI 1",
                    fontFamily = RichFontFamily.MODERN.name,
                    fontSizeSp = 18L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0B2545"
                ),
                ContentBlock(
                    blockId = "lt1_2",
                    type = RichBlockType.TEXT.name,
                    text = "Kontrol ketertiban antrean Poliklinik & Farmasi pada jam layanan pagi-sore. Pastikan seluruh pintu poli terkunci setelah jam praktik selesai.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                ),
                ContentBlock(
                    blockId = "lt1_3",
                    type = RichBlockType.TEXT.name,
                    text = "Periksa panel listrik, ruang Radiologi, serta titik APAR & Hydrant Lantai 1 pada patroli shift malam setiap 2 jam sekali.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                )
            )
        ),
        PocketBookSection(
            id = "sec_lantai_2",
            title = "LANTAI 2",
            subtitle = "Ruang Operasi (OK), ICU/NICU & Rawat Inap Sayap Timur",
            category = SectionCategory.LANTAI.name,
            sortOrder = 4L,
            blocks = listOf(
                ContentBlock(
                    blockId = "lt2_1",
                    type = RichBlockType.TEXT.name,
                    text = "CHECKLIST PATROLI LANTAI 2",
                    fontFamily = RichFontFamily.MODERN.name,
                    fontSizeSp = 18L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0B2545"
                ),
                ContentBlock(
                    blockId = "lt2_2",
                    type = RichBlockType.TEXT.name,
                    text = "Area Ruang Operasi (OK) dan ICU adalah zona steril terbatas. Pastikan hanya petugas berwenang dan keluarga dengan izin jam besuk yang masuk.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.CALLOUT.name,
                    textColorHex = "#0B2545",
                    highlightHex = "#FEF3C7"
                )
            )
        ),
        PocketBookSection(
            id = "sec_lantai_3",
            title = "LANTAI 3",
            subtitle = "Rawat Inap Kelas 1, 2, 3 & Nurse Station",
            category = SectionCategory.LANTAI.name,
            sortOrder = 5L,
            blocks = listOf(
                ContentBlock(
                    blockId = "lt3_1",
                    type = RichBlockType.TEXT.name,
                    text = "CHECKLIST PATROLI LANTAI 3",
                    fontFamily = RichFontFamily.MODERN.name,
                    fontSizeSp = 18L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0B2545"
                ),
                ContentBlock(
                    blockId = "lt3_2",
                    type = RichBlockType.TEXT.name,
                    text = "Tertibkan jam besuk pasien rawat inap sesuai jadwal RSMPP dan himbau keluarga tidak merokok di seluruh area balkon atau tangga darurat.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                )
            )
        ),
        PocketBookSection(
            id = "sec_lantai_4",
            title = "LANTAI 4",
            subtitle = "Rawat Inap VIP/VVIP, Manajemen, Aula & Akses Rooftop",
            category = SectionCategory.LANTAI.name,
            sortOrder = 6L,
            blocks = listOf(
                ContentBlock(
                    blockId = "lt4_1",
                    type = RichBlockType.TEXT.name,
                    text = "CHECKLIST PATROLI LANTAI 4",
                    fontFamily = RichFontFamily.MODERN.name,
                    fontSizeSp = 18L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0B2545"
                ),
                ContentBlock(
                    blockId = "lt4_2",
                    type = RichBlockType.TEXT.name,
                    text = "Pastikan pintu ruang manajemen, aula rapat, serta akses tangga menuju rooftop terkunci aman di luar jam kerja.",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 15L,
                    bulletStyle = RichBulletStyle.BULLET.name
                )
            )
        )
    )

    fun defaultSectionsForUnit(unitId: String): List<PocketBookSection> = when (unitId) {
        DefaultOperationalUnits.UNIT_SATPAM -> defaultPocketBookSections()
        DefaultOperationalUnits.UNIT_PARKIR -> listOf(
            PocketBookSection(
                id = "sec_parkir_gerbang",
                title = "POS GERBANG MASUK & KELUAR",
                subtitle = "Pengaturan Akses Gerbang, Karcis & Pemeriksaan Kendaraan",
                category = SectionCategory.AREA_KHUSUS.name,
                unitId = DefaultOperationalUnits.UNIT_PARKIR,
                sortOrder = 0L,
                blocks = listOf(
                    ContentBlock(
                        blockId = "pk1_1",
                        type = RichBlockType.TEXT.name,
                        text = "SOP UNIT PARKIR — GERBANG UTAMA RSMPP",
                        fontFamily = RichFontFamily.MODERN.name,
                        fontSizeSp = 18L,
                        bold = true,
                        alignment = RichTextAlign.CENTER.name,
                        textColorHex = "#0B2545"
                    ),
                    ContentBlock(
                        blockId = "pk1_2",
                        type = RichBlockType.TEXT.name,
                        text = "Berikan salam ramah kepada setiap pengendara, pastikan karcis/pencatatan kendaraan keluar-masuk sesuai prosedur, dan dahulukan kendaraan darurat.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.CALLOUT.name,
                        textColorHex = "#0D7C7B",
                        highlightHex = "#CCFBF1"
                    ),
                    ContentBlock(
                        blockId = "pk1_3",
                        type = RichBlockType.TEXT.name,
                        text = "Verifikasi STNK / bukti parkir untuk kendaraan yang keluar pada jam malam (21.00–06.00) demi mencegah kehilangan kendaraan.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.BULLET.name
                    )
                )
            ),
            PocketBookSection(
                id = "sec_parkir_zona",
                title = "ZONA PARKIR RODA 2 & RODA 4",
                subtitle = "Penataan Barisan Parkir Pengunjung, Karyawan & Dokter",
                category = SectionCategory.AREA_KHUSUS.name,
                unitId = DefaultOperationalUnits.UNIT_PARKIR,
                sortOrder = 1L,
                blocks = listOf(
                    ContentBlock(
                        blockId = "pk2_1",
                        type = RichBlockType.TEXT.name,
                        text = "ATURAN PENATAAN LAHAN PARKIR",
                        fontFamily = RichFontFamily.MODERN.name,
                        fontSizeSp = 18L,
                        bold = true,
                        alignment = RichTextAlign.CENTER.name,
                        textColorHex = "#0B2545"
                    ),
                    ContentBlock(
                        blockId = "pk2_2",
                        type = RichBlockType.TEXT.name,
                        text = "Pastikan kendaraan terparkir rapi sesuai garis marka, tidak menutup akses hydrant luar, dan jalur putar balik mobil tetap leluasa.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.BULLET.name
                    ),
                    ContentBlock(
                        blockId = "pk2_3",
                        type = RichBlockType.TEXT.name,
                        text = "Jaga area parkir khusus Dokter & Disabilitas agar tidak digunakan oleh kendaraan yang tidak berhak.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.BULLET.name
                    )
                )
            ),
            PocketBookSection(
                id = "sec_parkir_ambulans",
                title = "STERILISASI JALUR AMBULANS & DROP-OFF",
                subtitle = "Area Bebas Parkir Depan IGD & Lobby Utama",
                category = SectionCategory.AREA_KHUSUS.name,
                unitId = DefaultOperationalUnits.UNIT_PARKIR,
                sortOrder = 2L,
                blocks = listOf(
                    ContentBlock(
                        blockId = "pk3_1",
                        type = RichBlockType.TEXT.name,
                        text = "PRIORITAS JALUR DARURAT & DROP-OFF",
                        fontFamily = RichFontFamily.MODERN.name,
                        fontSizeSp = 18L,
                        bold = true,
                        alignment = RichTextAlign.CENTER.name,
                        textColorHex = "#D62828"
                    ),
                    ContentBlock(
                        blockId = "pk3_2",
                        type = RichBlockType.TEXT.name,
                        text = "Dilarang keras kendaraan menunggu atau parkir di jalur Ambulans IGD. Kendaraan pengantar pasien hanya diperbolehkan berhenti sementara (drop-off) lalu segera diarahkan ke area parkir.",
                        fontFamily = RichFontFamily.SANS.name,
                        fontSizeSp = 15L,
                        bold = true,
                        bulletStyle = RichBulletStyle.CALLOUT.name,
                        textColorHex = "#7F1D1D",
                        highlightHex = "#FEE2E2"
                    )
                )
            )
        )
        DefaultOperationalUnits.UNIT_SUPIR -> listOf(
            PocketBookSection(
                id = "sec_supir_ambulans",
                title = "CHECKLIST AMBULANS SIAGA 24 JAM",
                subtitle = "Pemeriksaan Harian Mesin, BBM, Sirine & Kelengkapan Medis",
                category = SectionCategory.AREA_KHUSUS.name,
                unitId = DefaultOperationalUnits.UNIT_SUPIR,
                sortOrder = 0L,
                blocks = listOf(
                    ContentBlock(
                        blockId = "sp1_1",
                        type = RichBlockType.TEXT.name,
                        text = "SOP UNIT SUPIR — KESIAPAN AMBULANS",
                        fontFamily = RichFontFamily.MODERN.name,
                        fontSizeSp = 18L,
                        bold = true,
                        alignment = RichTextAlign.CENTER.name,
                        textColorHex = "#0B2545"
                    ),
                    ContentBlock(
                        blockId = "sp1_2",
                        type = RichBlockType.TEXT.name,
                        text = "Setiap pergantian shift, periksa BBM minimal 3/4 tangki, tekanan ban, oli, air radiator, rem, lampu rotator, sirine, serta brankar & ketersediaan tabung oksigen.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.CALLOUT.name,
                        textColorHex = "#0D7C7B",
                        highlightHex = "#CCFBF1"
                    ),
                    ContentBlock(
                        blockId = "sp1_3",
                        type = RichBlockType.TEXT.name,
                        text = "Pastikan kabin ambulans selalu bersih dan disinfeksi segera setelah mengantar pasien infeksius atau jenazah.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.BULLET.name
                    )
                )
            ),
            PocketBookSection(
                id = "sec_supir_rujukan",
                title = "PROSEDUR RUJUKAN PASIEN & SIRINE",
                subtitle = "Etika Mengemudi Darurat & Koordinasi Perawat Pendamping",
                category = SectionCategory.AREA_KHUSUS.name,
                unitId = DefaultOperationalUnits.UNIT_SUPIR,
                sortOrder = 1L,
                blocks = listOf(
                    ContentBlock(
                        blockId = "sp2_1",
                        type = RichBlockType.TEXT.name,
                        text = "ATURAN RUJUKAN & PENGGUNAAN SIRINE",
                        fontFamily = RichFontFamily.MODERN.name,
                        fontSizeSp = 18L,
                        bold = true,
                        alignment = RichTextAlign.CENTER.name,
                        textColorHex = "#D62828"
                    ),
                    ContentBlock(
                        blockId = "sp2_2",
                        type = RichBlockType.TEXT.name,
                        text = "Utamakan keselamatan pasien, perawat pendamping, dan pengguna jalan. Nyalakan sirine hanya saat membawa pasien gawat darurat dan perlambat laju di setiap persimpangan.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.BULLET.name
                    ),
                    ContentBlock(
                        blockId = "sp2_3",
                        type = RichBlockType.TEXT.name,
                        text = "Konfirmasi alamat RS tujuan dan surat rujukan sebelum berangkat, serta laporkan posisi tiba kepada koordinator IGD.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.BULLET.name
                    )
                )
            ),
            PocketBookSection(
                id = "sec_supir_operasional",
                title = "KENDARAAN OPERASIONAL & LOGBOOK BBM",
                subtitle = "Pencatatan Kilometer, Servis Berkala & Kunci Kendaraan",
                category = SectionCategory.AREA_KHUSUS.name,
                unitId = DefaultOperationalUnits.UNIT_SUPIR,
                sortOrder = 2L,
                blocks = listOf(
                    ContentBlock(
                        blockId = "sp3_1",
                        type = RichBlockType.TEXT.name,
                        text = "ADMINISTRASI & LOGBOOK PERJALANAN",
                        fontFamily = RichFontFamily.MODERN.name,
                        fontSizeSp = 18L,
                        bold = true,
                        alignment = RichTextAlign.CENTER.name,
                        textColorHex = "#0B2545"
                    ),
                    ContentBlock(
                        blockId = "sp3_2",
                        type = RichBlockType.TEXT.name,
                        text = "Catat KM berangkat, KM kembali, tujuan, nama pengguna, dan lampirkan struk pengisian BBM pada buku logbook setiap selesai tugas.",
                        fontFamily = RichFontFamily.DEFAULT.name,
                        fontSizeSp = 15L,
                        bulletStyle = RichBulletStyle.BULLET.name
                    )
                )
            )
        )
        else -> emptyList()
    }

    fun defaultFireAlarmFloors(): List<FireAlarmFloor> = listOf(
        FireAlarmFloor(
            id = "floor_1",
            floorNumber = 1L,
            floorName = "LANTAI 1",
            description = "Lobby Utama, IGD, Poliklinik, Farmasi & Penunjang Medis",
            zones = listOf(
                FireAlarmZone("lt1_z1", 1L, "ZONA 1", listOf("Lobby Utama", "Pendaftaran Rawat Jalan", "Kasir & Informasi"), "Hydrant Box #1 di samping lift utama", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 2L),
                FireAlarmZone("lt1_z2", 2L, "ZONA 2", listOf("Ruang Triase IGD", "Ruang Tindakan IGD", "Observasi IGD"), "APAR Dry Chemical di pintu masuk IGD", aparCount = 3L, hydrantCount = 1L, evacuationRouteCount = 2L),
                FireAlarmZone("lt1_z3", 3L, "ZONA 3", listOf("Poliklinik Penyakit Dalam", "Poliklinik Anak", "Poliklinik Bedah"), "Tangga darurat sisi barat", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 1L),
                FireAlarmZone("lt1_z4", 4L, "ZONA 4", listOf("Instalasi Farmasi", "Gudang Obat Utama", "Ruang Racik"), "APAR CO2 dekat panel listrik Farmasi", aparCount = 2L, hydrantCount = 0L, evacuationRouteCount = 1L),
                FireAlarmZone("lt1_z5", 5L, "ZONA 5", listOf("Laboratorium", "Radiologi / Rontgen", "Ruang Zenazah & Koridor Belakang"), "Hydrant luar di akses ambulans belakang", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 2L)
            )
        ),
        FireAlarmFloor(
            id = "floor_2",
            floorNumber = 2L,
            floorName = "LANTAI 2",
            description = "Kamar Operasi (OK), ICU/NICU, Kebidanan & Rawat Inap",
            zones = listOf(
                FireAlarmZone("lt2_z1", 1L, "ZONA 1", listOf("Koridor Lift Lantai 2", "Ruang Tunggu Keluarga OK", "Nurse Station Tengah"), "Hydrant Box Lt.2 Tengah", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 2L),
                FireAlarmZone("lt2_z2", 2L, "ZONA 2", listOf("Kamar Operasi 1 (OK-1)", "Kamar Operasi 2 (OK-2)", "Ruang Pemulihan (RR)"), "Panel Gas Medis dekat pintu OK", aparCount = 3L, hydrantCount = 0L, evacuationRouteCount = 1L),
                FireAlarmZone("lt2_z3", 3L, "ZONA 3", listOf("Ruang Bersalin (VK)", "Ruang Perinatologi", "Ruang Nifas"), "APAR tersedia di lorong VK", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 1L),
                FireAlarmZone("lt2_z4", 4L, "ZONA 4", listOf("Ruang ICU Dewasa", "Ruang Isolasi ICU", "Panel Listrik Sayap Timur", "Koridor Timur Lantai 2"), "PRIORITAS EVAKUASI PASIEN KRITIS • Hydrant Box Timur #2", aparCount = 3L, hydrantCount = 1L, evacuationRouteCount = 2L),
                FireAlarmZone("lt2_z5", 5L, "ZONA 5", listOf("Ruang Rawat Inap Cempaka 201-206", "Pantry Lantai 2", "Tangga Darurat Timur"), "Jalur evakuasi menuju Titik Kumpul Timur", aparCount = 2L, hydrantCount = 0L, evacuationRouteCount = 2L)
            )
        ),
        FireAlarmFloor(
            id = "floor_3",
            floorNumber = 3L,
            floorName = "LANTAI 3",
            description = "Bangsal Rawat Inap Utama & Ruang Perawatan Anak",
            zones = listOf(
                FireAlarmZone("lt3_z1", 1L, "ZONA 1", listOf("Lobby Lift Lantai 3", "Nurse Station Utama", "Ruang Linen Bersih"), "Hydrant Box Lt.3 Tengah", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 2L),
                FireAlarmZone("lt3_z2", 2L, "ZONA 2", listOf("Ruang Perawatan Anak 301-305", "Ruang Bermain Anak"), "APAR dekat Nurse Station Barat", aparCount = 2L, hydrantCount = 0L, evacuationRouteCount = 1L),
                FireAlarmZone("lt3_z3", 3L, "ZONA 3", listOf("Ruang Rawat Inap Kelas 2 (306-312)", "Koridor Tengah"), "Jalur tangga darurat barat", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 1L),
                FireAlarmZone("lt3_z4", 4L, "ZONA 4", listOf("Ruang Rawat Inap Kelas 1 (313-318)", "Ruang Dokter Jaga"), "APAR & Alarm Manual Push Button Timur", aparCount = 2L, hydrantCount = 0L, evacuationRouteCount = 1L),
                FireAlarmZone("lt3_z5", 5L, "ZONA 5", listOf("Ruang Isolasi Tekanan Negatif", "Gudang Alkes Lt.3", "Panel MDP Lt.3"), "Gunakan APAR CO2 untuk panel listrik", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 1L)
            )
        ),
        FireAlarmFloor(
            id = "floor_4",
            floorNumber = 4L,
            floorName = "LANTAI 4",
            description = "Kamar VIP/VVIP, Kantor Manajemen, Server IT & Aula",
            zones = listOf(
                FireAlarmZone("lt4_z1", 1L, "ZONA 1", listOf("Ruang VIP 401-404", "Ruang VVIP Suite 405"), "Hydrant Box Lt.4 Tengah", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 1L),
                FireAlarmZone("lt4_z2", 2L, "ZONA 2", listOf("Ruang Direktur & Manajemen", "Ruang HRD & Keuangan"), "APAR dekat pintu utama manajemen", aparCount = 2L, hydrantCount = 0L, evacuationRouteCount = 1L),
                FireAlarmZone("lt4_z3", 3L, "ZONA 3", listOf("Ruang Server IT", "Ruang CCTV & Kontrol Keamanan"), "WAJIB APAR CO2 / Clean Agent (Jangan Air)", aparCount = 3L, hydrantCount = 0L, evacuationRouteCount = 1L),
                FireAlarmZone("lt4_z4", 4L, "ZONA 4", listOf("Aula Pertemuan RSMPP", "Ruang Diklat"), "Tangga darurat timur & barat", aparCount = 2L, hydrantCount = 1L, evacuationRouteCount = 2L),
                FireAlarmZone("lt4_z5", 5L, "ZONA 5", listOf("Akses Tangga Rooftop", "Ruang Mesin Lift", "Ruang Panel AHU"), "Pastikan pemutus listrik utama terpantau", aparCount = 2L, hydrantCount = 0L, evacuationRouteCount = 1L)
            )
        )
    )

    fun defaultEmergencyContacts(): List<EmergencyContact> = listOf(
        EmergencyContact(
            id = "contact_damkar",
            name = "Pemadam Kebakaran (Damkar)",
            phoneNumber = "113",
            alternatePhone = "",
            category = EmergencyContactCategory.DARURAT.name,
            unitOrAgency = "Dinas Pemadam Kebakaran",
            addressOrLocation = "Pos Damkar Terdekat",
            notes = "Siaga 24 jam. Sebutkan titik gedung, lantai, dan zona fire alarm RS Mitra Plumbon.",
            pinned = true,
            sortOrder = 1L
        ),
        EmergencyContact(
            id = "contact_polsek",
            name = "Polsek / Call Center Polri",
            phoneNumber = "110",
            alternatePhone = "",
            category = EmergencyContactCategory.KEAMANAN.name,
            unitOrAgency = "Kepolisian Sektor Setempat",
            addressOrLocation = "Polsek Terdekat",
            notes = "Koordinasi gangguan kamtibmas, pencurian, atau pengamanan darurat area rumah sakit.",
            pinned = true,
            sortOrder = 2L
        ),
        EmergencyContact(
            id = "contact_ambulans",
            name = "Ambulans & Kegawatdaruratan Medis",
            phoneNumber = "119",
            alternatePhone = "",
            category = EmergencyContactCategory.MEDIS.name,
            unitOrAgency = "PSC 119 / IGD Darurat",
            addressOrLocation = "Layanan Tanggap Medis 24 Jam",
            notes = "Koordinasi rujukan darurat atau bantuan ambulans eksternal.",
            pinned = true,
            sortOrder = 3L
        ),
        EmergencyContact(
            id = "contact_pln",
            name = "Call Center PLN (Gangguan Listrik)",
            phoneNumber = "123",
            alternatePhone = "",
            category = EmergencyContactCategory.UTILITAS.name,
            unitOrAgency = "PT PLN (Persero)",
            addressOrLocation = "Layanan Gangguan 24 Jam",
            notes = "Laporkan pemadaman listrik mendadak atau gangguan gardu; koordinasikan dengan teknisi genset.",
            pinned = false,
            sortOrder = 4L
        ),
        EmergencyContact(
            id = "contact_bpbd",
            name = "BPBD / SAR Tanggap Bencana",
            phoneNumber = "117",
            alternatePhone = "115",
            category = EmergencyContactCategory.DARURAT.name,
            unitOrAgency = "BNPB / BPBD & Basarnas",
            addressOrLocation = "Pusdalops Penanggulangan Bencana",
            notes = "Hubungi saat banjir, gempa bumi, atau evakuasi bencana skala besar.",
            pinned = false,
            sortOrder = 5L
        ),
        EmergencyContact(
            id = "contact_pos_satpam",
            name = "Pos Utama Satpam RSMPP",
            phoneNumber = "100",
            alternatePhone = "",
            category = EmergencyContactCategory.INTERNAL.name,
            unitOrAgency = "Unit Keamanan RS Mitra Plumbon Patrol",
            addressOrLocation = "Pos Gerbang & Lobby Utama",
            notes = "Nomor ekstensi internal pos komando satpam (silakan edit sesuai nomor aktif rumah sakit).",
            pinned = true,
            sortOrder = 6L
        )
    )
}
