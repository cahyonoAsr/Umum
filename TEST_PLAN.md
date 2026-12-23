# Test Plan Lengkap — Aplikasi UmumRsmpp (RS Mitra Plumbon Patrol)

Dokumen ini berisi rencana pengujian menyeluruh (*End-to-End Test Plan*) yang mencakup skenario normal (*positive case*), validasi kesalahan input (*negative case*), dan kasus batas (*edge case*) untuk seluruh modul fitur aplikasi **UmumRsmpp**, selaras dengan rangkaian pengujian otomatis (44 tes JUnit4 + Robolectric + Jetpack Compose UI + 13 tes Firestore Security Rules).

---

## Ringkasan Cakupan Modul

| Kode | Modul Fitur | Otomatisasi Terverifikasi |
| --- | --- | --- |
| **M1** | Autentikasi Google & Pendaftaran Akun | `SatpamBusinessLogicUnitTest`, `RsmppComposeUiRobolectricTest` |
| **M2** | Kontrol Akses, Role & Isolasi Per-Unit | `SatpamBusinessLogicUnitTest`, `RsmppComposeUiRobolectricTest`, `firestore.test.js` |
| **M3** | Buku Saku & Editor Word/Office Full-Screen | `SatpamBusinessLogicUnitTest`, `RsmppComposeUiRobolectricTest` |
| **M4** | Zona Fire Alarm & Tanggap Darurat | `RsmppComposeUiRobolectricTest`, `SevenLayerOfflineSyncRobolectricTest` |
| **M5** | Laporan Kejadian, Isolasi Akun, Templet Admin, Notifikasi & Share WA | `SatpamBusinessLogicUnitTest`, `SevenLayerOfflineSyncRobolectricTest`, `RsmppComposeUiRobolectricTest`, `firestore.test.js` |
| **M6** | Dokumen Keamanan & Kategori Dinamis Admin | `SatpamBusinessLogicUnitTest`, `RsmppComposeUiRobolectricTest`, `firestore.test.js` |
| **M7** | Keamanan URL (Anti-SSRF), Path Confinement & Media Helper | `SatpamBusinessLogicUnitTest`, `SevenLayerOfflineSyncRobolectricTest` |
| **M8** | Database 7-Lapis (L1 RAM, L2 Room SQLite, L4 Write-Ahead Sync Journal) | `SevenLayerOfflineSyncRobolectricTest` |
| **M9** | Aturan Keamanan Cloud Firestore (Zero-Trust Security Rules) | `firestore.test.js` |

---

## Modul M1 — Autentikasi Google & Pendaftaran Akun

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M1-01** | Normalisasi Email ke Kunci Dokumen (Positive) | Modul `SatpamModels` aktif | Panggil `normalizeEmailToKey` dengan email huruf kapital, spasi tepi, tanda titik, dan simbol `+` | `"  SaputraGadel@Gmail.COM  "`, `"petugas.satpam+01@rsmpp.co.id"` | Menghasilkan kunci deterministik huruf kecil tanpa simbol non-alfanumerik: `"saputragadel_gmail_com"` dan `"petugas_satpam_01_rsmpp_co_id"` |
| **TC-M1-02** | Normalisasi Email Kosong & Simbol (Edge) | Modul `SatpamModels` aktif | Panggil `normalizeEmailToKey` dengan input spasi kosong dan simbol saja | `"   "`, `"@@@"` | Input kosong mengembalikan `""`, simbol menjadi `"___"` tanpa exception |
| **TC-M1-03** | Validasi Form Pendaftaran Kosong (Negative) | Pengguna login Google dengan akun belum terdaftar | 1. Buka `AccountRegistrationScreen`<br>2. Biarkan kolom Jabatan kosong<br>3. Periksa status tombol Daftar | Nama: `"Andi Pratama"`, Jabatan: `""`, Unit: `SATPAM` | Tombol `registration_submit_button` dalam kondisi nonaktif (*disabled*) sehingga pendaftaran kosong dicegah |
| **TC-M1-04** | Pengiriman Form Pendaftaran Akun (Positive) | Pengguna login Google dengan akun belum terdaftar | 1. Isi Nama Lengkap dan Jabatan<br>2. Pilih chip Unit `SATPAM`<br>3. Klik tombol Kirim Pendaftaran | Nama: `"Andi Pratama"`, Jabatan: `"Anggota SATPAM"`, Unit: `unit_satpam` | Callback `onSubmitRegistration` terpanggil dengan parameter nama, jabatan, dan `unit_satpam` yang tepat |
| **TC-M1-05** | Tampilan Status Menunggu Konfirmasi (Positive) | Pengguna sudah mengirim permohonan pendaftaran berstatus `PENDING` | 1. Muat `AccountRegistrationScreen` dengan `ownRequestState = PENDING`<br>2. Amati tampilan layar | Email: `"petugas@gmail.com"`, Nama: `"Rizky Ramadhan"`, Status: `"PENDING"` | Layar menampilkan `registration_waiting_view` dengan identitas pendaftar dan pesan menunggu verifikasi Admin Utama |
| **TC-M1-06** | Parsing Status Pendaftaran Tidak Dikenal (Edge) | Model `RegistrationRequest` aktif | Inisialisasi `RegistrationRequest` dengan status `"PENDING"`, `"APPROVED"`, `"REJECTED"`, dan `"INVALID_STATUS"` | `status = "INVALID_STATUS"` | Status valid dipetakan ke enum yang sesuai; status tidak dikenal secara aman fallback ke `RegistrationRequestStatus.PENDING` |

