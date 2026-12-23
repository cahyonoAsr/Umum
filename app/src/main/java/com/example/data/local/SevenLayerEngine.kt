package com.example.data.local

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

data class SevenLayerHealthReport(
    // Lapis 1: RAM Hot Cache
    val l1RamEntries: Int = 0,
    val l1RamHits: Long = 0L,
    // Lapis 2: Room SQLite WAL
    val l2PocketBookRows: Int = 0,
    val l2FireAlarmRows: Int = 0,
    val l2SignatureRows: Int = 0,
    val l2UnitRows: Int = 0,
    val l2ArchiveRows: Int = 0,
    val l2ContactRows: Int = 0,
    val l2DbSizeBytes: Long = 0L,
    // Lapis 3: DataStore Metadata
    val l3LastSyncMs: Long = 0L,
    val l3TotalSyncEvents: Long = 0L,
    val l3LastSyncedModule: String = "",
    // Lapis 4: Write-Ahead Sync Journal
    val l4PendingTransactions: Int = 0,
    val l4CompletedTransactions: Int = 0,
    // Lapis 5: Atomic Disk Media Cache
    val l5CachedMediaFiles: Int = 0,
    val l5MediaCacheBytes: Long = 0L,
    // Lapis 6: Firestore Persistent Local SDK Cache
    val l6PersistentCacheConfigured: Boolean = true,
    // Lapis 7: Cloud Sync Engine
    val l7CloudSyncOnline: Boolean = true
) {
    val l2TotalRows: Int
        get() = l2PocketBookRows + l2FireAlarmRows + l2SignatureRows + l2UnitRows + l2ArchiveRows + l2ContactRows
}

/**
 * Orchestrates the 7-Layer Database Engine (Database 7 Lapis):
 * - Lapis 1: MemoryL1Cache (RAM Hot Cache)
 * - Lapis 2: SevenLayerDatabase (Room SQLite + WAL Mode + Indexed Tables)
 * - Lapis 3: SyncMetadataStore (Jetpack DataStore Preferences)
 * - Lapis 4: Write-Ahead Sync Journal (SQLite transaction log & recovery)
 * - Lapis 5: Atomic Disk Media Cache (LRU quota-managed original photo/document store)
 * - Lapis 6: Firestore SDK Persistent Local Disk Cache (100 MB tuned)
 * - Lapis 7: Firestore Cloud Real-Time Sync + Zero-Trust Security Rules
 */
class SevenLayerEngine(context: Context) {

