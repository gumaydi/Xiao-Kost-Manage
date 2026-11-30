package id.xiaosystems.kostmanage.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kostPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kost_bahagia_device_prefs"
)

data class BackupPreferencesState(
    val lastBackupAtIso: String? = null,
    val lastBackupFileName: String? = null
)

class PreferencesStore(private val context: Context) {
    private val keyLastBackupAt = stringPreferencesKey("last_backup_success_at")
    private val keyLastBackupFile = stringPreferencesKey("last_backup_file_name")
    private val keyCustomFloors = stringPreferencesKey("custom_floors_list")
    private val keyCustomFacilities = stringPreferencesKey("custom_facilities_list")

    val backupState: Flow<BackupPreferencesState> = context.kostPrefsDataStore.data.map { prefs ->
        BackupPreferencesState(
            lastBackupAtIso = prefs[keyLastBackupAt],
            lastBackupFileName = prefs[keyLastBackupFile]
        )
    }

    val customFloors: Flow<List<String>> = context.kostPrefsDataStore.data.map { prefs ->
        val saved = parseList(prefs[keyCustomFloors])
        (DEFAULT_FLOORS + saved).distinctBy { it.lowercase() }
    }

    val customFacilities: Flow<List<String>> = context.kostPrefsDataStore.data.map { prefs ->
        parseList(prefs[keyCustomFacilities])
    }

    suspend fun recordBackupSuccess(timestampIso: String, fileName: String) {
        context.kostPrefsDataStore.edit { prefs ->
            prefs[keyLastBackupAt] = timestampIso
            prefs[keyLastBackupFile] = fileName
        }
    }

    suspend fun addCustomFloor(floorLabel: String) {
        val cleaned = floorLabel.trim().take(40)
        if (cleaned.isEmpty()) return
        context.kostPrefsDataStore.edit { prefs ->
            val current = parseList(prefs[keyCustomFloors])
            val updated = (current + cleaned).distinctBy { it.lowercase() }
            prefs[keyCustomFloors] = encodeList(updated)
        }
    }

    suspend fun addCustomFacility(facilityLabel: String) {
        val cleaned = facilityLabel.trim().replace(",", " ").take(40)
        if (cleaned.isEmpty()) return
        context.kostPrefsDataStore.edit { prefs ->
            val current = parseList(prefs[keyCustomFacilities])
            val updated = (current + cleaned).distinctBy { it.lowercase() }
            prefs[keyCustomFacilities] = encodeList(updated)
        }
    }

    suspend fun clearAll() {
        context.kostPrefsDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun parseList(raw: String?): List<String> =
        raw?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinctBy { it.lowercase() }
            .orEmpty()

    private fun encodeList(items: List<String>): String =
        items.joinToString("\n")

    companion object {
        val DEFAULT_FLOORS = listOf("Lantai 1", "Lantai 2", "Lantai 3")
    }
}