---

## Modul M2 — Kontrol Akses, Role & Isolasi Per-Unit

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M2-01** | Matriks Hak Akses Super Admin (Positive) | Akun login `saputragadel@gmail.com` (`SUPER_ADMIN`) | Evaluasi seluruh properti izin pada `UserAccessProfile` | `role = SUPER_ADMIN`, `isRegistered = true`, `assignedUnitId = "ALL"` | `canModifyData`, `canManageAccess`, `hasAllUnitsAccess`, `hasSecurityDocumentAccess`, `canCreateIncidentReports`, dan `canManageSecurityArchives` semuanya `true` |
| **TC-M2-02** | Matriks Hak Akses Viewer Terdaftar (Positive) | Akun petugas terdaftar di unit `SATPAM` atau `SUPIR` (`VIEWER`) | Evaluasi properti izin `UserAccessProfile` | `role = VIEWER`, `isRegistered = true`, `assignedUnitId = "unit_satpam"` / `"unit_supir"` | Dapat membuat laporan kejadian & melihat/download dokumen (`true`), tetapi `canModifyData`, `canManageAccess`, dan `canManageSecurityArchives` bernilai `false` |
| **TC-M2-03** | Akun Belum Terdaftar Diblokir (Negative) | Akun Google belum disetujui admin | Evaluasi properti izin `UserAccessProfile` | `isRegistered = false`, `assignedUnitId = ""` | Seluruh flag izin termasuk akses dokumen dan buat laporan bernilai `false` |
| **TC-M2-04** | Controller Unit Tidak Bisa Kelola Akses & Arsip Admin (Negative) | Akun `AUTHORIZED_CONTROLLER` unit `PARKIR` | Evaluasi properti izin `UserAccessProfile` | `role = AUTHORIZED_CONTROLLER`, `assignedUnitId = "unit_parkir"` | `canModifyData = true`, tetapi `canManageAccess = false`, `hasAllUnitsAccess = false`, dan `canManageSecurityArchives = false` |
| **TC-M2-05** | Persetujuan Pendaftaran & Pemberian Akses Manual (Positive) | Admin Utama membuka `AccessControlScreen` dengan 1 permohonan `PENDING` | 1. Gulir ke kartu `pending_registration_card_req_1`<br>2. Klik `Konfirmasi`<br>3. Isi form pemberian akses manual (email, nama, toggle edit) dan klik Simpan | Permohonan `req_1` (`anggota1@gmail.com`); Grant manual: `baru@gmail.com`, `canEdit = true` | Permohonan `req_1` memicu `onApproveRegistration`, dan form manual memicu `onGrantAccess` dengan email `"baru@gmail.com"` serta `canEdit = true` |
| **TC-M2-06** | Unit Operasional Default (Positive) | Sistem belum memiliki data unit kustom | Panggil `DefaultOperationalUnits.defaults()` | - | Tersedia tepat 3 unit standar berurutan: `unit_satpam`, `unit_parkir`, dan `unit_supir` |