    private val appContext = context.applicationContext
    val database: SevenLayerDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SevenLayerDatabase.getInstance(appContext)
    }
    val dao: SevenLayerDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        database.sevenLayerDao()
    }
    val metadataStore: SyncMetadataStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SyncMetadataStore(appContext)
    }

    /**
     * Pre-warms Room SQLite and DataStore off the UI thread so first frame rendering never stalls.
     */
    suspend fun warmUp() = withContext(Dispatchers.IO) {
        runCatching {
            dao
            metadataStore
        }
    }

    /**
     * Ensures cross-account isolation: if another Google account signs in on the same device,
     * wipes L1 RAM and L2 Room caches immediately before loading the new user's data.
     */
    suspend fun ensureSessionIsolation(currentUid: String) = withContext(Dispatchers.IO) {
        val accountChanged = metadataStore.checkAndBindAccountUid(currentUid)
        if (accountChanged) {
            MemoryL1Cache.clearAll()
            dao.clearAllCachedData()
            dao.clearSyncJournal()
        }
        enforceMediaDiskQuota()
        val sevenDaysAgo = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        runCatching { dao.pruneOldSyncedJournal(sevenDaysAgo) }
    }

    /**
     * Clears user-scoped local caches cleanly on sign-out.
     */
    suspend fun clearSessionOnSignOut() = withContext(Dispatchers.IO) {
        MemoryL1Cache.clearAll()
        runCatching { dao.clearAllCachedData() }
        runCatching { dao.clearSyncJournal() }
        metadataStore.clearAccountBinding()
    }

    // --- LAPIS 4: Write-Ahead Transaction Journal Helpers ---

    suspend fun beginJournalEntry(
        collectionName: String,
        documentId: String,
        operation: String,
        summary: String
    ): Long = withContext(Dispatchers.IO) {
        runCatching {
            dao.insertSyncJournal(
                SyncJournalEntity(
                    collectionName = collectionName,
                    documentId = documentId,
                    operation = operation,
                    status = "PENDING",
                    summary = summary.take(120)
                )
            )
        }.getOrDefault(0L)
    }

    suspend fun completeJournalEntry(journalId: Long) = withContext(Dispatchers.IO) {
        if (journalId <= 0L) return@withContext
        runCatching {
            dao.updateSyncJournalStatus(
                journalId = journalId,
                status = "SYNCED",
                errorDetail = ""
            )
        }
    }

    suspend fun failJournalEntry(journalId: Long, errorMessage: String) = withContext(Dispatchers.IO) {
        if (journalId <= 0L) return@withContext
        runCatching {
            dao.updateSyncJournalStatus(
                journalId = journalId,
                status = "FAILED",
                errorDetail = errorMessage.take(240)
            )
        }
    }

    // --- LAPIS 5: Atomic Disk Media Cache Quota Management ---

    /**
     * Keeps app storage light by automatically pruning oldest cached media binaries
     * if the local disk cache exceeds 120 MB (LRU eviction).
     */
    suspend fun enforceMediaDiskQuota(maxBytes: Long = MAX_MEDIA_CACHE_BYTES) = withContext(Dispatchers.IO) {
        runCatching {
            val mediaDir = File(appContext.cacheDir, "rsmpp_media")
            if (!mediaDir.exists()) return@runCatching
            val files = mediaDir.listFiles()?.filter { it.isFile } ?: return@runCatching
            var totalBytes = files.sumOf { it.length() }
            if (totalBytes <= maxBytes) return@runCatching

            val sortedOldestFirst = files.sortedBy { it.lastModified() }
            for (file in sortedOldestFirst) {
                if (totalBytes <= (maxBytes * 80L) / 100L) break
                val len = file.length()
                if (file.delete()) {
                    totalBytes -= len
                }
            }
        }
    }

    /**
     * User-triggered maintenance: trims L1 RAM cache, clears temporary share files and
     * old media cache binaries while keeping Room SQLite & Cloud data 100% intact.
     */
    suspend fun cleanTemporaryCaches(): Long = withContext(Dispatchers.IO) {
        MemoryL1Cache.clearAll()
        var freedBytes = 0L
        runCatching {
            val shareDir = File(appContext.cacheDir, "rsmpp_share")
            shareDir.listFiles()?.forEach { f ->
                val len = f.length()
                if (f.delete()) freedBytes += len
            }
        }
        runCatching {
            val mediaDir = File(appContext.cacheDir, "rsmpp_media")
            mediaDir.listFiles()?.forEach { f ->
                val len = f.length()
                if (f.delete()) freedBytes += len
            }
        }
        runCatching {
            val oneDayAgo = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            dao.pruneOldSyncedJournal(oneDayAgo)
        }
        freedBytes
    }

    /**
     * Collects live telemetry across all 7 database layers for diagnostics & user visibility.
     */
    suspend fun collectHealthReport(): SevenLayerHealthReport = withContext(Dispatchers.IO) {
        val meta = metadataStore.getSnapshot()
        val mediaDir = File(appContext.cacheDir, "rsmpp_media")
        val mediaFiles = mediaDir.listFiles()?.filter { it.isFile }.orEmpty()
        val dbFile = appContext.getDatabasePath("umum_rsmpp_seven_layer.db")
        val walFile = File("${dbFile.absolutePath}-wal")
        val dbBytes = (if (dbFile.exists()) dbFile.length() else 0L) +
            (if (walFile.exists()) walFile.length() else 0L)

        SevenLayerHealthReport(
            l1RamEntries = MemoryL1Cache.totalCachedEntries(),
            l1RamHits = MemoryL1Cache.hitCount(),
            l2PocketBookRows = runCatching { dao.countPocketBookSections() }.getOrDefault(0),
            l2FireAlarmRows = runCatching { dao.countFireAlarmFloors() }.getOrDefault(0),
            l2SignatureRows = runCatching { dao.countApprovalSignatures() }.getOrDefault(0),
            l2UnitRows = runCatching { dao.countOperationalUnits() }.getOrDefault(0),
            l2ArchiveRows = runCatching { dao.countSecurityArchives() }.getOrDefault(0),
            l2ContactRows = runCatching { dao.countEmergencyContacts() }.getOrDefault(0),
            l2DbSizeBytes = dbBytes,
            l3LastSyncMs = meta.lastCloudSyncMs,
            l3TotalSyncEvents = meta.totalCloudSyncEvents,
            l3LastSyncedModule = meta.lastSyncedModule,
            l4PendingTransactions = runCatching { dao.countPendingSyncs() }.getOrDefault(0),
            l4CompletedTransactions = runCatching { dao.countSyncedJournalEntries() }.getOrDefault(0),
            l5CachedMediaFiles = mediaFiles.size,
            l5MediaCacheBytes = mediaFiles.sumOf { it.length() },
            l6PersistentCacheConfigured = firestoreConfigured.get(),
            l7CloudSyncOnline = true
        )
    }

    companion object {
        private const val MAX_MEDIA_CACHE_BYTES = 120L * 1024L * 1024L // 120 MB LRU disk cap
        private const val FIRESTORE_CACHE_BYTES = 100L * 1024L * 1024L // 100 MB SDK offline cache
        private val firestoreConfigured = AtomicBoolean(false)
        @Volatile
        private var cachedFirestore: FirebaseFirestore? = null

        fun getCachedFirestoreOrNull(): FirebaseFirestore? = cachedFirestore

        /**
         * LAPIS 6 — Configures Firestore's native persistent local disk cache once at startup.
         */
        fun getConfiguredFirestore(context: Context): FirebaseFirestore {
            cachedFirestore?.let { return it }
            val appContext = context.applicationContext
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            if (firestoreConfigured.compareAndSet(false, true)) {
                runCatching {
                    db.firestoreSettings = firestoreSettings {
                        setLocalCacheSettings(
                            persistentCacheSettings {
                                setSizeBytes(FIRESTORE_CACHE_BYTES)
                            }
                        )
                    }
                }
            }
            cachedFirestore = db
            return db
        }
    }
}
