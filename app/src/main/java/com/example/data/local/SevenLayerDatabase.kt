package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * LAPIS 2 — Database SQLite Lokal Berkecepatan Tinggi (Room + WAL Mode).
 * Write-Ahead Logging (WAL) lets UI reads run concurrently at 60-120 FPS without ever
 * blocking on background cloud mirror writes.
 */
@Database(
    entities = [
        CachedAccessProfileEntity::class,
        CachedOperationalUnitEntity::class,
        CachedPocketBookSectionEntity::class,
        CachedFireAlarmFloorEntity::class,
        CachedApprovalSignatureEntity::class,
        CachedSecurityArchiveEntity::class,
        CachedEmergencyContactEntity::class,
        SyncJournalEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SevenLayerDatabase : RoomDatabase() {

    abstract fun sevenLayerDao(): SevenLayerDao

    companion object {
        private const val DB_NAME = "umum_rsmpp_seven_layer.db"

        @Volatile
        private var instance: SevenLayerDatabase? = null

        fun getInstance(context: Context): SevenLayerDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SevenLayerDatabase::class.java,
                    DB_NAME
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