---

## Modul M3 — Buku Saku & Editor Word/Office Full-Screen

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M3-01** | Round-Trip Codec Gaya Word/Office (Positive) | `ArchiveWordDescriptionCodec` tersedia | 1. Encode `WordDocumentState` dengan font Serif, 20sp, Bold, Italic, Underline, Align Center, Numbered, warna teks & highlight<br>2. Parse kembali hasilnya | Teks: `"Laporan apel pagi shift 1 selesai aman."`, `SERIF`, `20L`, `CENTER` | String hasil encode diawali `[[RSMPP_WORD:`, `stripMetadata` mengembalikan teks murni, dan `parse` mengembalikan seluruh atribut gaya secara identik |
| **TC-M3-02** | Optimasi Encode Gaya Standar (Positive) | `WordDocumentState` menggunakan gaya default | Panggil `ArchiveWordDescriptionCodec.encode` | Teks: `"  Catatan standar tanpa styling  "` | Menghasilkan teks bersih tanpa header metadata `[[RSMPP_WORD:` |
| **TC-M3-03** | Penanganan Header Codec Rusak/Tidak Valid (Negative) | String deskripsi dengan header terpotong atau nilai tidak valid | Panggil `parse` dan `stripMetadata` pada string rusak & nilai ukuran 999sp | `"[[RSMPP_WORD:font=SERIF;size=999\nIsi..."`, `"[[RSMPP_WORD:font=COMIC;size=999;color=red]]\nHalo"` | Tidak terjadi crash; teks tetap utuh, font tidak valid fallback ke `DEFAULT`, ukuran dibatasi maksimal `32L`, warna non-hex fallback ke `#0F172A` |
| **TC-M3-04** | Batas Maksimal Karakter Firestore 6000 Char (Edge) | Input teks sangat panjang (8000 karakter) dengan styling | Panggil `encode(state, maxTotalChars = 6000)` dan uji juga teks kosong `"   \n  "` | `"A".repeat(8000)` + `bold = true, align = JUSTIFY` | Teks kosong menghasilkan `""`; teks panjang terpotong rapi `<= 6000` karakter dengan header gaya tetap valid saat di-parse |
| **TC-M3-05** | Toolbar Office di Atas pada Editor Word Full-Screen (Positive) | Pengguna membuka `FullScreenWordTextEditor` | 1. Verifikasi `word_editor_top_ribbon`, tombol Font, Bold, Italic, dan Align Center tampil di bagian atas<br>2. Aktifkan Bold, Italic, Align Center<br>3. Ketik teks dan klik Simpan | Teks: `"Kronologi kejadian di area parkir utara."` | Toolbar Office tampil jelas di atas tanpa menutupi area ketik; `onSave` menerima `WordDocumentState` dengan `bold = true`, `italic = true`, `alignment = CENTER` |
| **TC-M3-06** | Normalisasi Rotasi & Enum ContentBlock (Edge) | Model `ContentBlock` aktif | Uji sudut rotasi negatif (`-90`) dan berlebih (`450`) serta tipe blok tidak dikenal | `rotationDegrees = -90L`, `450L`; `type = "UNKNOWN"` | Sudut dinormalisasi ke `270` dan `90`; tipe blok tidak dikenal fallback ke `RichBlockType.TEXT` |

---

