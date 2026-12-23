package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sevenLayerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rsmpp_seven_layer_meta"
)

data class SyncMetadataSnapshot(
    val lastCloudSyncMs: Long = 0L,
    val totalCloudSyncEvents: Long = 0L,
    val activeAccountUid: String = "",
    val lastSyncedModule: String = ""
)

/**
 * LAPIS 3 — Penyimpanan Metadata & Checkpoint Sinkronisasi (Jetpack DataStore).
 * Crash-safe, coroutine-based asynchronous preference layer that tracks sync checkpoints
 * and detects Google account switches so stale cross-account caches are purged cleanly.
 */
class SyncMetadataStore(context: Context) {

    private val dataStore = context.applicationContext.sevenLayerDataStore

    val snapshotFlow: Flow<SyncMetadataSnapshot> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            SyncMetadataSnapshot(
                lastCloudSyncMs = prefs[KEY_LAST_CLOUD_SYNC_MS] ?: 0L,
                totalCloudSyncEvents = prefs[KEY_TOTAL_SYNC_EVENTS] ?: 0L,
                activeAccountUid = prefs[KEY_ACTIVE_ACCOUNT_UID].orEmpty(),
                lastSyncedModule = prefs[KEY_LAST_SYNCED_MODULE].orEmpty()
            )
        }

    suspend fun getSnapshot(): SyncMetadataSnapshot = snapshotFlow.first()

    suspend fun recordCloudSync(moduleName: String) {
        runCatching {
            dataStore.edit { prefs ->
                prefs[KEY_LAST_CLOUD_SYNC_MS] = System.currentTimeMillis()
                prefs[KEY_TOTAL_SYNC_EVENTS] = (prefs[KEY_TOTAL_SYNC_EVENTS] ?: 0L) + 1L
                prefs[KEY_LAST_SYNCED_MODULE] = moduleName
            }
        }
    }

    /**
     * Returns true if the signed-in Google UID changed compared to the last cached session.
     */
    suspend fun checkAndBindAccountUid(currentUid: String): Boolean {
        val prev = getSnapshot().activeAccountUid
        val changed = prev.isNotBlank() && prev != currentUid
        runCatching {
            dataStore.edit { prefs ->
                prefs[KEY_ACTIVE_ACCOUNT_UID] = currentUid
            }
        }
        return changed
    }

    val darkModeOverrideFlow: Flow<Boolean?> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            when (prefs[KEY_DARK_MODE_PREF]) {
                "dark" -> true
                "light" -> false
                else -> null
            }
        }

    suspend fun setDarkModeOverride(enabled: Boolean?) {
        runCatching {
            dataStore.edit { prefs ->
                when (enabled) {
                    true -> prefs[KEY_DARK_MODE_PREF] = "dark"
                    false -> prefs[KEY_DARK_MODE_PREF] = "light"
                    null -> prefs.remove(KEY_DARK_MODE_PREF)
                }
            }
        }
    }

    suspend fun clearAccountBinding() {
        runCatching {
            dataStore.edit { prefs ->
                prefs.remove(KEY_ACTIVE_ACCOUNT_UID)
                prefs.remove(KEY_LAST_SYNCED_MODULE)
            }
        }
    }

    private companion object {
        val KEY_LAST_CLOUD_SYNC_MS = longPreferencesKey("last_cloud_sync_ms")
        val KEY_TOTAL_SYNC_EVENTS = longPreferencesKey("total_cloud_sync_events")
        val KEY_ACTIVE_ACCOUNT_UID = stringPreferencesKey("active_account_uid")
        val KEY_LAST_SYNCED_MODULE = stringPreferencesKey("last_synced_module")
        val KEY_DARK_MODE_PREF = stringPreferencesKey("dark_mode_pref")
    }
}