## Modul M4 — Zona Fire Alarm & Tanggap Darurat

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M4-01** | Pemetaan Cepat Lokasi Alarm Darurat (Positive) | Data lantai & zona Fire Alarm tersedia di `FireAlarmScreen` | 1. Pilih chip lantai `alarm_floor_chip_1`<br>2. Pilih chip zona `alarm_zone_chip_1` | Lantai 1 Gedung Utama, Zona 1 (`Ruang IGD`, `Ruang Farmasi`) | Kartu peringatan `alarm_result_alert_card` tampil mencolok beserta daftar ruangan (`Ruang IGD`) |
| **TC-M4-02** | Pembatasan Tombol Tambah Lantai untuk Non-Admin (Negative) | Pengguna non-editor (`canModifyData = false`) membuka `FireAlarmScreen` | Periksa keberadaan FAB `add_fire_floor_fab` | `canModifyData = false` | FAB `add_fire_floor_fab` tidak dirender (`assertDoesNotExist`) |
| **TC-M4-03** | Serialisasi JSON Zona Fire Alarm & Fallback Korupsi (Edge) | `SevenLayerJsonCodec` aktif | Encode/decode daftar `FireAlarmZone` valid dan coba decode JSON rusak `"not-json"` | Zona 1: `rooms = ["IGD", "Triase"]` | Data valid tersimpan & terbaca identik; JSON rusak mengembalikan `emptyList()` tanpa crash |

---

## Modul M5 — Laporan Kejadian, Isolasi Akun, Templet Admin, Notifikasi & Share WhatsApp

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M5-01** | Format Pesan Share WhatsApp Laporan Kejadian (Positive) | Objek `SecurityArchive` tipe `INCIDENT_REPORT` berisi teks berformat Word | Panggil `toWhatsAppIncidentMessage()` | Judul: `"Temuan Pintu Gudang Terbuka"`, Jam: `"22:15"`, Lokasi: `"Gudang Farmasi Lantai 1"`, Pelapor: `"Budi Santoso"` (`SATPAM`) | Pesan berisi format bold WhatsApp (`*LAPORAN KEJADIAN — RS MITRA PLUMBON PATROL*`, judul, tanggal Indonesia, waktu WIB, lokasi, petugas, status admin) dan **bebas** tag internal `[[RSMPP_WORD:` |
| **TC-M5-02** | Format WhatsApp dengan Field Opsional Kosong (Edge) | Laporan minimal tanpa jam, lokasi, atau petugas | Panggil `toWhatsAppIncidentMessage()` dan `toPlainTextReport()` | `eventTime = ""`, `location = ""`, `adminConfirmed = true` | Baris `*Waktu:*` dan `*Lokasi:*` disembunyikan secara rapi; status admin tampil `"Sudah Dikonfirmasi"` |
| **TC-M5-03** | Eksekusi Intent Share WhatsApp & Penolakan Teks Kosong (Positive & Negative) | Context Android aktif (`ArchiveFileManager.shareTextToWhatsApp`) | 1. Panggil dengan teks spasi `"   "`<br>2. Panggil dengan isi laporan valid | Teks kosong `"   "`; Teks valid `*LAPORAN KEJADIAN...` | Teks kosong mengembalikan `Result.failure`; teks valid meluncurkan Intent `ACTION_SEND` (`text/plain`) atau `ACTION_CHOOSER` dengan `EXTRA_TEXT` yang sama persis |
| **TC-M5-04** | User Biasa: Pakai Templet Admin & Tanpa Upload Foto/File (Positive & Negative) | Pengguna terdaftar (`canModifyData = false`) di tab Laporan Kejadian | 1. Verifikasi tombol kelola templet, Share WA, Edit, Hapus tidak muncul di kartu<br>2. Klik FAB buat laporan<br>3. Pilih chip templet `tpl_patroli`<br>4. Periksa tombol upload foto & file | Templet: `"Templet Patroli Malam"` -> judul default `"Laporan Patroli Shift Malam"` | Judul otomatis terisi dari templet Admin; tombol `archive_upload_photo_button` dan `archive_upload_doc_button` **tidak ada** pada form Laporan Kejadian |
| **TC-M5-05** | Admin Utama: Kelola Templet, Share WA, Edit & Hapus Laporan (Positive) | Admin Utama (`canModifyData = true`) di tab Laporan Kejadian | 1. Verifikasi kartu kelola templet & tombol `Share WA`, `Edit`, `Hapus` tampil pada kartu laporan<br>2. Klik kartu untuk buka detail dialog<br>3. Verifikasi tombol `Share WA`, `Edit`, `Hapus` di detail dialog<br>4. Klik Hapus lalu konfirmasi hapus | Laporan `inc_admin_1`: `"Kendaraan Menghalangi Ambulans"` | Seluruh kontrol Admin tampil lengkap dan konfirmasi hapus memanggil `onDeleteArchive` dengan ID `"inc_admin_1"` |
| **TC-M5-06** | Dialog Notifikasi Laporan Kejadian Admin (Positive) | Admin membuka `IncidentNotificationDialog` dengan laporan belum dibaca & belum dikonfirmasi | Klik tombol `Tandai Dibaca`, `Konfirmasi`, `Share WA`, `Edit`, dan `Hapus` pada kartu notifikasi | `inc_notif_1`: `readByAdmin = false`, `adminConfirmed = false` | Kelima callback (`onMarkRead(true)`, `onConfirm`, `onShareWhatsApp`, `onEdit`, `onDelete`) terpanggil dengan tepat |
| **TC-M5-07** | Mapping Status Templet `ARSIP` ke `SELESAI` (Edge) | Model `IncidentTemplate` dengan `defaultStatus = "ARSIP"` dan body ber-header Word | Evaluasi `parsedDefaultStatus` dan `plainBodyTemplate` | `defaultStatus = "ARSIP"`, `bodyTemplate = "[[RSMPP_WORD:b=1]]\n1. Kronologi:"` | `parsedDefaultStatus` dipetakan ke `SELESAI`, dan `plainBodyTemplate` bersih dari header metadata |

---

## Modul M6 — Dokumen Keamanan & Kategori Dinamis Admin

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M6-01** | Non-Admin Hanya Lihat & Download Dokumen (Positive & Negative) | Pengguna terdaftar non-Admin (`canModifyData = false`) membuka `SecurityArchiveScreen` | 1. Pindah ke tab `Dokumen`<br>2. Periksa FAB upload, tombol Kelola Kategori, Edit, Hapus<br>3. Klik kartu dokumen `doc_1` | Dokumen: `"SOP Penerimaan Tamu VIP"` (`sop_tamu.txt`) | FAB upload, Kelola Kategori, Edit, dan Hapus tidak muncul; detail dokumen terbuka dengan tombol `archive_detail_download_button` aktif |
| **TC-M6-02** | Admin Tambah & Validasi Kategori Dokumen Dinamis (Positive & Negative) | Admin Utama (`canModifyData = true`) di tab Dokumen | 1. Klik tombol `Kelola Kategori Dokumen`<br>2. Klik `Tambah`<br>3. Verifikasi tombol Simpan nonaktif saat nama kosong<br>4. Isi nama kategori baru dan klik Simpan | Kategori baru: `"Inventaris HT & Kunci"` | Validasi mencegah simpan nama kosong; setelah diisi, `onAddDocumentCategory` terpanggil dengan `"Inventaris HT & Kunci"` |
| **TC-M6-03** | Admin Upload Dokumen Tetap Memiliki Upload Foto & File (Positive) | Admin Utama (`canModifyData = true`) di tab Dokumen | 1. Klik FAB tambah dokumen<br>2. Gulir ke bagian lampiran | Mode: `SECURITY_DOCUMENT` | Tombol `archive_upload_photo_button` dan `archive_upload_doc_button` tampil dan siap dipakai khusus untuk Dokumen Keamanan |
| **TC-M6-04** | Deteksi Lampiran PDF vs Gambar & Format Teks Dokumen (Positive) | Model `SecurityArchive` tipe `SECURITY_DOCUMENT` | Evaluasi `hasAttachment`, `isImageAttachment`, `needsAdminReview`, dan `toPlainTextReport()` | `sop_jaga.pdf` (`application/pdf`) vs `denah.PNG` (`image/png`) | PDF -> `isImageAttachment = false`, PNG -> `true`; `needsAdminReview = false` untuk dokumen; teks arsip memuat nomor dokumen |

---

## Modul M7 — Keamanan URL (Anti-SSRF), Path Confinement & Media Helper

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M7-01** | Blokir URL Tidak Aman / SSRF (Negative) | `SafeUrlValidator.isSafeHttpsUrl` aktif | Uji 19 pola URL berbahaya (HTTP, FTP, `javascript:`, `user:pass@`, `localhost`, `127.0.0.1`, `169.254.169.254`, `10.0.0.1`, `192.168.1.1`, `[::1]`, port non-443, panjang > 2048) | `https://169.254.169.254/latest/meta-data/`, `http://example.com/a.pdf`, dll. | Seluruh 19 URL berbahaya ditolak (`false`) |
| **TC-M7-02** | Confinement Path Traversal pada File Lokal (Positive & Negative) | Direktori dasar sementara (`safe_downloads`) | Panggil `SafeUrlValidator.resolveConfinedFile` dengan nama valid, `"../../etc/passwd"`, `".."`, `"."`, dan spasi kosong | `"laporan_2026.pdf"`, `"../../etc/passwd"`, `".."`, `"."`, `"   "` | Nama valid & `"../../etc/passwd"` dikurung di dalam `safe_downloads`; `".."` dan `"."` melempar `SecurityException`; spasi fallback aman ke `file.bin` |
| **TC-M7-03** | Sanitasi Nama File Unduhan terhadap Titik Ganda (`..`) (Edge) | `ArchiveFileManager.sanitizeFileName` aktif | Uji input normal, slash, titik ganda (`".."`, `"..."`, `"../../evil.pdf"`), dan kosong | `"SOP Keamanan"`, `".."`, `"../../evil.pdf"`, `"   "` | Menghasilkan nama file aman tanpa urutan `..` atau karakter terlarang (`"SOP_Keamanan.pdf"`, `"arsip_keamanan.pdf"`) |
| **TC-M7-04** | Validasi Tanggal ISO, Format Indonesia & Ukuran File (Positive, Negative, Edge) | `ArchiveFileManager` aktif | Uji konversi tanggal valid/tidak valid (`2026-02-30`), format tanggal pendek/panjang, dan format ukuran byte (`-10`, `0`, `512`, `1024`, `1.5 MB`) | `"2026-12-21"`, `"2026-02-30"`, `0L`, `512L`, `1024L`, `1572864L` | Tanggal valid round-trip akurat; tanggal invalid mengembalikan `null`; ukuran file terformat `""`, `"512 B"`, `"1.0 KB"`, `"1.50 MB"` |
| **TC-M7-05** | Resolusi Lampiran Data URL & Cache Foto Original (Positive & Negative) | Robolectric context aktif | 1. Decode `data:text/plain;base64,...`<br>2. Tolak HTTP/FTP/kosong<br>3. Uji `OriginalPhotoStore.getLocalCachedFile` dengan ID `"../../etc/passwd"`<br>4. Uji `MediaHelper.renderSignatureToDataUrl` kosong vs goresan valid | Base64 `"Isi dokumen SOP RSMPP"`, assetId `"../../etc/passwd"`, strokes TTD | Data URL ter-decode persis; HTTP/FTP ditolak; file cache terkunci di folder `rsmpp_media`; TTD valid menghasilkan `data:image/png;base64,...` |

---

## Modul M8 — Database 7-Lapis & Sinkronisasi Offline/Online

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M8-01** | Lapis 1 RAM Hot Cache & Pembersihan Logout (Positive) | `MemoryL1Cache` bersih | Simpan profil akses, unit, dan arsip; baca kembali; periksa hit/write counter; panggil `clearAll()` | 1 profil + 3 unit + 1 arsip | Seluruh pembacaan kembali instan (`hitCount +3`, `totalCachedEntries = 5`); setelah `clearAll()`, entri kembali `0` |
| **TC-M8-02** | Lapis 2 Room DAO: Isolasi Laporan Kejadian Antar Akun (Positive & Negative) | Database Room in-memory berisi laporan User A, laporan User B, dan 1 Dokumen Keamanan | Jalankan `getAllSecurityArchives()` (Admin) dan `getIsolatedSecurityArchives(uid_user_a, includeSecurityDocuments = true)` (User A) | `inc_a` (User A), `inc_b` (User B), `doc_sop_1` (Admin) | Admin melihat 3 arsip; User A **hanya** melihat `inc_a` dan `doc_sop_1`, **tidak pernah** melihat `inc_b` |
| **TC-M8-03** | Lapis 2 Room DAO: Isolasi Buku Saku Per-Unit (Positive) | Database Room menyimpan bab unit `SATPAM` dan `PARKIR` | Jalankan `replacePocketBookSectionsForUnit(UNIT_SATPAM, ...)` | Bab baru `sec_satpam_v2` untuk `unit_satpam` | Data `unit_satpam` diperbarui ke v2 sementara data `unit_parkir` tetap utuh tidak terhapus |
| **TC-M8-04** | Lapis 4 Write-Ahead Sync Journal (Offline -> Online) (Positive & Edge) | Database Room aktif | 1. Catat 2 mutasi `PENDING` (`CREATE`, `UPDATE`)<br>2. Amati `observePendingSyncCount()`<br>3. Ubah status menjadi `SYNCED` dan `FAILED`<br>4. Jalankan `pruneOldSyncedJournal` | `inc_101` (`oldTs`), `inc_102` (`nowTs`, error `"Offline timeout"`) | Pending count turun dari `2` ke `0`; entri `SYNCED` lama dibersihkan tepat waktu tanpa menghapus log kegagalan terbaru |
| **TC-M8-05** | Persistensi Profil, Fire Alarm, TTD & Clear Cache (Positive) | Database Room aktif | Simpan & baca profil akses, lantai fire alarm, tanda tangan pengesahan, lalu panggil `clearAllCachedData()` | `uid_1`, `fl_1`, `sig_1` | Seluruh domain entity round-trip tanpa kehilangan data; `clearAllCachedData()` mengosongkan semua tabel dengan bersih |

---

## Modul M9 — Aturan Keamanan Cloud Firestore (Zero-Trust Security Rules)

| ID Tes | Nama Fitur | Prasyarat | Langkah Pengujian | Data Uji | Hasil yang Diharapkan (Expected Result) |
| --- | --- | --- | --- | --- | --- |
| **TC-M9-01** | Isolasi Baca/Tulis Laporan Kejadian Antar Akun di Server (Negative & Positive) | Firestore Emulator aktif (`firestore.test.js`) | User A membuat laporan, User B mencoba baca/edit/hapus laporan User A, Super Admin membaca & mengelola | `uid_user_a`, `uid_user_b`, `saputragadel@gmail.com` | User B ditolak (`PERMISSION_DENIED`); User A hanya melihat miliknya; Super Admin dapat baca, tandai baca, konfirmasi, edit, dan hapus |
| **TC-M9-02** | Akses Dokumen Keamanan & Kategori Dinamis di Server (Positive & Negative) | Firestore Emulator aktif (`firestore.test.js`) | User terdaftar membaca `security_archives` (`SECURITY_DOCUMENT`) & `document_categories`; User mencoba upload dokumen atau mengubah kategori; Admin upload & kelola kategori | Akun `VIEWER` terdaftar vs `SUPER_ADMIN` | User terdaftar dapat membaca semua dokumen & kategori, ditolak saat upload/edit/hapus dokumen maupun kategori; hanya Super Admin yang diizinkan menulis |
| **TC-M9-03** | Akses Templet Laporan Kejadian di Server (Positive & Negative) | Firestore Emulator aktif (`firestore.test.js`) | User terdaftar membaca `/incident_templates`; User mencoba membuat/menghapus templet; Super Admin membuat/edit/hapus templet | Akun terdaftar vs `SUPER_ADMIN` | Pembacaan diizinkan bagi akun terdaftar; penulisan/penghapusan hanya diizinkan untuk Super Admin (`saputragadel@gmail.com`) |
